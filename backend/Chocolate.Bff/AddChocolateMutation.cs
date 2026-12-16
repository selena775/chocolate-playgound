namespace Chocolate.Bff;

[GraphQLName("Mutation")]
public sealed class AddChocolateMutation
{
    public Task<Chocolate> CreateChocolateAsync(
        CreateChocolateInput input,
        [Service] CatalogClient catalog,
        CancellationToken cancellationToken) => catalog.CreateChocolateAsync(input, cancellationToken);
}
