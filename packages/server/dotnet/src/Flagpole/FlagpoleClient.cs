using Flagpole.Internal;

namespace Flagpole;

/// <summary>
/// Loads feature flags from Flagpole, keeps them fresh by polling, and evaluates them with
/// environment targeting.
/// </summary>
/// <remarks>
/// <para>
/// <see cref="IsEnabled"/> is a lock-free in-memory read, safe on hot paths. Create one client per
/// process, share it, and dispose it on shutdown.
/// </para>
/// <para>
/// <b>Updates are by polling, not streaming.</b> Unlike the Node SDK, this client does not hold a
/// WebSocket. <see cref="StartAsync"/> fetches once, then re-fetches every
/// <see cref="FlagpoleOptions.PollInterval"/> (default 30s). Lower the interval or call
/// <see cref="RefreshAsync"/> after a known change.
/// </para>
/// </remarks>
public sealed class FlagpoleClient : IAsyncDisposable, IDisposable
{
    private readonly FlagpoleOptions _options;
    private readonly ApiClient _api;
    private readonly HttpClient _httpClient;
    private readonly bool _ownsHttpClient;
    private readonly CancellationTokenSource _cts = new();

    private volatile IReadOnlyDictionary<string, FeatureFlag> _flags =
        new Dictionary<string, FeatureFlag>();
    private volatile bool _started;
    private volatile string? _serverEnvironment;
    private Task? _pollTask;

    /// <summary>Creates a client. Performs no I/O until <see cref="StartAsync"/>.</summary>
    public FlagpoleClient(FlagpoleOptions options)
        : this(options, CreateHttpClient(options), ownsHttpClient: true)
    {
    }

    /// <summary>Creates a client with an explicit API key.</summary>
    public FlagpoleClient(string apiKey, Action<FlagpoleOptions>? configure = null)
        : this(BuildOptions(apiKey, configure))
    {
    }

    internal FlagpoleClient(FlagpoleOptions options, HttpClient httpClient, bool ownsHttpClient)
    {
        _options = options;
        _httpClient = httpClient;
        _ownsHttpClient = ownsHttpClient;
        _api = new ApiClient(httpClient, options.ApiKey, options.ResolvedBaseUrl);
    }

    /// <summary>Whether <see cref="StartAsync"/> has completed at least once.</summary>
    public bool IsStarted => _started;

    /// <summary>A snapshot of every loaded flag.</summary>
    public IReadOnlyDictionary<string, FeatureFlag> AllFlags => _flags;

    /// <summary>
    /// Fetches the initial flag set, then starts polling.
    /// </summary>
    /// <remarks>
    /// Throws if the first fetch fails — the client stays usable and keeps polling, and
    /// <see cref="IsEnabled"/> returns fallbacks until a later fetch succeeds. Calling it again just
    /// triggers a <see cref="RefreshAsync"/>.
    /// </remarks>
    public async Task StartAsync(CancellationToken cancellationToken = default)
    {
        if (_pollTask is not null)
        {
            await RefreshAsync(cancellationToken).ConfigureAwait(false);
            return;
        }

        try
        {
            await RefreshAsync(cancellationToken).ConfigureAwait(false);
        }
        finally
        {
            _started = true;
            if (_options.PollInterval > TimeSpan.Zero)
            {
                _pollTask = Task.Run(() => PollLoopAsync(_cts.Token), CancellationToken.None);
            }
        }
    }

    /// <summary>Re-fetches every flag now. Throws <see cref="FlagpoleException"/> on failure.</summary>
    public async Task RefreshAsync(CancellationToken cancellationToken = default)
    {
        var loaded = await _api.FetchFlagsAsync(_options.Environments, cancellationToken)
            .ConfigureAwait(false);
        _serverEnvironment = loaded.Environment;

        var next = new Dictionary<string, FeatureFlag>(loaded.Flags.Count);
        foreach (var flag in loaded.Flags)
        {
            if (MatchesEnvironment(flag))
            {
                next[flag.Name] = flag;
            }
        }

        _flags = next;
    }

    /// <summary>
    /// Whether <paramref name="name"/> is on for this client's environments. Returns the configured
    /// fallback (default <c>false</c>) for an unknown, disabled, or non-matching flag. Never throws.
    /// </summary>
    public bool IsEnabled(string name)
    {
        if (_flags.TryGetValue(name, out var flag))
        {
            return flag.IsEnabled && MatchesEnvironment(flag);
        }

        return _options.Fallbacks.TryGetValue(name, out var fallback) && fallback;
    }

    /// <summary>The full <see cref="FeatureFlag"/> for <paramref name="name"/>, or <c>null</c>.</summary>
    public FeatureFlag? Flag(string name) => _flags.TryGetValue(name, out var flag) ? flag : null;

    /// <summary>Stops polling. Loaded flags stay readable.</summary>
    public async Task StopAsync()
    {
        if (!_cts.IsCancellationRequested)
        {
            _cts.Cancel();
        }

        if (_pollTask is not null)
        {
            try
            {
                await _pollTask.ConfigureAwait(false);
            }
            catch (OperationCanceledException)
            {
                // expected
            }

            _pollTask = null;
        }

        _started = false;
    }

    /// <inheritdoc />
    public async ValueTask DisposeAsync()
    {
        await StopAsync().ConfigureAwait(false);
        _cts.Dispose();
        if (_ownsHttpClient)
        {
            _httpClient.Dispose();
        }
    }

    /// <inheritdoc />
    public void Dispose()
    {
        DisposeAsync().AsTask().GetAwaiter().GetResult();
    }

    private async Task PollLoopAsync(CancellationToken cancellationToken)
    {
        using var timer = new PeriodicTimer(_options.PollInterval);
        try
        {
            while (await timer.WaitForNextTickAsync(cancellationToken).ConfigureAwait(false))
            {
                try
                {
                    await RefreshAsync(cancellationToken).ConfigureAwait(false);
                }
                catch (Exception ex) when (ex is not OperationCanceledException)
                {
                    _options.OnError?.Invoke(ex);
                }
            }
        }
        catch (OperationCanceledException)
        {
            // shutting down
        }
    }

    /// <summary>
    /// The environments this client evaluates for: the API key's environment when the server
    /// reports one (<c>X-Flagpole-Environment</c>), otherwise <see cref="FlagpoleOptions.Environments"/>
    /// (<c>null</c> means all).
    /// </summary>
    public IReadOnlyList<string>? Environments =>
        _serverEnvironment is { } scoped ? new[] { scoped } : _options.Environments;

    private bool MatchesEnvironment(FeatureFlag flag)
    {
        if (flag.Environments.Count == 0)
        {
            return true;
        }

        var filter = Environments;
        if (filter is null || filter.Count == 0)
        {
            return true;
        }

        foreach (var env in flag.Environments)
        {
            if (filter.Contains(env))
            {
                return true;
            }
        }

        return false;
    }

    private static HttpClient CreateHttpClient(FlagpoleOptions options) =>
        new() { Timeout = options.RequestTimeout };

    private static FlagpoleOptions BuildOptions(string apiKey, Action<FlagpoleOptions>? configure)
    {
        var options = new FlagpoleOptions { ApiKey = apiKey };
        configure?.Invoke(options);
        return options;
    }
}
