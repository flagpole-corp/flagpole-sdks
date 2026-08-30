using System.Text.Json;
using System.Text.Json.Serialization;

namespace Flagpole;

/// <summary>A single feature flag as returned by the Flagpole API.</summary>
public sealed record FeatureFlag
{
    /// <summary>The flag's database id (<c>_id</c> in the payload).</summary>
    [JsonPropertyName("_id")]
    public string Id { get; init; } = "";

    /// <summary>The unique flag key used with <see cref="FlagpoleClient.IsEnabled"/>.</summary>
    public string Name { get; init; } = "";

    public string Description { get; init; } = "";

    /// <summary>Raw switch — prefer <see cref="FlagpoleClient.IsEnabled"/>, which also applies targeting.</summary>
    public bool IsEnabled { get; init; }

    public string Project { get; init; } = "";

    public string Organization { get; init; } = "";

    /// <summary>Targeting rules (percentage rollouts, user rules, …); shape is intentionally loose.</summary>
    public JsonElement Conditions { get; init; }

    /// <summary>Environments this flag applies to. Empty means "all".</summary>
    public IReadOnlyList<string> Environments { get; init; } = Array.Empty<string>();

    /// <summary>Raw ISO-8601 string from the API.</summary>
    public string? CreatedAt { get; init; }

    /// <summary>Raw ISO-8601 string from the API.</summary>
    public string? UpdatedAt { get; init; }
}
