using System.Threading.Channels;
using HotChocolate.Execution;

namespace Chocolate.Bff;

public sealed class CatalogUpdates
{
    private readonly Lock sync = new();
    private readonly HashSet<Channel<bool>> subscribers = [];

    public ISourceStream<bool> Subscribe()
    {
        var channel = Channel.CreateBounded<bool>(new BoundedChannelOptions(1)
        {
            FullMode = BoundedChannelFullMode.DropWrite,
            SingleReader = true
        });
        lock (sync)
        {
            subscribers.Add(channel);
            channel.Writer.TryWrite(true);
        }
        return new Stream(this, channel);
    }

    public void Publish()
    {
        lock (sync)
        {
            foreach (var channel in subscribers)
                channel.Writer.TryWrite(true);
        }
    }

    private void Remove(Channel<bool> channel)
    {
        lock (sync) subscribers.Remove(channel);
        channel.Writer.TryComplete();
    }

    private sealed class Stream(CatalogUpdates owner, Channel<bool> channel) : ISourceStream<bool>
    {
        public IAsyncEnumerable<bool> ReadEventsAsync() => channel.Reader.ReadAllAsync();

        async IAsyncEnumerable<object?> ISourceStream.ReadEventsAsync()
        {
            await foreach (var item in ReadEventsAsync())
                yield return item;
        }

        public ValueTask DisposeAsync()
        {
            owner.Remove(channel);
            return ValueTask.CompletedTask;
        }
    }
}
