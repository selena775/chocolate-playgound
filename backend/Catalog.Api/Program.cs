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
        app.Run();
    }
}
