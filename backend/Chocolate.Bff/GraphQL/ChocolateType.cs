namespace Chocolate.Bff;

public sealed class ChocolateType : ObjectType<Chocolate>
{
    protected override void Configure(IObjectTypeDescriptor<Chocolate> descriptor)
    {
        descriptor.Field(chocolate => chocolate.Id)
            .Type<NonNullType<IdType>>();
    }
}
