using System.Text.Json;

namespace Flagpole.Internal;

/// <summary>Minimal REST client for the Flagpole SDK endpoint.</summary>
internal sealed class ApiClient
{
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
    public async Task<IReadOnlyList<FeatureFlag>> FetchFlagsAsync(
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
                return flags ?? new List<FeatureFlag>();
            }
            catch (JsonException ex)
            {
                throw new FlagpoleException.InvalidResponse(
                    "could not decode flag list: " + ex.Message, ex);
            }
        }
    }
}
