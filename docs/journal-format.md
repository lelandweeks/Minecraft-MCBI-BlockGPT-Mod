# World memory format

World memory is called the journal in the mod's code, folders and files. The mod keeps one folder per
world. This page describes schema version 5.

## Folders

| World | World memory folder |
| --- | --- |
| Single-player | `mcbi/journal/` inside the world's save folder, so it moves with the world |
| Server | `mcbi/journal/server_<address>/` in the game folder, the address as it is saved in the server list, lowercased |
| Realm | `mcbi/journal/realm_<name>/` in the game folder. Renaming a Realm starts a new world memory. |

In folder names, letters, digits, `.`, `_` and `-` are kept as they are. Every other character is
written as `%` and two hex digits for each of its UTF-8 bytes, so `play.example.com:25566`
becomes `server_play.example.com%3A25566`.

Each folder holds two files, and [`place_names.json`](#place-names) once names were asked for:

| File | Holds |
| --- | --- |
| `events.jsonl` | Every change to the world memory, one JSON object per line, oldest first. Lines are only ever added. |
| `state.json` | The world memory as it stands after the first `event_count` lines of `events.jsonl`. |

Applying every line of `events.jsonl` in order gives the same world memory as `state.json`. When
`state.json` is missing, cannot be read, or reflects fewer lines than the log holds, the mod applies
the lines it does not reflect and writes it again. A last line without a line break was cut off
mid-write and is removed.

## Versions

Every line and state names its `schema_version`. A reader must refuse a line or a state whose
version is higher than the one it knows. The mod does so and leaves both files untouched.

The mod reads versions 2 to 5, and writes version 5. One `events.jsonl` can hold lines of several
versions.

| Version | Adds | In a lower version |
| --- | --- | --- |
| 3 | `chunk_time` lines and the state's `chunk_seconds` | No time is recorded. |
| 4 | `has_ship` on End Cities | Whether an End City has a ship is not known. A `has_ship` makes the world memory invalid. |
| 5 | `structure_located` lines and the state's `located_structures` | No structure is located. A `structure_located` line makes the world memory invalid. |

## Event lines

Every line has these fields, followed by the fields of its type:

| Field | Type | Meaning |
| --- | --- | --- |
| `schema_version` | integer | The format version, `5` for this page. |
| `data_version` | integer | The game's data version when the line was written, which says which item format its items use. |
| `type` | string | One of the types below. |
| `time` | time | When it happened. |

| Type | Fields | Written when |
| --- | --- | --- |
| `chunk_loaded` | `dimension`, `x`, `z`, `biomes` | The client loads a chunk for the first time: every chunk within render distance, not only those the player enters. When world memory is turned on in a world, every chunk the client already holds counts as loaded then. |
| `structure_seen` | `id`, `dimension`, `start_chunk`, `box`, and `has_ship` on an End City | A structure's piece first reaches a chunk the client loaded, or an End City recorded without `has_ship` has a piece in a chunk the client loads. Single-player only. |
| `structure_located` | `id`, `dimension`, `x`, `z`, `source` | The game names a structure and gives its position. No line is written when one with the same `id`, `dimension`, `x` and `z` is recorded. |
| `death` | `place`, and `cause` and `killer` in single-player | The player dies. |
| `portal_trip` | `from`, `to` | The player travels through a nether portal. |
| `container_seen` | `places`, `block`, `items` | The player closes a container whose contents differ from its record. |
| `container_gone` | `places` | A recorded container's block is seen to be gone. `places` are its record's places. |
| `ender_chest_seen` | `items` | The player closes their ender chest and its contents differ from its record. |
| `chunk_time` | `chunk_seconds` | At most once a minute while the player is in the world, and when they leave it, for the time counted since the last such line. Paused single-player time, loading screens, and gaps of more than 5 seconds between game ticks, as when the game freezes or the computer sleeps, do not count. No line is written when no whole second was counted. |

## State

`state.json` is one JSON object:

| Field | Type | Meaning |
| --- | --- | --- |
| `schema_version` | integer | `5`. |
| `data_version` | integer | The game's data version when it was written. |
| `event_count` | integer | How many lines of `events.jsonl` it reflects. |
| `chunks` | list | One `chunk_loaded` object per chunk, from when it first loaded. |
| `structures` | list | One `structure_seen` object per structure, with the time it was first seen. |
| `located_structures` | list | One `structure_located` object per `id`, `dimension`, `x` and `z`, with the time and source it was first recorded from. |
| `deaths` | list | Every `death`. |
| `portal_trips` | list | Every `portal_trip`. |
| `containers` | list | The current `container_seen` record of each container. |
| `ender_chest` | object | The latest `ender_chest_seen` record. Missing until the player opens one. |
| `chunk_seconds` | list | The total `seconds` spent in each chunk, one chunk time object per chunk. |

Each object in these lists has the same fields as its event line, without `schema_version`,
`data_version` and `type`, except `chunk_seconds`, whose chunk time objects are described under
Fields.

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
| `items` | list of item | What the container held when the player closed it. |
| `chunk_seconds` | list of chunk time | In a `chunk_time` line, the chunks the player spent time in since the last such line. In the state, the totals. |
| chunk time | object | `dimension`, chunk `x` and `z`, and `seconds`, a whole number above 0. In a line, the part of a second left in a chunk carries to the next line, and is dropped when the player leaves the world. |

A seen structure is identified by its id, dimension and start chunk. `structure_seen` is written
only in single-player.

The client looks up the structures reaching each chunk the first time it loads in a session. An
End City recorded without `has_ship` is recorded again, with it, by the next such lookup that finds
it. World memory keeps the time the city was first seen.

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

A death's place is the one the game reports for the recovery compass. In single-player the line also
holds `cause`, the damage type id such as `minecraft:fall`, and `killer`, the entity type id of what
dealt it such as `minecraft:zombie`, missing when nothing did.

A portal trip's `from` is the player's block position just before the trip, and `to` their block
position once the new dimension has loaded. A trip is recorded when the player, standing in a
nether portal, moves into or out of the Nether alive.

## Containers

In single-player the place and block come from the world on the player's computer. On a server they
come from the block the player clicked just before the container opened, and only when that block
opens that kind of screen. Otherwise nothing is recorded. The clicked block is forgotten when the
player clicks an entity or sends a command, since either can open another screen.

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

The ender chest is one record per world, apart from the containers.

## Items

Each item is one stack in the game's own item format, as the game's item codec writes it, for
example:

```json
{ "id": "minecraft:diamond_sword", "count": 1, "components": { "minecraft:enchantments": { "minecraft:sharpness": 5 } } }
```

The format changes between game versions, and `data_version` says which one wrote it. The mod
upgrades items from an older data version through the game's data fixer, and keeps items from a
newer one as they are.

## Place names

`place_names.json` holds the names BlockGPT suggested for the world's favorite places. It is not
part of the world memory, which is read and rebuilt without it. The mod writes it when it asks for
names, which it does only while the player shares world details, and when the answer comes. A
missing file, or one that does not match this table, holds no names, and the next write replaces it.

| Field | Type | Meaning |
| --- | --- | --- |
| `schema_version` | integer | `1`. |
| `last_request` | time | When the mod last asked mcbi.ai to name places in this world, whether or not an answer came. Missing when it never did. |
| `names` | list | One object per named place: `dimension` and chunk `x` and `z` of the chunk the place had the most time in, `name`, and `kind`. |

A `name` is 1 to 24 letters, digits, spaces, hyphens and apostrophes, and not only spaces. A `kind` is one of `base`,
`mine`, `farm`, `storage`, `village`, `portal`, `outpost` and `other`.

The game tells the client the type of only the dimension the player is in. The Overworld, the Nether
and the End have types with their own ids. mcbi.ai is sent a place's dimension type and never its
id, so a place in any other dimension is sent only when the player lists their places from inside
that dimension. Once it has a name, the name shows from anywhere.

## Settings

`config/mcbi.json` in the game's config folder holds the mod's settings. The mod reads it when the
game starts and when the settings screen opens. Done on that screen writes it and applies the
settings. The structure stack's toggle key, and signing out with sharing on, also write it, replacing edits
made by hand while the game runs.

| Setting | Type | Default | Meaning |
| --- | --- | --- | --- |
| `journal_enabled` | boolean | `true` | Whether the mod keeps world memory. "Remember your worlds" on the settings screen. |
| `structure_stack_corner` | string | `lower_left` | The screen corner the structure stack is drawn in: `lower_left`, `lower_right`, `upper_left` or `upper_right`. "Corner" on the settings screen. |
| `structure_stack_shown` | boolean | `true` | Whether the structure stack is shown. "Show the stack" on the settings screen. The toggle key also changes it. |
| `share_world_details` | boolean | `false` | Whether the mod may send world details to mcbi.ai while the player is signed in. "Share with BlockGPT" on the settings screen, shown only while signed in. Signing out sets it to `false`, and so does starting the game signed out. |

The mod writes the file with the defaults when it is missing. A missing setting takes its default.
When the file is not a JSON object, or a setting has the wrong type or an unknown value, every
setting takes its default when the game starts. The settings screen then opens with the settings in
use, and Done replaces the broken file.

## Account

`config/mcbi-account.json` in the game's config folder holds the MCBI account. The mod writes it;
it is not meant to be edited by hand.

| Field | Type | Meaning |
| --- | --- | --- |
| `mod_features_need_link` | boolean | mcbi.ai's last answer to whether the world features need a linked account. When it is missing, they do not. |
| `token` | string | The secret that signs the mod in. Present only while signed in. |
| `handle` | string | The account's handle on mcbi.ai. Present exactly when `token` is. |

A missing file means signed out. When the file is not a JSON object, a field has the wrong type, or
only one of `token` and `handle` is present, the mod treats the player as signed out with no saved
answer, and logs a warning.

## Example

Two lines of `events.jsonl`:

```json
{"schema_version":5,"data_version":5136,"type":"chunk_loaded","time":"2026-12-13T10:15:30Z","dimension":"minecraft:overworld","x":-3,"z":7,"biomes":["minecraft:plains","minecraft:river"]}
{"schema_version":5,"data_version":5136,"type":"container_seen","time":"2026-12-13T10:16:02Z","places":[{"dimension":"minecraft:overworld","x":1,"y":64,"z":2},{"dimension":"minecraft:overworld","x":2,"y":64,"z":2}],"block":"minecraft:chest","items":[{"id":"minecraft:cobblestone","count":64}]}
```
