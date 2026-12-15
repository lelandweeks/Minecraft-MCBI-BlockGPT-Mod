# World journal design

How mature mods record each kind of journal data, and what the journal does as a result.

## Sources

| Project | Version read | License | Read |
| --- | --- | --- | --- |
| Chest Tracker | 2.6.7 for 1.21.4 (archived), unofficial port 2.8.4 for 26.4 | LGPL-3.0 | Source |
| Ledger | 1.3.26 for 26.4 | LGPL-3.0 | Source and a single-player test |
| CoreProtect | API v13, plugin 25.0 | Artistic-2.0 | Source and docs.coreprotect.net/api |
| Xaero's Minimap, World Map | 26.4 | All rights reserved | Public descriptions, FAQ, changelogs |
| Charted | 26.4 | All rights reserved | Public wiki and FAQ |

Ledger does not run in single-player. With Ledger 1.3.26 and Fabric Language Kotlin in a throwaway 26.4 client, a single-player world set off TNT. Fabric Loader skipped Ledger, and no database was written. Its `fabric.mod.json` declares `"environment": "server"` and only a dedicated-server entrypoint. Exact single-player data has to come from our own code reading the integrated server.

## How existing mods do it

| Data | Best existing approach | Exact or inferred |
| --- | --- | --- |
| Containers | Chest Tracker gives the next container screen to the last block right-clicked, and reads the slots on close. It forgets the click on an entity click, a sent command, or a screen close. It checks neither the elapsed time nor whether the screen fits the block. Ledger, server side, stores the block entity's position on the menu in `ServerPlayer.openMenu`. | Chest Tracker inferred. Ledger exact, dedicated server only. |
| Double, ender, shulker | Chest Tracker keys a double chest by the half with the lower packed position, read from the block state. It keeps one ender chest per server, and stores shulker items whole with their contents. | Exact |
| Broken containers | Chest Tracker deletes a remembered container within 32 blocks whose block entity is gone or no longer accepts the stored block. Anti-xray plugins cause false deletions (its issue #68). | Exact, with that one false case |
| Structures | No studied mod. The server never sends structure data to clients. | None |
| Biomes | Xaero's World Map keeps a biome per block column, from the chunk data the server sends. | Exact as sent |
| Explored chunks | Xaero and Charted record every chunk the server sends, in per-dimension region files of 32×32 chunks. | Exact as sent |
| Deaths | Xaero and Charted place a waypoint, by an undocumented method. Ledger and CoreProtect log a kill with its cause, server side. | Map mods inferred |
| Portal trips | Charted can mark each Nether portal used, on both sides and linked, by an undocumented method. No other studied mod records trips. | Inferred |
| World identity | Chest Tracker keys by save folder, LAN message of the day, Realms id or server address, then dimension. Sub-worlds behind one address split only when the player picks. Xaero uses manual choice, the world spawn, or a level id a server-side mod sends. Charted compares spawn, seed and terrain, and reads ids sent for other map mods. | Address exact, sub-worlds inferred |

## What can be recorded exactly

| Data | Single-player, from the integrated server | Multiplayer, no server plugin |
| --- | --- | --- |
| Containers | Exact: the server player's open menu leads to its block entity, with no mixin. | Contents exact. Position inferred from the click and screen type. Plugin menus cannot be placed. |
| Structures | Exact, from the structure manager. | Not possible. |
| Located structures | Exact: the answer to `/locate`, and explorer maps with the dimension in the world's map data. | The answer to `/locate` is exact. Maps are not possible: their dimension is never sent to the client. |
| Biomes, explored chunks | Exact. | Exact as sent. |
| Deaths | Exact place and cause, from `ServerLivingEntityEvents.AFTER_DEATH`. | Exact place, from the last death location sent with the respawn. No cause. |
| Portal trips | As multiplayer. `AFTER_PLAYER_CHANGE_LEVEL` does not say what caused the change. | Positions exact. The portal is inferred from the portal effect and the dimension change. |
| World identity | Save folder name, until the world is renamed. | Address exact. Sub-worlds need an id from the server. |

## What the journal does

| Data | Approach | Reason |
| --- | --- | --- |
| Containers | Our own. Single-player reads the integrated server's open menu. Multiplayer matches the screen to the block clicked within 2 s, only when the screen type fits the block, and records nothing otherwise. From Chest Tracker: the click is forgotten when the player clicks an entity or sends a command, and a container whose block is gone is removed. | Our match is stricter than Chest Tracker's, whose missing checks let commands and plugin menus land on chests (issues #67, #212). Removal checks the block entity with no mixin, and only counts a place within 8 blocks and open to view, so anti-xray cannot cause it (Chest Tracker issue #68). Records without a place could never be updated or removed. |
| Structures | Our own, from the integrated server, for every chunk the client loads. | No other mod does it. |
| Located structures | The parts of the `/locate` answer, only when it answers the player's own `/locate structure`. In single-player, also explorer maps whose item and marker are a pair the game makes and whose structure starts at that position in the world. | Exact on both. A marker alone can be put on a map to any structure by a data pack. |
| Biomes | The biome set of each chunk as the client loads it. | Exact on both. |
| Explored chunks | Every chunk the client loads, recorded once. In single-player, structures are looked up for each, at most 32 chunks per tick. | Map mods record the whole render distance, exact as sent. |
| Deaths | Single-player: place, damage type and killer's entity type from `ServerLivingEntityEvents.AFTER_DEATH` on the integrated server. Multiplayer: the death location the server sends with the respawn. | Exact on both, and more exact than the map mods. |
| Portal trips | Our own, unchanged. | No studied mod does better. |
| Time per chunk | The client counts the time the player spends in each chunk, skipping paused single-player time, loading and frozen-game gaps, and logs it at most once a minute and on leaving. Favorite places are worked out from these totals when asked, never stored. | Exact on both. |
| World identity | One journal per server address, in the game folder. A Realm is keyed by its name, since the client is not told its id. A single-player journal lives in the world's save folder. | Chest Tracker's default. Automatic sub-world detection is inferred, and listening on map mods' channels got Charted players kicked. The 26.4 client is not sent a hashed seed, so the seed cannot tell worlds apart. |
| Integrations | None. | The Chest Tracker port is unofficial and its upstream archived. Ledger does not run in single-player. |

## Licensing

| Use | Allowed | Requires |
| --- | --- | --- |
| Reimplementing an approach (everything above) | Yes, for all sources. Licenses cover code, not methods. | Our own code from the described behavior, not translated line by line. |
| Optional runtime integration with Ledger or Chest Tracker | Yes. The mod stays MIT. | Do not ship their jars. Keep the calls behind `FabricLoader.isModLoaded`. Leland approves the dependency. |
| Copying LGPL code | Not recommended. | The copied parts stay LGPL-3.0 with notices, and users must be able to replace them. |
| A server plugin calling CoreProtect's API | Yes. Section 9 excludes works that only use the package. | Do not shade CoreProtect. Soft dependency. No implied endorsement. |
| Copying CoreProtect code | Not recommended. | Section 4: document the changes, and rename or license the copy under Artistic-2.0. |
| Xaero, Charted | Ideas from public documentation only. | No code. No reading or writing their files. |

## Journal code

| Part | Status | Notes |
| --- | --- | --- |
| `JournalStore` | Kept | Its own thread and atomic moves. Now appends events within 5 s and rewrites the state at most every 30 s. |
| `JournalFile` | Replaced | Reads and writes `events.jsonl` lines and `state.json`, and rebuilds the state from the log. |
| `Journal` | Kept | The current state. Every change is an event it applies, so replaying the log rebuilds it. |
| `WorldKey` | Kept | Names server and Realm folders. Single-player uses the save folder. |
| `ContainerOrigins.fromServer` | Kept | Exact. Ledger needs two mixins for the same result. |
| `ContainerScreens`, 2 s click window | Kept | The click is forgotten on `UseEntityCallback` and `ClientSendMessageEvents.COMMAND`. |
| `ContainerOrigin.Unplaced` | Removed | A container screen with no fitting click is not recorded. |
| `ItemReader`, `StoredItem` | Replaced | `ItemFormat` writes items with the game's item codec, and upgrades older ones through the game's data fixer. |
| `StructureSightings`, deaths, portal trips, chunk biomes | Kept | Exact, or nothing better exists. Chunks and structures now come from every chunk the client loads, tracked by `NewChunks`. Single-player deaths now come from the integrated server, with their cause. |
| `ChunkTimer` | Added | Counts the time in each chunk on every client tick, skipping paused and loading time and gaps over 5 s, and hands out whole seconds at most once a minute for `JournalRecorder` to record. |
| Container removal | Added | `RemovedContainers` checks loaded containers once a second; `ContainerRemoval` removes one only when its place is within 8 blocks and open to view, so anti-xray cannot cause a removal. |
| `LocateAnswer`, `LocateRequests` | Added | Read the parts of the `/locate` answer, and match it to the player's own command. |
| `CarriedMaps`, `ExplorerMaps` | Added | Read carried explorer maps on the integrated server once a second, and check that the structure starts where the map points. |

## Storage

An event log and a current state, in one folder per world: `mcbi/journal/` inside the save folder in single-player, `mcbi/journal/<world key>/` in the game folder otherwise. The format is in [journal-format.md](journal-format.md).

| File | Holds | Written |
| --- | --- | --- |
| `events.jsonl` | One JSON object per line: schema version, game data version, type, time, data. An event that changes nothing is not logged. | Appended on the journal thread within 5 s. Never rewritten; an unfinished last line from a crash is cut. |
| `state.json` | The whole journal and how many log lines it reflects. | Atomic move on the journal thread, at most every 30 s and on leaving the world. Rebuilt from the log when missing, unreadable or behind. |

Ledger shows that a batched append-only log scales and answers "what happened when". Chest Tracker shows that lookups need current state.

## Decisions

| Question | Decision | Built |
| --- | --- | --- |
| 1. Which chunks count as explored? | Every chunk the client loads, with its biomes. | Yes |
| 2. Several worlds behind one server address? | One journal per address. No detection yet. | Yes |
| 3. Where does a single-player journal live? | Inside the world's save folder. | Yes |
| 4. Item format? | The game's item codec with a data version stamp. | Yes |
| 5. MCBI server plugin? | No. | Yes |
