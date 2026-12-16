using System.Globalization;

namespace Catalog.Api;

public sealed record Chocolate(
    string Id,
    string Name,
    string Description,
    int CocoaPercentage,
    int PriceInCents,
    string Currency);

public sealed record CreateChocolateInput(
    string Name,
    string Description,
    int CocoaPercentage,
    int PriceInCents,
    string Currency);

public sealed class ChocolateCatalog
{
    private static readonly HashSet<string> SupportedCurrencies = CultureInfo
        .GetCultures(CultureTypes.SpecificCultures)
        .Select(culture => new RegionInfo(culture.Name).ISOCurrencySymbol)
        .ToHashSet(StringComparer.Ordinal);

    private readonly Lock sync = new();
    private readonly List<Chocolate> chocolates =
    [
        new("dark-70", "Dark chocolate", "Rich dark chocolate with a smooth finish.", 70, 450, "AUD"),
        new("milk-35", "Milk chocolate", "Creamy milk chocolate for everyday treats.", 35, 350, "AUD"),
        new("dark-85", "Extra dark chocolate", "Intense cocoa with a pleasantly bitter finish.", 85, 550, "AUD")
    ];

    public IReadOnlyList<Chocolate> GetAll()
    {
        lock (sync) return chocolates.ToArray();
    }

    public Chocolate? Find(string id)
    {
        lock (sync) return chocolates.FirstOrDefault(chocolate => chocolate.Id == id);
    }

    public static bool IsValid(CreateChocolateInput input) =>
        !string.IsNullOrWhiteSpace(input.Name)
        && !string.IsNullOrWhiteSpace(input.Description)
        && input.CocoaPercentage is >= 0 and <= 100
        && input.PriceInCents >= 0
        && input.Currency is not null
        && SupportedCurrencies.Contains(input.Currency);

    public Chocolate Add(CreateChocolateInput input)
    {
        var chocolate = new Chocolate(Guid.NewGuid().ToString("N"), input.Name.Trim(),
            input.Description.Trim(), input.CocoaPercentage, input.PriceInCents, input.Currency);
        lock (sync) chocolates.Add(chocolate);
        return chocolate;
    }
}
