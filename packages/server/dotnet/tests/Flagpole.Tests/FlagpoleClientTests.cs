using Xunit;

namespace Flagpole.Tests;

public class FlagpoleClientTests
{
    private const string Sample =
        """
        [
          { "_id": "1", "name": "new-checkout", "isEnabled": true, "environments": [] },
          { "_id": "2", "name": "legacy-banner", "isEnabled": false, "environments": [] },
          { "_id": "3", "name": "staging-only", "isEnabled": true, "environments": ["staging"] }
        ]
        """;

    private static FlagpoleClient Client(FlagServer server, Action<FlagpoleOptions>? configure = null)
    {
        var options = new FlagpoleOptions
        {
            ApiKey = "test-key",
            BaseUrlOverride = server.Url,
            PollInterval = TimeSpan.Zero,
        };
        configure?.Invoke(options);
        return new FlagpoleClient(options, server.Client, ownsHttpClient: false);
    }

    [Fact]
    public async Task StartAsync_loads_enabled_flags()
    {
        using var server = new FlagServer(Sample);
        await using var client = Client(server);

        await client.StartAsync();

        Assert.True(client.IsStarted);
        Assert.True(client.IsEnabled("new-checkout"));
        Assert.Equal("1", client.Flag("new-checkout")!.Id);
    }

    [Fact]
    public async Task Disabled_flag_is_false()
    {
        using var server = new FlagServer(Sample);
        await using var client = Client(server);
        await client.StartAsync();

        Assert.False(client.IsEnabled("legacy-banner"));
    }

    [Fact]
    public async Task Unknown_flag_uses_fallback()
    {
        using var server = new FlagServer(Sample);
        await using var client = Client(server, o => o.Fallbacks["missing"] = true);
        await client.StartAsync();

        Assert.True(client.IsEnabled("missing"));
        Assert.False(client.IsEnabled("also-missing"));
    }

    [Fact]
    public async Task Environment_targeting()
    {
        using var server = new FlagServer(Sample);

        await using (var prod = Client(server, o => o.Environments = new[] { "production" }))
        {
            await prod.StartAsync();
            Assert.False(prod.IsEnabled("staging-only"));
            Assert.Null(prod.Flag("staging-only"));
        }

        await using var staging = Client(server, o => o.Environments = new[] { "staging" });
        await staging.StartAsync();
        Assert.True(staging.IsEnabled("staging-only"));
        Assert.True(staging.IsEnabled("new-checkout"));
    }

    [Fact]
    public async Task StartAsync_throws_on_api_error_but_client_stays_usable()
    {
        using var server = new FlagServer("nope", status: 401);
        await using var client = Client(server);

        var error = await Assert.ThrowsAsync<FlagpoleException.Api>(() => client.StartAsync());

        Assert.Equal(401, error.StatusCode);
        Assert.False(client.IsEnabled("new-checkout"));
    }

    [Fact]
    public async Task RefreshAsync_picks_up_changes()
    {
        using var server = new FlagServer(Sample);
        await using var client = Client(server);
        await client.StartAsync();
        Assert.True(client.IsEnabled("new-checkout"));

        server.SetResponse(
            200,
            """[{ "_id": "1", "name": "new-checkout", "isEnabled": false, "environments": [] }]""");
        await client.RefreshAsync();

        Assert.False(client.IsEnabled("new-checkout"));
    }

    [Fact]
    public async Task Sends_api_key_header_and_environments_query()
    {
        using var server = new FlagServer("[]");
        await using var client = Client(server, o => o.Environments = new[] { "production", "staging" });

        await client.StartAsync();

        Assert.Equal("test-key", server.LastApiKey);
        Assert.Contains("environments=production%2Cstaging", server.LastQueryString);
    }

    private const string Scoped =
        """
        [
          { "_id": "1", "name": "sit-only", "isEnabled": true, "environments": ["sit1"] },
          { "_id": "2", "name": "prod-only", "isEnabled": true, "environments": ["production"] }
        ]
        """;

    [Fact]
    public async Task Key_environment_replaces_configured_environments()
    {
        using var server = new FlagServer(Scoped);
        server.SetEnvironmentHeader("sit1");
        await using var client = Client(server, o => o.Environments = new[] { "production" });

        await client.StartAsync();

        Assert.Equal(new[] { "sit1" }, client.Environments);
        Assert.True(client.IsEnabled("sit-only"));
        Assert.False(client.IsEnabled("prod-only"));
    }

    [Fact]
    public async Task Legacy_key_keeps_configured_environments()
    {
        using var server = new FlagServer(Scoped);
        server.SetEnvironmentHeader("*");
        await using var client = Client(server, o => o.Environments = new[] { "production" });

        await client.StartAsync();

        Assert.Equal(new[] { "production" }, client.Environments);
        Assert.False(client.IsEnabled("sit-only"));
        Assert.True(client.IsEnabled("prod-only"));
    }
}
