using Microsoft.AspNetCore.Builder;
using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.DependencyInjection;

namespace Flagpole.AspNetCore;

/// <summary>Minimal-API helpers for gating endpoints on a feature flag.</summary>
public static class FlagpoleEndpointFilterExtensions
{
    /// <summary>
    /// Short-circuits the endpoint with <paramref name="disabledStatusCode"/> (default 404) unless
    /// the flag is on.
    /// </summary>
    /// <example>
    /// <code>
    /// app.MapGet("/beta", () => "welcome").RequireFeatureFlag("beta-access");
    /// </code>
    /// </example>
    public static TBuilder RequireFeatureFlag<TBuilder>(
        this TBuilder builder,
        string flag,
        int disabledStatusCode = StatusCodes.Status404NotFound)
        where TBuilder : IEndpointConventionBuilder
    {
        builder.AddEndpointFilter(async (context, next) =>
        {
            var client = context.HttpContext.RequestServices.GetRequiredService<FlagpoleClient>();
            return client.IsEnabled(flag)
                ? await next(context).ConfigureAwait(false)
                : Results.StatusCode(disabledStatusCode);
        });
        return builder;
    }
}
