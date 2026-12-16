using System.Net;
using System.Net.Http.Json;
using System.Text.Json;
using Chocolate.Bff;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.Mvc.Testing;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.DependencyInjection.Extensions;

namespace Playground.Tests;

public sealed class PlaygroundTests
{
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
