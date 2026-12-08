using System.Text.Json;

namespace Flagpole.Internal;

/// <summary>
/// The flags of one fetch, plus the API key's environment when the key is scoped to one
/// (<c>null</c> for a legacy project-wide key or an API without the header).
/// </summary>
internal sealed record FlagSet(IReadOnlyList<FeatureFlag> Flags, string? Environment);

/// <summary>Minimal REST client for the Flagpole SDK endpoint.</summary>
internal sealed class ApiClient
{
    /// <summary>Response header naming the API key's environment (spec/evaluation.md).</summary>
    public const string EnvironmentHeader = "X-Flagpole-Environment";

    private static readonly JsonSerializerOptions JsonOptions = new(JsonSerializerDefaults.Web);

    private readonly HttpClient _httpClient;
    private readonly string _apiKey;
    private readonly string _endpoint;

    public ApiClient(HttpClient httpClient, string apiKey, string baseUrl)
    {
        _httpClient = httpClient;
        _apiKey = apiKey;
        _endpoint = baseUrl.TrimEnd('/') + "/api/feature-flags/sdk";
    }

    /// <summary><c>GET /api/feature-flags/sdk</c>, optionally filtered server-side by environments.</summary>
    public async Task<FlagSet> FetchFlagsAsync(
        string[]? environments,
        CancellationToken cancellationToken)
    {
        var url = _endpoint;
        if (environments is { Length: > 0 })
        {
            url += "?environments=" + Uri.EscapeDataString(string.Join(",", environments));
        }

        using var request = new HttpRequestMessage(HttpMethod.Get, url);
        request.Headers.TryAddWithoutValidation("x-api-key", _apiKey);
        request.Headers.TryAddWithoutValidation("Accept", "application/json");

        HttpResponseMessage response;
        try
        {
            response = await _httpClient.SendAsync(request, cancellationToken).ConfigureAwait(false);
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (HttpRequestException ex)
        {
            throw new FlagpoleException.Transport(ex.Message, ex);
        }

        using (response)
        {
            var body = await response.Content.ReadAsStringAsync(cancellationToken).ConfigureAwait(false);

            if (!response.IsSuccessStatusCode)
            {
                throw new FlagpoleException.Api((int)response.StatusCode, body);
            }

            try
            {
                var flags = JsonSerializer.Deserialize<List<FeatureFlag>>(body, JsonOptions);
                return new FlagSet(flags ?? new List<FeatureFlag>(), ScopedEnvironment(response));
            }
            catch (JsonException ex)
            {
                throw new FlagpoleException.InvalidResponse(
                    "could not decode flag list: " + ex.Message, ex);
            }
        }
    }

    /// <summary>An environment key, or <c>null</c> for <c>*</c>, blank or a missing header.</summary>
    internal static string? ScopedEnvironment(HttpResponseMessage response)
    {
        if (!response.Headers.TryGetValues(EnvironmentHeader, out var values))
        {
            return null;
        }

        var value = values.FirstOrDefault()?.Trim();
        return string.IsNullOrEmpty(value) || value == "*" ? null : value;
    }
}
