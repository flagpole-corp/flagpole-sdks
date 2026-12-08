using Microsoft.AspNetCore.Builder;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.Http;
using Microsoft.AspNetCore.TestHost;

namespace Flagpole.Tests;

/// <summary>An in-memory <c>/api/feature-flags/sdk</c> endpoint backed by <see cref="TestServer"/>.</summary>
internal sealed class FlagServer : IDisposable
{
    private readonly TestServer _server;
    private volatile string _body;
    private volatile int _status;
    private volatile string? _environmentHeader;

    public string? LastApiKey { get; private set; }

    public string? LastQueryString { get; private set; }

    public HttpClient Client { get; }

    public TestServer Server => _server;

    public FlagServer(string body, int status = 200)
    {
        _body = body;
        _status = status;

        var builder = new WebHostBuilder().Configure(app => app.Run(async context =>
        {
            LastApiKey = context.Request.Headers["x-api-key"];
            LastQueryString = context.Request.QueryString.Value;
            context.Response.StatusCode = _status;
            if (_environmentHeader is { } env)
            {
                context.Response.Headers["X-Flagpole-Environment"] = env;
            }

            context.Response.ContentType = "application/json";
            await context.Response.WriteAsync(_body);
        }));

        _server = new TestServer(builder);
        Client = _server.CreateClient();
    }

    public string Url => "http://localhost";

    public void SetResponse(int status, string body)
    {
        _status = status;
        _body = body;
    }

    public void SetEnvironmentHeader(string? value) => _environmentHeader = value;

    public void Dispose()
    {
        Client.Dispose();
        _server.Dispose();
    }
}
