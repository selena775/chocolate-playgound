namespace Chocolate.Bff;

public sealed class Query
{
    public Task<IReadOnlyList<Chocolate>> GetChocolatesAsync(
        [Service] CatalogClient catalog,
        CancellationToken cancellationToken) => catalog.GetChocolatesAsync(cancellationToken);
}
