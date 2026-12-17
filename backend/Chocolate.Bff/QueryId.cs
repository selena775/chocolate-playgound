namespace Chocolate.Bff;

[QueryType]
public sealed partial class QueryId
{
    public Task<Chocolate?> GetChocolateByIdAsync(
        [Service] CatalogClient catalog,
        string id,
        CancellationToken cancellationToken) =>
        CatalogGraphQLExceptionHandler.ExecuteAsync(() => catalog.GetChocolateByIdAsync(id, cancellationToken));
}
