namespace Catalog.Api;

public class Program
{
    public static void Main(string[] args)
    {
        var builder = WebApplication.CreateBuilder(args);
        builder.Services.AddSingleton<ChocolateCatalog>();
        builder.Services.AddProblemDetails();
        builder.Services.AddHealthChecks();

        var app = builder.Build();
        app.UseExceptionHandler();
        app.MapHealthChecks("/health");
        app.MapGet("/api/chocolates", (ChocolateCatalog catalog) => catalog.GetAll());
        app.MapGet("/api/chocolates/{id}", (string id, ChocolateCatalog catalog) =>
            catalog.Find(id) is { } chocolate
                ? Results.Ok(chocolate)
                : Results.NotFound());
        app.MapPost("/api/chocolates", (CreateChocolateInput input, ChocolateCatalog catalog) =>
        {
            if (!ChocolateCatalog.IsValid(input))
            {
                return Results.ValidationProblem(new Dictionary<string, string[]>
                {
                    ["input"] = ["Name and description are required; cocoa must be 0-100, price must be non-negative, and currency must be a supported uppercase ISO code."]
                });
            }

            var chocolate = catalog.Add(input);
            return Results.Created($"/api/chocolates/{chocolate.Id}", chocolate);
        });
        app.Run();
    }
}
