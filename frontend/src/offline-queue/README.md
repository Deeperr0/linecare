# Offline queue

Keeps data on the device until the server has confirmed it. Plain TypeScript, no React and no
packages. Copy the folder to use it somewhere else.

```ts
const queue = createQueue<Stop>({
  storage: indexedDbStorage('my-app'),
  owner: () => currentUserId,
  send: async (item, freshSignIn) => {
    const response = await fetch(`/api/stops/${item.id}`, { method: 'PUT', /* ... */ })
    return { status: response.status }
  },
})

await queue.add(crypto.randomUUID(), stop) // stored on this device when it resolves
window.addEventListener('online', () => queue.retry())
```

## What happens with an answer

| Answer | The queue |
|---|---|
| 2xx | removes the item |
| none, 5xx, 408, 429 | keeps it and waits 2, 4, 8 seconds and so on, up to 5 minutes |
| 401 | asks for a fresh sign-in once, then waits like above |
| other 4xx | keeps it as `needs-attention`, because the same request would fail again |

## What the server must do

A reply can get lost after the server saved the item. The queue then sends it again. So the server
must accept the same ID twice without a second effect. That is **at least once** delivery with
harmless repeats, and not "exactly once".

## Limits

- Clearing the browser data deletes unsent items.
- Items are only sent while the page is open.
- Only the person who created an item can send it.
- It doesn't trust the browser's "online" flag. Wi-Fi without internet also counts as online, so the
  flag is only a reason to try earlier.
