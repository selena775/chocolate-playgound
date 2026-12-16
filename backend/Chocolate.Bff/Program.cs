using Microsoft.Extensions.Options;

namespace Chocolate.Bff;

public class Program
{
    public static void Main(string[] args)
    {
        var builder = WebApplication.CreateBuilder(args);
        builder.Services.AddOptions<CatalogOptions>()
            .BindConfiguration("Catalog")
            .Validate(options => Uri.TryCreate(options.BaseUrl, UriKind.Absolute, out var uri)
                && (uri.Scheme == Uri.UriSchemeHttp || uri.Scheme == Uri.UriSchemeHttps),
                "Catalog:BaseUrl must be an absolute HTTP or HTTPS URL.")
            .ValidateOnStart();
        builder.Services.AddHttpClient<CatalogClient>((services, client) =>
        {
            client.BaseAddress = new Uri(services.GetRequiredService<IOptions<CatalogOptions>>().Value.BaseUrl);
            client.Timeout = TimeSpan.FromSeconds(5);
        });
        builder.Services.AddHealthChecks();
        builder.Services.AddProblemDetails();
        builder.Services.AddSingleton<CatalogUpdates>();
        builder.AddGraphQL()
            .AddQueryType<Query>()
            .AddMutationType<AddChocolateMutation>()
            .AddSubscriptionType<ChocolateSubscription>()
            .AddTypeExtension<QueryId>()
            .ModifyRequestOptions(options => options.IncludeExceptionDetails = builder.Environment.IsDevelopment());

        var app = builder.Build();
        app.UseExceptionHandler();
        app.UseWebSockets();
        app.MapHealthChecks("/health");
        app.MapGraphQL("/graphql");
        app.Run();
    }
}
