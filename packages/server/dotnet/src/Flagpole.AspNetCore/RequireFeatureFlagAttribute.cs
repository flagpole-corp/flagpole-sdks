using Microsoft.AspNetCore.Http;
using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.Filters;
using Microsoft.Extensions.DependencyInjection;

namespace Flagpole.AspNetCore;

/// <summary>
/// Gate an MVC action (or controller) on a feature flag. When the flag is off the request short-
/// circuits with <see cref="DisabledStatusCode"/> (default 404) and the action does not run.
/// </summary>
[AttributeUsage(AttributeTargets.Method | AttributeTargets.Class, AllowMultiple = false)]
public sealed class RequireFeatureFlagAttribute : Attribute, IFilterFactory
{
    public RequireFeatureFlagAttribute(string flag)
    {
        Flag = flag;
    }

    /// <summary>The flag key.</summary>
    public string Flag { get; }

    /// <summary>Response status when the flag is off. Defaults to 404.</summary>
    public int DisabledStatusCode { get; set; } = StatusCodes.Status404NotFound;

    /// <inheritdoc />
    public bool IsReusable => false;

    /// <inheritdoc />
    public IFilterMetadata CreateInstance(IServiceProvider serviceProvider)
    {
        var client = serviceProvider.GetRequiredService<FlagpoleClient>();
        return new RequireFeatureFlagFilter(client, Flag, DisabledStatusCode);
    }

    private sealed class RequireFeatureFlagFilter : IActionFilter
    {
        private readonly FlagpoleClient _client;
        private readonly string _flag;
        private readonly int _disabledStatusCode;

        public RequireFeatureFlagFilter(FlagpoleClient client, string flag, int disabledStatusCode)
        {
            _client = client;
            _flag = flag;
            _disabledStatusCode = disabledStatusCode;
        }

        public void OnActionExecuting(ActionExecutingContext context)
        {
            if (!_client.IsEnabled(_flag))
            {
                context.Result = new StatusCodeResult(_disabledStatusCode);
            }
        }

        public void OnActionExecuted(ActionExecutedContext context)
        {
        }
    }
}
