namespace Chocolate.Bff;

[GraphQLName("Mutation")]
public sealed class AddChocolateMutation
{
    public async Task<Chocolate> CreateChocolateAsync(
        CreateChocolateInput input,
        [Service] CatalogClient catalog,
        [Service] CatalogUpdates updates,
        CancellationToken cancellationToken)
    {
        var chocolate = await catalog.CreateChocolateAsync(input, cancellationToken);
        updates.Publish();
        return chocolate;
    }
}
