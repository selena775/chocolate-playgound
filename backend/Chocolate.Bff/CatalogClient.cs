using System.Text.Json;

namespace Chocolate.Bff;

public sealed class CatalogOptions
{
    public string BaseUrl { get; init; } = "";
}

public sealed record Chocolate(
    [property: ID] string Id,
    string Name,
    string Description,
    int CocoaPercentage,
    int PriceInCents,
    string Currency);

public sealed class CatalogClient(HttpClient httpClient, ILogger<CatalogClient> logger)
{
    public async Task<IReadOnlyList<Chocolate>> GetChocolatesAsync(CancellationToken cancellationToken)
    {
        try
        {
            return await httpClient.GetFromJsonAsync<Chocolate[]>("/api/chocolates", cancellationToken)
                ?? throw new JsonException("The catalogue response was null.");
        }
        catch (Exception exception) when (
            exception is HttpRequestException or JsonException
            || exception is OperationCanceledException && !cancellationToken.IsCancellationRequested)
        {
            logger.LogError(exception, "Failed to fetch chocolates from the catalogue API.");
            throw new GraphQLException(ErrorBuilder.New()
                .SetMessage("The chocolate catalogue is unavailable. Please try again.")
                .SetCode("CATALOG_UNAVAILABLE")
                .Build());
        }
    }
}
