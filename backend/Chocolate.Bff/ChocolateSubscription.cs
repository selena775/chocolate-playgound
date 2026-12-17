using HotChocolate.Execution;

namespace Chocolate.Bff;

[SubscriptionType]
public sealed partial class ChocolateSubscription
{
    [Subscribe(With = nameof(SubscribeToChocolates))]
    public Task<IReadOnlyList<Chocolate>> ChocolatesChanged(
        [EventMessage] bool changed,
        [Service] CatalogClient catalog,
        CancellationToken cancellationToken) =>
        CatalogGraphQLExceptionHandler.ExecuteAsync(() => catalog.GetChocolatesAsync(cancellationToken));

    public static ISourceStream<bool> SubscribeToChocolates([Service] CatalogUpdates updates) => updates.Subscribe();
}
