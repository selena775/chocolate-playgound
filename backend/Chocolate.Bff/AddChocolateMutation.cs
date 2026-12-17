namespace Chocolate.Bff;

[MutationType]
public sealed partial class AddChocolateMutation
{
    public async Task<Chocolate> CreateChocolateAsync(
        CreateChocolateInput input,
        [Service] CatalogClient catalog,
        [Service] CatalogUpdates updates,
        CancellationToken cancellationToken)
    {
        var chocolate = await CatalogGraphQLExceptionHandler.ExecuteAsync(() => catalog.CreateChocolateAsync(input, cancellationToken));
        updates.Publish();
        return chocolate;
    }
}
