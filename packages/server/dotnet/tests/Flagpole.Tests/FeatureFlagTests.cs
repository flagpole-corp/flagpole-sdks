using System.Text.Json;
using Xunit;

namespace Flagpole.Tests;

public class FeatureFlagTests
{
    private static readonly JsonSerializerOptions Options = new(JsonSerializerDefaults.Web);

    [Fact]
    public void Decodes_a_full_payload()
    {
        const string body =
            """
            {
              "_id": "abc123",
              "name": "promo-2026",
              "description": "spring promo",
              "isEnabled": true,
              "project": "web",
              "organization": "acme",
              "environments": ["production", "staging"],
              "conditions": { "rollout": { "percentage": 25 } },
              "createdAt": "2026-03-01T12:00:00Z",
              "__v": 3
            }
            """;

        var flag = JsonSerializer.Deserialize<FeatureFlag>(body, Options)!;

        Assert.Equal("abc123", flag.Id);
        Assert.Equal("promo-2026", flag.Name);
        Assert.True(flag.IsEnabled);
        Assert.Equal(new[] { "production", "staging" }, flag.Environments);
        Assert.Equal("2026-03-01T12:00:00Z", flag.CreatedAt);
        Assert.Equal(
            25,
            flag.Conditions.GetProperty("rollout").GetProperty("percentage").GetInt32());
    }

    [Fact]
    public void Tolerates_missing_fields()
    {
        var flag = JsonSerializer.Deserialize<FeatureFlag>("""{ "name": "minimal" }""", Options)!;

        Assert.Equal("minimal", flag.Name);
        Assert.Equal("", flag.Id);
        Assert.False(flag.IsEnabled);
        Assert.Empty(flag.Environments);
    }

    [Fact]
    public void Decodes_an_array()
    {
        const string body =
            """[{ "_id": "1", "name": "a", "isEnabled": true }, { "_id": "2", "name": "b" }]""";

        var flags = JsonSerializer.Deserialize<List<FeatureFlag>>(body, Options)!;

        Assert.Equal(new[] { "a", "b" }, flags.Select(f => f.Name));
    }
}
