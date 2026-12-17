namespace Chocolate.Bff;

[QueryType]
public sealed partial class QueryId
{
    public Task<Chocolate?> GetChocolateByIdAsync(
        [Service] CatalogClient catalog,
        string id,
        CancellationToken cancellationToken) =>
        CatalogGraphQLErrors.Execute(() => catalog.GetChocolateByIdAsync(id, cancellationToken));
}
