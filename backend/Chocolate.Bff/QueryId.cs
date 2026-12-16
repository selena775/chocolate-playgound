namespace Chocolate.Bff;

[HotChocolate.Types.ExtendObjectType(typeof(Query))]
public sealed class QueryId
{
    public Task<Chocolate?> GetChocolateByIdAsync(
        [Service] CatalogClient catalog,
        string id,
        CancellationToken cancellationToken) => catalog.GetChocolateByIdAsync(id, cancellationToken);
}
