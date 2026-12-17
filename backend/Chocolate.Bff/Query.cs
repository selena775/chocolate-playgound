namespace Chocolate.Bff;

[QueryType]
public sealed partial class Query
{
    public Task<IReadOnlyList<Chocolate>> GetChocolatesAsync(
        [Service] CatalogClient catalog,
        CancellationToken cancellationToken) =>
        CatalogGraphQLErrors.Execute(() => catalog.GetChocolatesAsync(cancellationToken));
}
