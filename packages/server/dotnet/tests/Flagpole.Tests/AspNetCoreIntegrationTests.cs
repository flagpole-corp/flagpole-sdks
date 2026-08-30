using System.Net;
using Flagpole.AspNetCore;
using Microsoft.AspNetCore.Builder;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.TestHost;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging;
using Xunit;

namespace Flagpole.Tests;

public class AspNetCoreIntegrationTests
{
    private const string Sample =
        """[{ "_id": "1", "name": "beta", "isEnabled": false, "environments": [] }]""";

    private static WebApplication BuildApp(FlagServer flagServer, string flagJson)
    {
        flagServer.SetResponse(200, flagJson);

        var builder = WebApplication.CreateBuilder();
        builder.WebHost.UseTestServer();
        builder.Logging.ClearProviders();

        builder.Services.AddFlagpole(o =>
        {
            o.ApiKey = "k";
            o.BaseUrlOverride = flagServer.Url;
            o.PollInterval = TimeSpan.Zero;
        });
        builder.Services
            .AddHttpClient(FlagpoleServiceCollectionExtensions.HttpClientName)
            .ConfigurePrimaryHttpMessageHandler(() => flagServer.Server.CreateHandler());

        var app = builder.Build();
        app.MapGet("/open", () => "ok");
        app.MapGet("/beta", () => "ok").RequireFeatureFlag("beta");
        return app;
    }

    [Fact]
    public async Task Endpoint_filter_gates_when_flag_off()
    {
        using var flagServer = new FlagServer("[]");
        await using var app = BuildApp(flagServer, Sample);
        await app.StartAsync();
        var client = app.GetTestClient();

        Assert.Equal(HttpStatusCode.OK, (await client.GetAsync("/open")).StatusCode);
        Assert.Equal(HttpStatusCode.NotFound, (await client.GetAsync("/beta")).StatusCode);
    }

    [Fact]
    public async Task Endpoint_filter_passes_when_flag_on()
    {
        using var flagServer = new FlagServer("[]");
        await using var app = BuildApp(
            flagServer,
            """[{ "_id": "1", "name": "beta", "isEnabled": true, "environments": [] }]""");
        await app.StartAsync();
        var client = app.GetTestClient();

        Assert.Equal(HttpStatusCode.OK, (await client.GetAsync("/beta")).StatusCode);
    }

    [Fact]
    public async Task Client_is_registered_and_started()
    {
        using var flagServer = new FlagServer("[]");
        await using var app = BuildApp(flagServer, Sample);
        await app.StartAsync();

        var client = app.Services.GetRequiredService<FlagpoleClient>();
        Assert.True(client.IsStarted);
        Assert.False(client.IsEnabled("beta"));
    }
}
