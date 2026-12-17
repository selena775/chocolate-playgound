namespace Chocolate.Bff;

internal static class CatalogGraphQLErrors
{
    public static async Task<T> Execute<T>(Func<Task<T>> operation)
    {
        try
        {
            return await operation();
        }
        catch (CatalogUnavailableException exception)
        {
            throw new GraphQLException(ErrorBuilder.New()
                .SetMessage(exception.Message)
                .SetCode("CATALOG_UNAVAILABLE")
                .Build());
        }
        catch (InvalidChocolateException exception)
        {
            throw new GraphQLException(ErrorBuilder.New()
                .SetMessage(exception.Message)
                .SetCode("BAD_USER_INPUT")
                .Build());
        }
    }
}
