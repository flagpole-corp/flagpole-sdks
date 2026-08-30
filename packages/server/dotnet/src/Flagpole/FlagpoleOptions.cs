namespace Flagpole;

/// <summary>Configuration for a <see cref="FlagpoleClient"/>.</summary>
public sealed class FlagpoleOptions
{
    /// <summary>API key from the Flagpole dashboard.</summary>
    public string ApiKey { get; set; } = "";

    /// <summary>Which Flagpole backend to talk to.</summary>
    public FlagpoleEnvironment Environment { get; set; } = FlagpoleEnvironment.Production;

    /// <summary>
    /// Flag environments to load and evaluate against. <c>null</c> loads every environment.
    /// A flag with an empty environment list always applies.
    /// </summary>
    public string[]? Environments { get; set; }

    /// <summary>
    /// How often to re-fetch the flag set. Default 30s. <see cref="TimeSpan.Zero"/> disables polling.
    /// The .NET SDK <strong>polls</strong>; it does not hold a WebSocket.
    /// </summary>
    public TimeSpan PollInterval { get; set; } = TimeSpan.FromSeconds(30);

    /// <summary>Per-request timeout. Default 10s.</summary>
    public TimeSpan RequestTimeout { get; set; } = TimeSpan.FromSeconds(10);

    /// <summary>Value returned by <see cref="FlagpoleClient.IsEnabled"/> for a flag that isn't loaded.</summary>
    public IDictionary<string, bool> Fallbacks { get; } = new Dictionary<string, bool>();

    /// <summary>Overrides the REST base URL derived from <see cref="Environment"/>.</summary>
    public string? BaseUrlOverride { get; set; }

    /// <summary>Invoked when a background poll fails. The initial fetch throws instead.</summary>
    public Action<Exception>? OnError { get; set; }

    internal string ResolvedBaseUrl => BaseUrlOverride ?? Environment.ApiBaseUrl();
}
