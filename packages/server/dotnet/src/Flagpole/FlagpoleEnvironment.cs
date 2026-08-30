namespace Flagpole;

/// <summary>
/// The Flagpole backend a client talks to. Distinct from the <em>flag</em> environments in
/// <see cref="FlagpoleOptions.Environments"/>, which filter which flags are loaded.
/// </summary>
public enum FlagpoleEnvironment
{
    Development,
    Staging,
    Production,
}

/// <summary>Helpers for <see cref="FlagpoleEnvironment"/>.</summary>
public static class FlagpoleEnvironmentExtensions
{
    /// <summary>The REST base URL for this environment.</summary>
    public static string ApiBaseUrl(this FlagpoleEnvironment environment) => environment switch
    {
        FlagpoleEnvironment.Development => "http://localhost:5000",
        FlagpoleEnvironment.Staging => "https://api.staging.useflagpole.dev",
        _ => "https://useflagpole-api.onrender.com",
    };
}
