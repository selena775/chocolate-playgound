using System.Net;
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

public sealed record CreateChocolateInput(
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

    internal async Task<Chocolate?> GetChocolateByIdAsync(string id, CancellationToken cancellationToken)
    {
        if (string.IsNullOrEmpty(id) || id is "." or "..")
        {
            return null;
        }

        try
        {
            using var response = await httpClient.GetAsync(
                $"/api/chocolates/{Uri.EscapeDataString(id)}", cancellationToken);
            if (response.StatusCode == HttpStatusCode.NotFound)
            {
                return null;
            }

            response.EnsureSuccessStatusCode();
            return await response.Content.ReadFromJsonAsync<Chocolate>(cancellationToken: cancellationToken)
                ?? throw new JsonException("The catalogue response was null.");
        }
        catch (Exception exception) when (
            exception is HttpRequestException or JsonException
            || exception is OperationCanceledException && !cancellationToken.IsCancellationRequested)
        {
            logger.LogError(exception, "Failed to fetch chocolate by ID {Id} from the catalogue API.", id);
            throw new GraphQLException(ErrorBuilder.New()
                .SetMessage("The chocolate catalogue is unavailable. Please try again.")
                .SetCode("CATALOG_UNAVAILABLE")
                .Build());
        }
    }

    public async Task<Chocolate> CreateChocolateAsync(CreateChocolateInput input, CancellationToken cancellationToken)
    {
        try
        {
            using var response = await httpClient.PostAsJsonAsync("/api/chocolates", input, cancellationToken);
            if (response.StatusCode == HttpStatusCode.BadRequest)
            {
                throw new GraphQLException(ErrorBuilder.New()
                    .SetMessage("Name and description are required; cocoa must be 0-100, price must be non-negative, and currency must be a supported uppercase ISO code.")
                    .SetCode("BAD_USER_INPUT")
                    .Build());
            }

            response.EnsureSuccessStatusCode();
            return await response.Content.ReadFromJsonAsync<Chocolate>(cancellationToken: cancellationToken)
                ?? throw new JsonException("The catalogue response was null.");
        }
        catch (Exception exception) when (
            exception is HttpRequestException or JsonException
            || exception is OperationCanceledException && !cancellationToken.IsCancellationRequested)
        {
            logger.LogError(exception, "Failed to create a chocolate in the catalogue API.");
            throw new GraphQLException(ErrorBuilder.New()
                .SetMessage("The chocolate catalogue is unavailable. Please try again.")
                .SetCode("CATALOG_UNAVAILABLE")
                .Build());
        }
    }
}
