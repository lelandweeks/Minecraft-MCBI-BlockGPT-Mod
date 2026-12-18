# World journal design

How the mod records the journal. The files it writes are described in
[journal-format.md](journal-format.md).

## Where the data comes from

The journal holds only what the game states. In single-player the mod reads the integrated server,
the one the game runs for the world on the player's computer. On a server it has only what that
server sends to the client.

| Data | Single-player | Server |
| --- | --- | --- |
| Chunks and biomes | Each chunk the client loads, once a session. | The same. |
| Structures | Looked up on the integrated server for each new chunk, at most 32 chunks a tick. | Nothing: servers do not send structures. |
| Located structures | The answer to the player's own `/locate structure`, and carried explorer maps, checked once a second. | The `/locate structure` answer only: a map's dimension is not sent to the client. |
| Deaths | Place, damage type and killer, from the integrated server. | Place only, sent with the respawn. |
| Portal trips | The client's position before and after a dimension change made while standing in a nether portal. | The same. |
| Containers | The block the open menu belongs to, from the integrated server. | The block clicked in the 2 seconds before, when the screen fits it. |
| Time in each chunk | Counted by the client every tick, without paused time. | Counted by the client every tick. |

Favorite places are worked out from the time in each chunk when asked for, and are not stored.

## Threads

- Events are collected on the client thread, or on the integrated server's thread when they need the
  world.
- `JournalStore` owns the open journal on a thread of its own. Every file read and write runs there.
- New event lines are appended to `events.jsonl` within 5 seconds.
- `state.json` is replaced as a whole at most every 30 seconds, and when the player leaves the
  world.

## Classes

| Class | Does |
| --- | --- |
| `JournalRecorder` | Listens to the game and hands events to `JournalStore`. |
| `Journal` | Holds the current state. It changes only by applying events, so replaying the log rebuilds it. An event that changes nothing is not logged. |
| `JournalFile` | Reads and writes the lines of `events.jsonl` and `state.json`. |
| `WorldKey` | Names the folder of a server or Realm. All worlds behind one server address share a journal. |
| `ContainerOrigins`, `ContainerScreens` | Find the block an open container belongs to. |
| `RemovedContainers`, `ContainerRemoval` | Find recorded containers whose block is gone. |
| `LocateAnswer`, `LocateRequests` | Read the `/locate` answer and match it to the player's command. |
| `CarriedMaps`, `ExplorerMaps` | Find the structure a carried explorer map points to. |
| `ChunkTimer` | Counts the time in each chunk. |
| `ItemFormat` | Writes items with the game's item codec, and upgrades older ones with its data fixer. |
