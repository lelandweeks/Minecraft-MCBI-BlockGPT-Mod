# World history format

World history is called the journal in the mod's code, folders and files. The mod keeps one folder per
world, and one more for each [new history](#new-histories) of a server or Realm. This page describes schema version 6.

## Folders

| World | World history folder |
| --- | --- |
| Single-player | `mcbi/journal/` inside the world's save folder, so it moves with the world |
| Server | `mcbi/journal/server_<address>/` in the game folder, the address as it is saved in the server list, lowercased |
| Realm | `mcbi/journal/realm_<id>/` in the game folder, the id the one the game gives the Realm, so a renamed Realm keeps its world history |

In folder names, letters, digits, `.`, `_` and `-` are kept as they are. Every other character is
written as `%` and two hex digits for each of its UTF-8 bytes, so `play.example.com:25566`
becomes `server_play.example.com%3A25566`.

### New histories

A server or Realm can start a new map and keep its address, so the player can start a new history
there. The first history has the folder above and the `world_id` under
[World identity](#world-identity). The next one's `world_id` has `#2` after it, then `#3` and so on,
and its folder is named from that id:

| History | `world_id` | Folder |
| --- | --- | --- |
| First of a server | `play.example.com:25566` | `server_play.example.com%3A25566` |
| Second of a server | `play.example.com:25566#2` | `server_play.example.com%3A25566%232` |
| Second of a Realm | `8123456#2` | `realm_8123456%232` |

The history in use is the one with the highest number whose folder exists. Nothing else stores which
one it is. The `name` in its `world` line has the number too, as in `CommunityCraft (2)`.

### Files

Each folder holds two files, [`place_names.json`](#place-names) once names were asked for,
[`sync.json`](#sync) once the world was synced, [`dropped_items.json`](#dropped-items) while the
player has items on the ground, and [`portal-pictures/`](#portal-pictures) once a picture was saved:

| File | Holds |
| --- | --- |
| `events.jsonl` | Every change to the world history, one JSON object per line, oldest first. Lines are only ever added. |
| `state.json` | The world history as it stands after the first `event_count` lines of `events.jsonl`. |

Applying every line of `events.jsonl` in order gives the same world history as `state.json`. The state
leaves out `trail`, `session_start` and `session_end` lines, which are only in `events.jsonl`. When
`state.json` is missing, cannot be read, or reflects fewer lines than the log holds, the mod applies
the lines it does not reflect and writes it again. A last line without a line break was cut off
mid-write and is removed.

## Versions

Every line and state names its `schema_version`. A reader must refuse a line or a state whose
version is higher than the one it knows. The mod does so and leaves both files untouched.

The mod reads versions 2 to 6, and writes version 6. One `events.jsonl` can hold lines of several
versions.

| Version | Adds | In a lower version |
| --- | --- | --- |
| 3 | `chunk_time` lines and the state's `chunk_seconds` | No time is recorded. |
| 4 | `has_ship` on End Cities | Whether an End City has a ship is not known. A `has_ship` makes the world history invalid. |
| 5 | `structure_located`, `world`, `trail` and `favorite_place` lines, and the state's `located_structures`, `world` and `favorite_places` | None of these is recorded. One of these lines makes the world history invalid. A version 4 world history gets its `world` line the next time the world is opened. |
| 6 | `session_start`, `session_end`, `villager_trades`, `container_placed` and `container_filled` lines, the state's `villager_trades`, `placed_containers` and `filled_containers`, and `cause` and `killer` on a death on a server | None of these is recorded. One of these lines makes the world history invalid. On a server, whose a recorded container is is not known. |

Version 0.2.0 of the mod writes version 6 without `villager_seen`, `villager_gone` and `portal_star`
lines, and leaves `villager_sightings` and `portal_stars` out of a state it writes. It refuses a log
in which it finds one of these lines after those its state reflects, and stops downloading a world
from mcbi.ai at one. When one of the fields is missing, the mod reads the lines the state reflects
again for its lines.

## Event lines

Every line has these fields, followed by the fields of its type:

| Field | Type | Meaning |
| --- | --- | --- |
| `schema_version` | integer | The format version, `6` for this page. |
| `data_version` | integer | The game's data version when the line was written, which says which item format its items use. |
| `type` | string | One of the types below. |
| `time` | time | When it happened. |

| Type | Fields | Written when |
| --- | --- | --- |
| `chunk_loaded` | `dimension`, `x`, `z`, `biomes` | The client loads a chunk for the first time: every chunk within render distance, not only those the player enters. When world history is turned on in a world, or a new history is started, every chunk the client already holds counts as loaded then. |
| `structure_seen` | `id`, `dimension`, `start_chunk`, `box`, and `has_ship` on an End City | A structure's piece first reaches a chunk the client loaded, or an End City recorded without `has_ship` has a piece in a chunk the client loads. Single-player only. |
| `structure_located` | `id`, `dimension`, `x`, `z`, `source` | The game names a structure and gives its position. No line is written when one with the same `id`, `dimension`, `x` and `z` is recorded. |
| `death` | `place`, `cause` and `killer` | The player dies. |
| `portal_trip` | `from`, `to` | The player travels through a nether portal. |
| `portal_star` | `place`, `starred` | The player presses a portal's star on the Portals tab. |
| `container_seen` | `places`, `block`, `items` | The player closes a container whose contents differ from its record. On a shared world, only when the container is the player's. See [Containers](#containers). |
| `container_placed` | `place`, `other_half` and `block` | The player places a container's block. `other_half` only when it is a chest that joined another. |
| `container_filled` | `places` | The player puts an item into a container that has a place not recorded as filled. |
| `container_gone` | `places` | A recorded container's block is seen to be gone. `places` are its record's places, or the one place of a `container_placed` or `container_filled` line. |
| `ender_chest_seen` | `items`, and `sent_items` or `complete` | The player closes their ender chest and its contents differ from its record, or its record is from an earlier day in UTC or from another computer. Also when the world is opened and its record has neither `sent_items` nor `complete`: the same `time` and `items` again, with `sent_items`. See [Items](#items). |
| `world` | `world_id`, `name`, `kind`, `game_version`, `seed` in single-player, and `device_id` | The world is opened and one of these differs from the last `world` line. |
| `trail` | `place` | The player joins the world, is 8 blocks or more in a straight line from the last `trail` line's place, changes dimension, or is moved by the server, as in a teleport. |
| `favorite_place` | `dimension`, `x`, `z`, `name`, `kind` | BlockGPT names a favorite place. `x` and `z` are the chunk the place had the most time in. |
| `session_start` | | The mod opens the world history: the player joins the world, turns world history on in it, or starts a new history. |
| `session_end` | `paused_seconds` | The mod closes the world history: the player leaves the world, closes the game, turns world history off or starts a new history. |
| `villager_trades` | `villager_id`, `profession`, `level`, `place`, `offers` | The player opens a villager's trade screen, every time. |
| `villager_seen` | `villager_id`, `place` | A villager with recorded trades stops being loaded, or the player leaves, and it is 16 blocks or more from its last place. Also when one recorded as gone is seen again. |
| `villager_gone` | `villager_id` | A villager with recorded trades dies while loaded, or is not there: for 5 seconds the player is within 16 blocks of its last place, the chunks around it are loaded and the villager is not. |
| `chunk_time` | `chunk_seconds` | At most once a minute while the player is in the world, and when they leave it, for the time counted since the last such line. Paused single-player time, loading screens, and gaps of more than 5 seconds between game ticks, as when the game freezes or the computer sleeps, do not count. No line is written when no whole second was counted. |

## State

`state.json` is one JSON object:

| Field | Type | Meaning |
| --- | --- | --- |
| `schema_version` | integer | `6`. |
| `data_version` | integer | The game's data version when it was written. |
| `event_count` | integer | How many lines of `events.jsonl` it reflects. |
| `chunks` | list | One `chunk_loaded` object per chunk, from when it first loaded. |
| `structures` | list | One `structure_seen` object per structure, with the time it was first seen. |
| `located_structures` | list | One `structure_located` object per `id`, `dimension`, `x` and `z`, with the time and source it was first recorded from. |
| `deaths` | list | Every `death`. |
| `portal_trips` | list | Every `portal_trip`. |
| `portal_stars` | list | The latest `portal_star` of each `place`, also where the star was taken away, in the log's order. |
| `containers` | list | The current `container_seen` record of each container. |
| `ender_chest` | object | The `ender_chest_seen` record with the newest `time`, from any computer. Missing until the player opens one. |
| `chunk_seconds` | list | The total `seconds` spent in each chunk, one chunk time object per chunk. |
| `favorite_places` | list | The latest `favorite_place` of each chunk. |
| `villager_trades` | list | The latest `villager_trades` of each `villager_id`. |
| `villager_sightings` | list | The latest `villager_seen` or `villager_gone` of each `villager_id`. One without a `place` is a `villager_gone`. |
| `placed_containers` | list | The latest `container_placed` of each `place` whose container is not gone, latest last. |
| `filled_containers` | list of place | Each place of the `container_filled` lines whose container is not gone. |
| `world` | object | The latest `world`. Missing until a version of the mod that writes it opens the world. |

Each object in these lists has the same fields as its event line, without `schema_version`,
`data_version` and `type`, except `chunk_seconds`, whose chunk time objects are described under
Fields, and `filled_containers`, a list of places.

## Fields

| Field | Type | Meaning |
| --- | --- | --- |
| `time` | string | An ISO 8601 instant in UTC, such as `2026-12-13T10:15:30Z`, from the player's clock. |
| `dimension` | string | Dimension id, such as `minecraft:overworld`. |
| `x`, `z` in a chunk | integer | Chunk coordinates, the block coordinates divided by 16 and rounded down. |
| `biomes` | list of string | Every biome id the chunk held when it first loaded, sorted. The game keeps a biome for each 4×4×4 block cell, so a chunk often holds several. |
| `id` | string | Structure id, such as `minecraft:village_plains`. On a `structure_located` line it can also be a structure tag, such as `#minecraft:village`. |
| `x`, `z` on a `structure_located` line | integer | The block position the game gives for the structure, the one `/locate` shows. |
| `source` | string | Where the game named the structure: `locate` for the answer to `/locate`, `map` for a map. |
| `start_chunk` | object | `x` and `z` of the chunk the structure starts in. Times 16, they are the block position the game's `/locate` command shows for it; for buried treasure `/locate` adds 9 to both. |
| `box` | object | `min_x`, `min_y`, `min_z`, `max_x`, `max_y`, `max_z`: the block box around all its pieces, both corners included. |
| `has_ship` | boolean | On `minecraft:end_city` only: whether one of its pieces is the ship. Missing on an End City recorded before version 4, and on every other structure. |
| `place`, `from`, `to` | place | A block position: `dimension`, and `x`, `y`, `z` block coordinates. |
| `places` | list of place | The container's block, or both halves of a double chest. Never empty. |
| `block` | string | Block id, such as `minecraft:chest`. |
| `place` on a `container_placed` line | place | Where the placed block stands. |
| `other_half` | place | The chest the placed one joined into a double chest. |
| `items` | list of item | What the container held when the player closed it. |
| `sent_items` | list of sent item | On an `ender_chest_seen` line this computer recorded, its `items` in the form mcbi.ai is sent. Missing on a line from version 0.2.0 of the mod. |
| `complete` | boolean | Always `false`, on an `ender_chest_seen` line another computer recorded: its `items` are sent items, not items in the game's format. |
| `paused_seconds` | integer | How long the game was paused in the session, in whole seconds. Always 0 on a server, and in a world while it is open to LAN. |
| `villager_id` | string | The villager's UUID. |
| `profession` | string | The villager's profession id, such as `minecraft:librarian`. |
| `level` on a `villager_trades` line | integer | The villager's level, 1 for a novice to 5 for a master. |
| `place` on a `villager_trades` line | place | Where the villager stood. |
| `place` on a `villager_seen` line | place | Where the villager was last seen. |
| `offers` | list of offer | Every trade the villager showed, in the screen's order. |
| offer | object | `costs`, a list of one or two trade items, at the price the player was asked; `gives`, a trade item; `enchantments`, a list of `id` and `level` for each enchantment on the given item, a book's included; `uses` and `max_uses`, integers of at least 0; and `sold_out`, a boolean. |
| trade item | object | `id`, an item id, and `count`. |
| `chunk_seconds` | list of chunk time | In a `chunk_time` line, the chunks the player spent time in since the last such line. In the state, the totals. |
| `world_id` | string | Which world this is. See [World identity](#world-identity). |
| `name` on a `world` line | string | The world's name in the world list, or the server's or Realm's in the server list, with the number of its [history](#new-histories) from the second on. |
| `kind` on a `world` line | string | `single_player`, `server` or `realm`. |
| `game_version` | string | The game's version, such as `26.4.1`. |
| `seed` | string | The world's seed, a whole number written as text, since a JSON number cannot hold every seed exactly. |
| `device_id` | string | On a `world` line, the computer that recorded the lines after it. See [World identity](#world-identity). |
| `name`, `kind` on a `favorite_place` line | string | See [Place names](#place-names). |
| chunk time | object | `dimension`, chunk `x` and `z`, and `seconds`, a whole number above 0. In a line, the part of a second left in a chunk carries to the next line, and is dropped when the player leaves the world. |

A seen structure is identified by its id, dimension and start chunk. `structure_seen` is written
only in single-player.

The client looks up the structures reaching each chunk the first time it loads in a session. An
End City recorded without `has_ship` is recorded again, with it, by the next such lookup that finds
it. World history keeps the time the city was first seen.

A `structure_located` line has one of two sources:

- `locate`: the game's answer to `/locate structure`. For a tag, the tag is recorded, not the
  structure found. The dimension is the one the player is in when the answer arrives. An answer is
  recorded only when it names what the player's own `/locate structure` asked for, in the dimension
  they asked in, and they typed no command but `/locate structure` since: `/execute in` can run
  `/locate` in another dimension, and the answer does not say which.
- `map`: an explorer map in the player's inventory, in single-player only, since a server does not
  send a map's dimension. The dimension is the map's own. The map's item and marker must be a pair
  the game makes, such as a Desert Village Map with the desert village marker, and the structure
  must start at that position in the world. An Abandoned Camp Map must also have a name the game
  gives it, such as Swamp Camp Map.

A death's place is the one the game reports for the recovery compass. `cause` is the damage type id,
such as `minecraft:fall`, and `killer` the entity type id of what dealt it, such as
`minecraft:zombie`, missing when nothing did. On a server they are those of the last damage the
server sent before the death, which can be an earlier hit, since a stronger hit within half a second
of another is not sent. Both are missing on a server that did not send the damage, and on every
death on a server before version 6.

A portal trip's `from` and `to` are the places of the portals the player left and arrived in. A
portal's place is its middle: the lowest block in the middle of its connected portal blocks. When
those blocks cannot be read, it is the player's block position in the portal instead, as in every trip
that version 0.2.0 of the mod recorded. A trip is recorded when the player, standing in a nether
portal, moves into or out of the Nether alive.

A `portal_star` line's `place` is the starred portal's place, and `starred` is `true` or `false`. The
place can differ by a block or two from one trip to another when the player's position stands in for
the middle, so a star belongs to the nearest portal in its dimension that is within 3 blocks. With none, the line stays and no star shows. The
newest line of a portal says whether it is starred, and of two with the same `time`, the later one in
the log.

## Sessions

A session runs from a `session_start` line to the next `session_end` line of the same computer. A
session that ended in a crash has no `session_end`. Read as its end the time of the last line that
computer recorded before its next `session_start`, other than a `world` or `ender_chest_seen` line,
which can be written just before the `session_start` of the next session, or a `portal_star` line.

Time counts as paused while the game itself stops: in single-player, not open to LAN, with a screen
that pauses it, such as the pause menu.

## Villager trades

The trades are what the game sends when the screen opens, in single-player, on servers and on Realms.
The screen does not say whose it is, so it is matched to the villager the player clicked in the 2
seconds before. When they clicked several, the screen's title and level must fit exactly one of
them. A click on something else or a command in between leaves it unrecorded. A wandering
trader is not recorded. Read the newest line of each `villager_id`.

Where a villager is comes from its newest line of any of the three types. When a `villager_seen` or
`villager_gone` line has the same time as the newest `villager_trades`, it counts as newer. A
villager turned into a zombie villager is gone, and the one it is cured into has another
`villager_id`.

## World identity

| World | `world_id` |
| --- | --- |
| Single-player | A random id in `mcbi/world.json` inside the save folder, so it moves with the save |
| Server | The server's address as it is saved in the server list, lowercased, and `#` and a number from its second [history](#new-histories) on |
| Realm | The Realm's id, and `#` and a number from its second [history](#new-histories) on |

`mcbi/world.json` holds `schema_version`, `1`, and `world_id`. `mcbi/computer.json` in the game
folder holds:

| Field | Type | Meaning |
| --- | --- | --- |
| `schema_version` | integer | `1`. |
| `device_id` | string | This computer's random id. Each game folder has its own. |
| `game_folder` | string | The game folder the file belongs to. Missing in a file from version 0.2.0 of the mod. |
| `worlds` | list | One object per single-player world opened here: its `world_id` and the save `folder` it was last opened in. |

The mod checks `game_folder` when it first reads the file, as the game starts. When it names another
folder, and that folder's `mcbi/computer.json` still holds the same `device_id`, the game folder is a
copy and gets a new `device_id`, so it is signed out. The `worlds` stay. When the named folder no
longer holds it, the game folder was moved or renamed and keeps its `device_id`. A file without
`game_folder` keeps its `device_id` too. In both cases the current folder is then stored. The lines
already in a copied world history name the original's `device_id`, so the copy does not send them.

When a save is opened whose `world_id` is listed with another folder, and that folder still holds the
same `world_id`, the save is a copy and gets a new `world_id`. When the listed folder no longer holds
it, the save was moved and keeps it. The same `world_id` on another computer is the same world.

The lines after a `world` line were recorded by the computer it names, up to the next `world` line.
The lines before the first one were recorded by the computer the first one names.

## Containers

In single-player the place and block come from the world on the player's computer. On a server they
come from the block the player clicked just before the container opened, and only when that block
opens that kind of screen. Otherwise nothing is recorded. The clicked block is forgotten when the
player clicks an entity or sends a command, since either can open another screen.

A world is shared when it is a server, a Realm, or a single-player world open to LAN. On a shared
world a container is the player's once they placed it or put an item into it, and only then is it
recorded. On any other world every container the player opens is recorded. The two signs are written
on every world, so a container placed before a world is opened to LAN is still the player's there.

- `container_placed`: the player clicked with a container's block in hand, and 2 seconds later, or
  when a container's screen opens or the player leaves before that, such a block stands where it
  would have been placed.
- `container_filled`: while the screen was open the container gained an item on the same tick the
  player lost it, and the player had not taken it back 2 seconds later or when the screen closed.
  Items the player took from it in the 2 seconds before and put back do not count, unless they had
  put them in, since a server that refuses a take gives them back the same way.

A placed container is the player's before they open it. When none of its places is in a
`container_seen` record that counts as the player's, a reader counts it as a container of its
`block`, with contents not known. The two halves of a double chest are one container.

In the world history of a server or Realm, a `container_seen` record with no sign at any of its places is from
before version 6 and is not the player's. A reader must treat it so. A `container_gone` line with two
places ends the record of a double chest, and one with a single place also ends the signs there, and
that place is no longer the `other_half` of a chest beside it. A `container_placed` line does the
same for its `place` and ends every `container_seen` record that holds it, since a container is
placed only where none stood.

A double chest lists both halves, in the same order whichever one was opened.

A new record replaces every record that shares one of its places, so a chest that was joined or
split replaces its old record. Contents equal to the current record are not logged again.

Once a second, each recorded container in a loaded chunk is checked. Its record is removed, and a
`container_gone` line written, when no container is at its place, or at either half of a double
chest, and both of these hold:

- the place is within 8 blocks of the player, since some anti-xray plugins hide containers from
  players farther away
- the block now at the place is not a full opaque block, or at least one of its six neighbors is
  not, since anti-xray plugins swap a hidden block for stone or ore only while it is covered on
  every side

The ender chest is one record per world, apart from the containers, and is the player's own on every
world.

## Items

Each item is one stack in the game's own item format, as the game's item codec writes it, for
example:

```json
{ "id": "minecraft:diamond_sword", "count": 1, "components": { "minecraft:enchantments": { "minecraft:sharpness": 5 } } }
```

What a shulker box or bundle holds is inside its item, under `components`, `minecraft:container` or
`minecraft:bundle_contents`, to any depth. A count of 1 can be left out of an item inside another.

The format changes between game versions, and `data_version` says which one wrote it. The mod
upgrades items from an older data version through the game's data fixer, and keeps items from a
newer one as they are.

A sent item is everything mcbi.ai is sent about an item in the ender chest, in the sync and with a
question:

| Field | Type | Meaning |
| --- | --- | --- |
| `id` | string | The item id. An item whose id is not in the game's `namespace:path` form is left out. |
| `count` | integer | How many. |
| `enchantments` | list | The `id` and `level` of each enchantment on the item or stored in an enchanted book, in id order. Missing when there are none. |
| `potion` | string | The potion's id. Missing on an item without one. |
| `contents` | list of sent item | What a shulker box or bundle holds, added up by kind, with what the boxes and bundles inside it hold in the same list. Its items have no `contents`. Missing when it holds nothing. |

```json
{ "id": "minecraft:shulker_box", "count": 1, "contents": [{ "id": "minecraft:gold_ingot", "count": 640 }] }
```

Sent items are never upgraded or read as items in the game's format.

## Place names

A `favorite_place` line holds a name BlockGPT suggested. `place_names.json` holds `schema_version`,
`1`, and `last_request`, the time the mod last asked mcbi.ai to name places in this world, whether
or not an answer came. The mod asks when a favorite place has no name: it looks once the world is
synced after it opens, every 10 minutes while it is played, and when the player lists their places.
It asks at most once a day. A missing or broken file means it never asked.

A `name` is 1 to 24 letters, digits, spaces, hyphens and apostrophes, and not only spaces. A `kind` is one of `base`,
`mine`, `farm`, `storage`, `village`, `portal`, `outpost` and `other`.

The game tells the client the type of only the dimension the player is in. The Overworld, the Nether
and the End have types with their own ids. mcbi.ai is sent a place's dimension type and never its
id, so a place in any other dimension is sent only while the player is in that dimension. Once it has a name, the name shows from anywhere.

## Sync

`sync.json` in a world history folder holds how far the world is synced with mcbi.ai. It is not part of the
world history. The mod writes it only while "Sync history with mcbi.ai" is on, or when the player
deletes the world's history from mcbi.ai.

| Field | Type | Meaning |
| --- | --- | --- |
| `schema_version` | integer | `1`. |
| `link_id` | string | Which link the progress belongs to, made from the account token by a one-way hash. |
| `world_id`, `device_id` | string | The world and the computer the progress belongs to. |
| `confirmed_event` | integer | How many of this computer's events mcbi.ai holds. |
| `sent_event` | integer | How many it may hold, counting a send that was never answered. |
| `confirmed_bytes` | integer | Where in `events.jsonl` the first line mcbi.ai does not hold starts, in bytes. |
| `cursor` | string | Where the next download starts. Missing before the first. |
| `deleted` | boolean | Whether the world was deleted from mcbi.ai, after which nothing about it is sent. |

When the file is missing or broken, belongs to another link, world or computer, or does not fit the
log beside it, the sync starts over: the mod downloads everything mcbi.ai holds for the world, this
computer's own events included, and adds what the log lacks. The log's first lines that came back are
the ones already sent. A world marked deleted stays so until the player lets it sync again.

The mod sends lines of the types `chunk_loaded`, `structure_seen`, `structure_located`, `death`,
`portal_trip`, `portal_star`, `chunk_time`, `trail`, `favorite_place`, `session_start`, `session_end`,
`villager_trades`, `villager_seen` and `villager_gone`, as they are in the log, and only those this
computer recorded. It also sends its
`ender_chest_seen` lines that have `sent_items`, which go as the line's `items`, and in a copied
world those with `complete` from before the copy, which go without it. It never sends
`container_seen`, `container_placed`, `container_filled` or `container_gone`.
Lines from other computers are added to the log with the `device_id` of the computer that recorded
them. A line the log already holds from that computer is not added again, nor is an
`ender_chest_seen` line older than the record.

A line sent is numbered by how many this computer sent before it. An `ender_chest_seen` line without
`sent_items` or `complete` was never sent, so it has no number. mcbi.ai answers with the number it
holds, and the mod goes on from there. A 0 where there were some means the world was deleted. Any
other number the mod's own sends do not explain starts the sync over.

## Dropped items

`dropped_items.json` holds the items the player's deaths left on the ground in a single-player
world, for the timer that counts down the time they have left. It is never sent. The mod writes it
each time the game saves the world, also when the world closes, and there is no file while no items
are left. It is one JSON object:

| Field | Type | Meaning |
| --- | --- | --- |
| `schema_version` | integer | `1`. |
| `deaths` | list | One object for each death that still has items, the newest first. |

| Field of a death | Type | Meaning |
| --- | --- | --- |
| `place` | place | Where the player died. |
| `items` | list | One object for each stack on the ground. |

| Field of an item | Type | Meaning |
| --- | --- | --- |
| `uuid` | string | The id of the stack's entity, by which the mod finds it in the world. |
| `id` | string | Item id, such as `minecraft:diamond`. |
| `place` | place | Where it was last seen. |
| `age` | integer | How many ticks the game has counted for it. It disappears at 6000. |

A file that is broken, or has another `schema_version`, counts as no items.

## Portal pictures

`portal-pictures/` holds at most one picture for each nether portal, as a PNG of 288 by 162 pixels.
It stays until the player removes it, and is never sent. A file is named
`<dimension>.<x>.<y>.<z>.png`, such as `the_nether.13.70.-27.png`. The dimension is `overworld` or
`the_nether`, and the position is the portal's place, its middle. The file's last change is
when the picture was taken. A file that cannot be read, or has another size, counts as no picture.

## Settings

`config/mcbi.json` in the game's config folder holds the mod's settings. The mod reads it when the
game starts and when the settings screen opens. Done on that screen writes it and applies the
settings. The structure stack's toggle key, "Turn on world history", signing in and signing out also
write it, replacing edits made by hand while the game runs.

| Setting | Type | Default | Meaning |
| --- | --- | --- | --- |
| `journal_enabled` | boolean | `true` | Whether the mod adds to world history. "World history" on the settings screen, where `false` is "Paused". |
| `structure_stack_corner` | string | `lower_left` | The screen corner the structure stack is drawn in: `lower_left`, `lower_right`, `upper_left` or `upper_right`. "Corner" on the settings screen. |
| `structure_stack_shown` | boolean | `true` | Whether the structure stack is shown. "Show the stack" on the settings screen. The toggle key also changes it. |
| `structure_stack_shown_on_servers` | boolean | `false` | Whether the structure stack also shows on servers, where its lines are estimates. "Show on servers" on the settings screen. A server can turn the stack off whatever this says. |
| `world_history` | boolean | `false` | Whether the mod syncs world history with mcbi.ai and asks it to name favorite places. "Sync history with mcbi.ai" on the settings screen, shown only while signed in. Signing in sets it to what the player chose when approving the code. Signing out sets it to `false`, and so does starting the game signed out. |
| `death_line_shown` | boolean | `true` | Whether a line in chat says where the player died after they respawn, and in single-player a timer counts down the time their items have left, while the mod keeps world history. "Show where you died" on the settings screen. |

The mod writes the file with the defaults when it is missing. A missing setting takes its default.
When the file is not a JSON object, or a setting has the wrong type or an unknown value, every
setting takes its default when the game starts. The settings screen then opens with the settings in
use, and Done replaces the broken file.

## Account

`.mcbi/accounts/<device_id>.json` in the player's home folder holds the MCBI account. `<device_id>`
is the one in the game folder's [`mcbi/computer.json`](#world-identity), so each game folder has its
own sign-in, and a game folder copied to another computer is signed out there. The mod writes the
file; it is not meant to be edited by hand.

On Mac and Linux, `.mcbi` and `.mcbi/accounts` are open only to their owner (`700`), and so are the
file and the temporary file it is written through (`600`). On Windows they keep the access rules of
the home folder.

| Field | Type | Meaning |
| --- | --- | --- |
| `mod_features_need_link` | boolean | mcbi.ai's last answer to whether the world features need a linked account. When it is missing, they do not. |
| `token` | string | The secret that signs the mod in. Present only while signed in. |
| `handle` | string | The account's handle on mcbi.ai. Present exactly when `token` is. |

A missing file means signed out. When the file is not a JSON object, a field has the wrong type, or
only one of `token` and `handle` is present, the mod treats the player as signed out with no saved
answer, and logs a warning.

Version 0.2.0 kept the same fields in `config/mcbi-account.json` in the game folder. At startup the
mod moves that file to the new place, or deletes it when the new file is already there or the old one
is broken. When the new file cannot be saved, the old one stays and is used until the game closes.

## Example

Two lines of `events.jsonl`:

```json
{"schema_version":6,"data_version":5136,"type":"chunk_loaded","time":"2026-12-13T10:15:30Z","dimension":"minecraft:overworld","x":-3,"z":7,"biomes":["minecraft:plains","minecraft:river"]}
{"schema_version":6,"data_version":5136,"type":"container_seen","time":"2026-12-13T10:16:02Z","places":[{"dimension":"minecraft:overworld","x":1,"y":64,"z":2},{"dimension":"minecraft:overworld","x":2,"y":64,"z":2}],"block":"minecraft:chest","items":[{"id":"minecraft:cobblestone","count":64}]}
```
