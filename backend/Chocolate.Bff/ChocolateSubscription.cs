using HotChocolate.Execution;

namespace Chocolate.Bff;

[GraphQLName("Subscription")]
public sealed class ChocolateSubscription
{
    [Subscribe(With = nameof(SubscribeToChocolates))]
    public Task<IReadOnlyList<Chocolate>> ChocolatesChanged(
        [EventMessage] bool changed,
        [Service] CatalogClient catalog,
        CancellationToken cancellationToken) => catalog.GetChocolatesAsync(cancellationToken);

    public ISourceStream<bool> SubscribeToChocolates([Service] CatalogUpdates updates) => updates.Subscribe();
}
