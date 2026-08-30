using Microsoft.Extensions.Configuration;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.DependencyInjection.Extensions;
using Microsoft.Extensions.Logging;
using Microsoft.Extensions.Options;

namespace Flagpole.AspNetCore;

/// <summary>Registers the Flagpole client with the DI container.</summary>
public static class FlagpoleServiceCollectionExtensions
{
    /// <summary>The name of the <see cref="System.Net.Http.HttpClient"/> the SDK resolves.</summary>
    public const string HttpClientName = "Flagpole";

    /// <summary>
    /// Adds a singleton <see cref="FlagpoleClient"/> and a hosted service that starts it. Read flags
    /// by injecting <see cref="FlagpoleClient"/>.
    /// </summary>
    public static IServiceCollection AddFlagpole(
        this IServiceCollection services,
        Action<FlagpoleOptions> configure)
    {
        services.AddOptions<FlagpoleOptions>().Configure(configure);
        return AddCore(services);
    }

    /// <summary>Binds options from configuration (e.g. the <c>Flagpole</c> section).</summary>
    public static IServiceCollection AddFlagpole(
        this IServiceCollection services,
        IConfiguration configuration)
    {
        services.AddOptions<FlagpoleOptions>().Bind(configuration);
        return AddCore(services);
    }

    private static IServiceCollection AddCore(IServiceCollection services)
    {
        services.AddHttpClient(HttpClientName, (sp, http) =>
        {
            var options = sp.GetRequiredService<IOptions<FlagpoleOptions>>().Value;
            http.Timeout = options.RequestTimeout;
        });

        services.TryAddSingleton(sp =>
        {
            var options = sp.GetRequiredService<IOptions<FlagpoleOptions>>().Value;
            options.OnError ??= CreateLogBridge(sp);
            var http = sp.GetRequiredService<IHttpClientFactory>().CreateClient(HttpClientName);
            return new FlagpoleClient(options, http, ownsHttpClient: false);
        });

        services.AddHostedService<FlagpoleHostedService>();
        return services;
    }

    private static Action<Exception>? CreateLogBridge(IServiceProvider sp)
    {
        var logger = sp.GetService<ILoggerFactory>()?.CreateLogger("Flagpole");
        return logger is null ? null : ex => logger.LogWarning(ex, "Flagpole poll failed");
    }
}
