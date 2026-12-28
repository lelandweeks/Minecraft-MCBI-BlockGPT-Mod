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
| Deaths | Place, damage type and killer, from the integrated server. | Place, sent with the respawn, and the damage type and killer of the last damage the server sent. |
| Portal trips | The client's position before and after a dimension change made while standing in a nether portal. | The same. |
| Portal stars | The star the player presses on the Portals tab. | The same. |
| Containers | The block the open menu belongs to, from the integrated server. | The block clicked in the 2 seconds before, when the screen fits it. |
| Villager trades | The offers the game sends to the trade screen, and the villager clicked before it opened. | The same. |
| Where a villager is, and whether it is gone | Each villager with recorded trades that the client has loaded, checked once a second. It is gone when it dies, turns into a zombie villager, or stays missing for 5 seconds while the player is within 16 blocks of its last place. | The same. |
| Whose a container is | The player's clicks with a container in hand, and items that move from them into the open screen. | The same. |
| Paused time | Counted by the client every tick. | None. |
| Time in each chunk | Counted by the client every tick, without paused time. | Counted by the client every tick. |
| Trail | The client's position, compared with the last point every tick. | The same. |
| World record | The world's name and seed, from the integrated server. | The server list's name. No seed: servers do not send one. |
| Realm id | | Read from the game's chat report context, the one place it keeps the id. |

Favorite places are worked out from the time in each chunk when asked for, and are not stored.

## Threads

- Events are collected on the client thread, or on the integrated server's thread when they need the
  world.
- `JournalStore` owns the open journal on a thread of its own. Every file read and write runs there.
- New event lines are appended to `events.jsonl` within 5 seconds.
- `WorldSync` sends requests from a thread of its own, one at a time, and has `JournalStore` read and
  write the files.
- `state.json` is replaced as a whole at most every 30 seconds, and when the player leaves the
  world.

## Classes

| Class | Does |
| --- | --- |
| `JournalRecorder` | Listens to the game and hands events to `JournalStore`. |
| `Journal` | Holds the current state. It changes only by applying events, so replaying the log rebuilds it. An event that changes nothing is not logged. |
| `JournalFile` | Reads and writes the lines of `events.jsonl` and `state.json`. |
| `WorldFinder` | Finds which world, server or Realm the player joined. |
| `WorldKey` | Names the folder of a server or Realm. All worlds behind one server address share a journal. |
| `HistoryNumber` | Tells the histories of one server or Realm apart, and which one is in use. |
| `WorldIds` | Keeps this computer's id and the ids of single-player worlds. |
| `VillagerScreens`, `TradeOffers` | Match a trade screen to its villager and read its offers. |
| `VillagerFollower`, `MissingVillagers` | Follow the villagers with recorded trades and tell which are gone. |
| `SessionReader` | Finds the sessions in the log, for a recap. |
| `PlacedContainers`, `OpenContainer`, `PutDetector` | Tell which containers the player placed or put an item into. |
| `PauseTimer` | Adds up the paused time of a session. |
| `TrailSampler` | Picks the positions that make up the trail. |
| `ContainerOrigins`, `ContainerScreens` | Find the block an open container belongs to. |
| `RemovedContainers`, `ContainerRemoval` | Find recorded containers whose block is gone. |
| `LocateAnswer`, `LocateRequests` | Read the `/locate` answer and match it to the player's command. |
| `CarriedMaps`, `ExplorerMaps` | Find the structure a carried explorer map points to. |
| `ChunkTimer` | Counts the time in each chunk. |
| `ItemFormat` | Writes items with the game's item codec, and upgrades older ones with its data fixer. |
| `EventLog`, `LineOwners` | Read the log line by line and tell which computer recorded each line. |

## Sync

The classes are in `ai.mcbi.sync`.

| Class | Does |
| --- | --- |
| `WorldHistory` | The one check for whether world history may be sent. |
| `SyncClient` | Makes every request that carries world history. None starts without the check, and losing it stops the one in flight. |
| `WorldSync` | Downloads when a world opens, sends once a minute and when it closes, and deletes. |
| `PendingLines`, `SyncProgress` | Find the lines mcbi.ai does not hold yet. |
| `SyncFile` | Reads and writes `sync.json`. |
