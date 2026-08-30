using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging;

namespace Flagpole.AspNetCore;

/// <summary>Calls <see cref="FlagpoleClient.StartAsync"/> at app startup and stops it on shutdown.</summary>
internal sealed class FlagpoleHostedService : IHostedService
{
    private readonly FlagpoleClient _client;
    private readonly ILogger<FlagpoleHostedService> _logger;

    public FlagpoleHostedService(FlagpoleClient client, ILogger<FlagpoleHostedService> logger)
    {
        _client = client;
        _logger = logger;
    }

    public async Task StartAsync(CancellationToken cancellationToken)
    {
        try
        {
            await _client.StartAsync(cancellationToken).ConfigureAwait(false);
        }
        catch (FlagpoleException ex)
        {
            // Fail-safe: let the app boot; polling keeps retrying and reads use fallbacks.
            _logger.LogWarning(ex, "Flagpole initial fetch failed; using fallbacks until it recovers");
        }
    }

    public Task StopAsync(CancellationToken cancellationToken) => _client.StopAsync();
}
