using System.Net;
using System.Net.Http.Json;
using System.Net.WebSockets;
using System.Text;
using System.Text.Json;
using Chocolate.Bff;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.Mvc.Testing;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.DependencyInjection.Extensions;

namespace Playground.Tests;

public sealed class PlaygroundTests
{
    private const string CreateMutation = """
        mutation CreateChocolate($input: CreateChocolateInput!) {
          createChocolate(input: $input) { id name description cocoaPercentage priceInCents currency }
        }
        """;

    [Fact]
    public async Task SubscriptionReceivesInitialCatalogueAndGraphqlMutation()
    {
        await using var catalog = new WebApplicationFactory<Catalog.Api.Program>();
        using var catalogClient = catalog.CreateClient();
        await using var bff = CreateBff(catalogClient);
        using var client = bff.CreateClient();
        var socketClient = bff.Server.CreateWebSocketClient();
        socketClient.ConfigureRequest = request => request.Headers["Sec-WebSocket-Protocol"] = "graphql-transport-ws";
        using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(15));
        using var socket = await socketClient.ConnectAsync(new Uri("ws://localhost/graphql"), timeout.Token);

        await Send(socket, """{"type":"connection_init"}""", timeout.Token);
        using (var ack = await Receive(socket, timeout.Token))
            Assert.Equal("connection_ack", ack.RootElement.GetProperty("type").GetString());
        await Send(socket, """
            {"id":"1","type":"subscribe","payload":{"query":"subscription { chocolatesChanged { id name } }"}}
            """, timeout.Token);
        using (var initial = await Receive(socket, timeout.Token))
        {
            Assert.True(initial.RootElement.GetProperty("type").GetString() == "next", initial.RootElement.ToString());
            Assert.Equal(3, initial.RootElement.GetProperty("payload").GetProperty("data")
                .GetProperty("chocolatesChanged").GetArrayLength());
        }

        using var mutation = await client.PostAsJsonAsync("/graphql", new
        {
            query = CreateMutation,
            variables = new { input = new { name = "New", description = "Rich", cocoaPercentage = 70, priceInCents = 450, currency = "AUD" } }
        }, timeout.Token);
        mutation.EnsureSuccessStatusCode();
        using var created = JsonDocument.Parse(await mutation.Content.ReadAsStringAsync(timeout.Token));
        Assert.False(created.RootElement.TryGetProperty("errors", out _), created.RootElement.ToString());
        var id = created.RootElement.GetProperty("data").GetProperty("createChocolate").GetProperty("id").GetString();
        using var update = await Receive(socket, timeout.Token);
        Assert.Equal("next", update.RootElement.GetProperty("type").GetString());
        var chocolates = update.RootElement.GetProperty("payload").GetProperty("data").GetProperty("chocolatesChanged");
        Assert.Equal(4, chocolates.GetArrayLength());
        Assert.Contains(chocolates.EnumerateArray(), item => item.GetProperty("id").GetString() == id);
    }

    [Fact]
    public async Task SubscriptionReportsUpstreamFailuresWithoutLeakingDetails()
    {
        using var upstream = new HttpClient(new FailingHandler("down")) { BaseAddress = new Uri("http://catalog.test") };
        await using var bff = CreateBff(upstream);
        var socketClient = bff.Server.CreateWebSocketClient();
        socketClient.ConfigureRequest = request => request.Headers["Sec-WebSocket-Protocol"] = "graphql-transport-ws";
        using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(15));
        using var socket = await socketClient.ConnectAsync(new Uri("ws://localhost/graphql"), timeout.Token);

        await Send(socket, """{"type":"connection_init"}""", timeout.Token);
        using var ack = await Receive(socket, timeout.Token);
        Assert.Equal("connection_ack", ack.RootElement.GetProperty("type").GetString());
        await Send(socket, """
            {"id":"1","type":"subscribe","payload":{"query":"subscription { chocolatesChanged { id } }"}}
            """, timeout.Token);
        using var result = await Receive(socket, timeout.Token);
        Assert.Equal("next", result.RootElement.GetProperty("type").GetString());
        var error = result.RootElement.GetProperty("payload").GetProperty("errors")[0];
        Assert.Equal("CATALOG_UNAVAILABLE", error.GetProperty("extensions").GetProperty("code").GetString());
        Assert.Equal("The chocolate catalogue is unavailable. Please try again.", error.GetProperty("message").GetString());
        Assert.DoesNotContain("private upstream details", result.RootElement.ToString());
    }

    [Fact]
    public async Task CatalogClientReportsFailuresWithoutGraphqlExceptions()
    {
        using var upstream = new HttpClient(new FailingHandler("down")) { BaseAddress = new Uri("http://catalog.test") };
        var catalog = new CatalogClient(upstream, Microsoft.Extensions.Logging.Abstractions.NullLogger<CatalogClient>.Instance);

        var exception = await Assert.ThrowsAsync<CatalogUnavailableException>(
            () => catalog.GetChocolatesAsync(CancellationToken.None));
        Assert.IsType<HttpRequestException>(exception.InnerException);
    }

    [Fact]
    public async Task CatalogClientReportsInvalidInputWithoutGraphqlExceptions()
    {
        await using var catalog = new WebApplicationFactory<Catalog.Api.Program>();
        using var upstream = catalog.CreateClient();
        var client = new CatalogClient(upstream, Microsoft.Extensions.Logging.Abstractions.NullLogger<CatalogClient>.Instance);

        await Assert.ThrowsAsync<InvalidChocolateException>(() => client.CreateChocolateAsync(
            new Chocolate.Bff.CreateChocolateInput("", "Description", 70, 450, "AUD"), CancellationToken.None));
    }

    private static Task Send(WebSocket socket, string message, CancellationToken cancellationToken) =>
        socket.SendAsync(Encoding.UTF8.GetBytes(message), WebSocketMessageType.Text, true, cancellationToken);

    private static async Task<JsonDocument> Receive(WebSocket socket, CancellationToken cancellationToken)
    {
        using var stream = new MemoryStream();
        var buffer = new byte[4096];
        WebSocketReceiveResult result;
        do
        {
            result = await socket.ReceiveAsync(buffer, cancellationToken);
            Assert.Equal(WebSocketMessageType.Text, result.MessageType);
            stream.Write(buffer, 0, result.Count);
        } while (!result.EndOfMessage);
        return JsonDocument.Parse(stream.ToArray());
    }

    [Fact]
    public async Task CatalogReturnsSeedDataAndNotFoundForUnknownId()
    {
        await using var catalog = new WebApplicationFactory<Catalog.Api.Program>();
        using var client = catalog.CreateClient();
        var chocolates = await client.GetFromJsonAsync<Catalog.Api.Chocolate[]>("/api/chocolates");

        Assert.NotNull(chocolates);
        Assert.Equal(3, chocolates.Length);
        Assert.Equal("dark-70", chocolates[0].Id);
        Assert.Equal(450, chocolates[0].PriceInCents);
        using var found = await client.GetAsync("/api/chocolates/dark-70");
        Assert.Equal(HttpStatusCode.OK, found.StatusCode);
        using var missing = await client.GetAsync("/api/chocolates/missing");
        Assert.Equal(HttpStatusCode.NotFound, missing.StatusCode);
    }

    [Fact]
    public async Task GraphqlResolvesThroughTheRealRestBackend()
    {
        await using var catalog = new WebApplicationFactory<Catalog.Api.Program>();
        using var catalogClient = catalog.CreateClient();
        await using var bff = CreateBff(catalogClient);
        using var client = bff.CreateClient();
        using var response = await client.PostAsJsonAsync("/graphql", new
        {
            query = """
                query GetChocolates {
                  chocolates { id name description cocoaPercentage priceInCents currency }
                }

                """
        });
        response.EnsureSuccessStatusCode();
        using var json = JsonDocument.Parse(await response.Content.ReadAsStringAsync());
        Assert.False(json.RootElement.TryGetProperty("errors", out _));
        var chocolates = json.RootElement.GetProperty("data").GetProperty("chocolates");
        Assert.Equal(3, chocolates.GetArrayLength());
        Assert.Equal("dark-70", chocolates[0].GetProperty("id").GetString());
        Assert.Equal(450, chocolates[0].GetProperty("priceInCents").GetInt32());
        Assert.Equal("AUD", chocolates[0].GetProperty("currency").GetString());
    }

    [Fact]
    public async Task MutationCreatesChocolateVisibleInBothQueries()
    {
        await using var catalog = new WebApplicationFactory<Catalog.Api.Program>();
        using var catalogClient = catalog.CreateClient();
        await using var bff = CreateBff(catalogClient);
        using var client = bff.CreateClient();
        using var response = await client.PostAsJsonAsync("/graphql", new
        {
            query = CreateMutation,
            variables = new { input = new { name = "  Hazelnut  ", description = "  Crunchy  ", cocoaPercentage = 50, priceInCents = 600, currency = "AUD" } }
        });
        response.EnsureSuccessStatusCode();
        using var json = JsonDocument.Parse(await response.Content.ReadAsStringAsync());
        Assert.False(json.RootElement.TryGetProperty("errors", out _), json.RootElement.ToString());
        var created = json.RootElement.GetProperty("data").GetProperty("createChocolate");
        var id = created.GetProperty("id").GetString();
        Assert.False(string.IsNullOrEmpty(id));
        Assert.Equal("Hazelnut", created.GetProperty("name").GetString());
        Assert.Equal("Crunchy", created.GetProperty("description").GetString());
        Assert.Equal(50, created.GetProperty("cocoaPercentage").GetInt32());
        Assert.Equal(600, created.GetProperty("priceInCents").GetInt32());
        Assert.Equal("AUD", created.GetProperty("currency").GetString());

        using var queryResponse = await client.PostAsJsonAsync("/graphql", new
        {
            query = """query Find($id: String!) { chocolateById(id: $id) { id name } chocolates { id } }""",
            variables = new { id }
        });
        queryResponse.EnsureSuccessStatusCode();
        using var queryJson = JsonDocument.Parse(await queryResponse.Content.ReadAsStringAsync());
        Assert.False(queryJson.RootElement.TryGetProperty("errors", out _), queryJson.RootElement.ToString());
        var data = queryJson.RootElement.GetProperty("data");
        Assert.Equal(id, data.GetProperty("chocolateById").GetProperty("id").GetString());
        Assert.Contains(data.GetProperty("chocolates").EnumerateArray(), item => item.GetProperty("id").GetString() == id);
    }

    [Theory]
    [InlineData("", "Description", 70, 450, "AUD")]
    [InlineData("Name", " ", 70, 450, "AUD")]
    [InlineData("Name", "Description", -1, 450, "AUD")]
    [InlineData("Name", "Description", 101, 450, "AUD")]
    [InlineData("Name", "Description", 70, -1, "AUD")]
    [InlineData("Name", "Description", 70, 450, "ZZZ")]
    [InlineData("Name", "Description", 70, 450, "aud")]
    public async Task MutationRejectsInvalidInput(string name, string description, int cocoaPercentage, int priceInCents, string currency)
    {
        await using var catalog = new WebApplicationFactory<Catalog.Api.Program>();
        using var catalogClient = catalog.CreateClient();
        await using var bff = CreateBff(catalogClient);
        using var client = bff.CreateClient();
        using var response = await client.PostAsJsonAsync("/graphql", new
        {
            query = CreateMutation,
            variables = new { input = new { name, description, cocoaPercentage, priceInCents, currency } }
        });
        using var json = JsonDocument.Parse(await response.Content.ReadAsStringAsync());
        Assert.Equal("BAD_USER_INPUT", json.RootElement.GetProperty("errors")[0].GetProperty("extensions").GetProperty("code").GetString());
        var chocolates = await catalogClient.GetFromJsonAsync<Catalog.Api.Chocolate[]>("/api/chocolates");
        Assert.Equal(3, Assert.IsType<Catalog.Api.Chocolate[]>(chocolates).Length);
    }

    [Fact]
    public async Task CatalogRejectsInvalidDirectRequests()
    {
        await using var catalog = new WebApplicationFactory<Catalog.Api.Program>();
        using var client = catalog.CreateClient();
        using var response = await client.PostAsJsonAsync("/api/chocolates", new
        {
            name = "", description = "Description", cocoaPercentage = 70, priceInCents = 450, currency = "AUD"
        });
        Assert.Equal(HttpStatusCode.BadRequest, response.StatusCode);
    }

    [Theory]
    [InlineData("down")]
    [InlineData("timeout")]
    [InlineData("invalid-json")]
    [InlineData("null")]
    [InlineData("http-error")]
    public async Task MutationReportsUpstreamFailures(string failure)
    {
        using var upstream = new HttpClient(new FailingHandler(failure)) { BaseAddress = new Uri("http://catalog.test") };
        await using var bff = CreateBff(upstream);
        using var client = bff.CreateClient();
        using var response = await client.PostAsJsonAsync("/graphql", new
        {
            query = CreateMutation,
            variables = new { input = new { name = "Dark", description = "Rich", cocoaPercentage = 70, priceInCents = 450, currency = "AUD" } }
        });
        using var json = JsonDocument.Parse(await response.Content.ReadAsStringAsync());
        Assert.Equal("CATALOG_UNAVAILABLE", json.RootElement.GetProperty("errors")[0].GetProperty("extensions").GetProperty("code").GetString());
        Assert.DoesNotContain("private upstream details", json.RootElement.ToString());
    }

    [Fact]
    public async Task CatalogHandlesConcurrentCreates()
    {
        var catalog = new Catalog.Api.ChocolateCatalog();
        var input = new Catalog.Api.CreateChocolateInput("Dark", "Rich", 70, 450, "AUD");
        var created = await Task.WhenAll(Enumerable.Range(0, 100).Select(_ => Task.Run(() => catalog.Add(input))));
        Assert.Equal(100, created.Select(chocolate => chocolate.Id).Distinct().Count());
        Assert.Equal(103, catalog.GetAll().Count);
    }

    [Theory]
    [InlineData("dark-70", true)]
    [InlineData("missing", false)]
    [InlineData("", false)]
    [InlineData("..", false)]
    public async Task GraphqlResolvesChocolateByIdOrReturnsNull(string id, bool found)
    {
        await using var catalog = new WebApplicationFactory<Catalog.Api.Program>();
        using var catalogClient = catalog.CreateClient();
        await using var bff = CreateBff(catalogClient);
        using var client = bff.CreateClient();
        using var response = await client.PostAsJsonAsync("/graphql", new
        {
            query = """
                query GetChocolateById($id: String!) {
                  chocolateById(id: $id) { id name description cocoaPercentage priceInCents currency }
                }
                """,
            variables = new { id }
        });
        response.EnsureSuccessStatusCode();
        using var json = JsonDocument.Parse(await response.Content.ReadAsStringAsync());
        Assert.False(json.RootElement.TryGetProperty("errors", out _));
        var chocolate = json.RootElement.GetProperty("data").GetProperty("chocolateById");
        if (found)
        {
            Assert.Equal("dark-70", chocolate.GetProperty("id").GetString());
            Assert.Equal(450, chocolate.GetProperty("priceInCents").GetInt32());
            Assert.Equal("AUD", chocolate.GetProperty("currency").GetString());
        }
        else
        {
            Assert.Equal(JsonValueKind.Null, chocolate.ValueKind);
        }
    }

    [Theory]
    [InlineData("down")]
    [InlineData("timeout")]
    [InlineData("invalid-json")]
    [InlineData("null")]
    [InlineData("http-error")]
    public async Task ChocolateByIdReportsUpstreamFailures(string failure)
    {
        using var upstream = new HttpClient(new FailingHandler(failure))
        {
            BaseAddress = new Uri("http://catalog.test")
        };
        await using var bff = CreateBff(upstream);
        using var client = bff.CreateClient();
        using var response = await client.PostAsJsonAsync("/graphql", new
        {
            query = """{ chocolateById(id: "dark-70") { id } }"""
        });
        response.EnsureSuccessStatusCode();
        using var json = JsonDocument.Parse(await response.Content.ReadAsStringAsync());
        var error = json.RootElement.GetProperty("errors")[0];
        Assert.Equal("CATALOG_UNAVAILABLE", error.GetProperty("extensions").GetProperty("code").GetString());
        Assert.Equal("The chocolate catalogue is unavailable. Please try again.", error.GetProperty("message").GetString());
        Assert.DoesNotContain("private upstream details", await response.Content.ReadAsStringAsync());
        Assert.Equal(JsonValueKind.Null, json.RootElement.GetProperty("data").GetProperty("chocolateById").ValueKind);
    }

    [Theory]
    [InlineData("down")]
    [InlineData("timeout")]
    [InlineData("invalid-json")]
    [InlineData("null")]
    public async Task GraphqlReportsUpstreamFailuresWithoutLeakingDetails(string failure)
    {
        using var upstream = new HttpClient(new FailingHandler(failure))
        {
            BaseAddress = new Uri("http://catalog.test")
        };
        await using var bff = CreateBff(upstream);
        using var client = bff.CreateClient();
        using var response = await client.PostAsJsonAsync("/graphql", new
        {
            query = "{ chocolates { id } }"
        });
        using var json = JsonDocument.Parse(await response.Content.ReadAsStringAsync());
        var error = json.RootElement.GetProperty("errors")[0];
        Assert.Equal("CATALOG_UNAVAILABLE", error.GetProperty("extensions").GetProperty("code").GetString());
        Assert.Equal("The chocolate catalogue is unavailable. Please try again.", error.GetProperty("message").GetString());
        Assert.DoesNotContain("private upstream details", await response.Content.ReadAsStringAsync());
        Assert.Equal(JsonValueKind.Null, json.RootElement.GetProperty("data").ValueKind);
    }

    private static WebApplicationFactory<Chocolate.Bff.Program> CreateBff(HttpClient upstream) =>
        new WebApplicationFactory<Chocolate.Bff.Program>().WithWebHostBuilder(builder =>
        {
            builder.UseEnvironment("Production");
            builder.ConfigureServices(services =>
            {
                services.RemoveAll<CatalogClient>();
                services.AddTransient(provider =>
                    new CatalogClient(upstream, provider.GetRequiredService<Microsoft.Extensions.Logging.ILogger<CatalogClient>>()));
            });
        });

    private sealed class FailingHandler(string failure) : HttpMessageHandler
    {
        protected override Task<HttpResponseMessage> SendAsync(HttpRequestMessage request, CancellationToken cancellationToken) =>
            failure switch
            {
                "down" => throw new HttpRequestException("private upstream details"),
                "timeout" => throw new TaskCanceledException("private upstream details"),
                "http-error" => Task.FromResult(new HttpResponseMessage(HttpStatusCode.InternalServerError)),
                _ => Task.FromResult(new HttpResponseMessage(HttpStatusCode.OK)
                {
                    Content = new StringContent(failure == "null" ? "null" : "not valid json",
                        System.Text.Encoding.UTF8, "application/json")
                })
            };
    }
}
