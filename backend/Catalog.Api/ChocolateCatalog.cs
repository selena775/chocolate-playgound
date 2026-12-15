namespace Catalog.Api;

public sealed record Chocolate(
    string Id,
    string Name,
    string Description,
    int CocoaPercentage,
    int PriceInCents,
    string Currency);

public sealed class ChocolateCatalog
{
    private readonly IReadOnlyList<Chocolate> chocolates = Array.AsReadOnly<Chocolate>(
    [
        new("dark-70", "Dark chocolate", "Rich dark chocolate with a smooth finish.", 70, 450, "AUD"),
        new("milk-35", "Milk chocolate", "Creamy milk chocolate for everyday treats.", 35, 350, "AUD"),
        new("dark-85", "Extra dark chocolate", "Intense cocoa with a pleasantly bitter finish.", 85, 550, "AUD")
    ]);

    public IReadOnlyList<Chocolate> GetAll() => chocolates;

    public Chocolate? Find(string id) => chocolates.FirstOrDefault(chocolate => chocolate.Id == id);
}
