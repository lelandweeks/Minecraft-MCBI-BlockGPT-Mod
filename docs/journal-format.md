# Journal file format

The mod keeps one journal file per world in the game folder, under `mcbi/journal/`. This page
describes schema version 1.

## File name

| World | File name |
| --- | --- |
| Single-player | `world_<save folder name>.json` |
| Server | `server_<address>.json`, the address as it is saved in the server list, lowercased |

Letters, digits, `.`, `_` and `-` are kept as they are. Every other character is written as `%`
and two hex digits for each of its UTF-8 bytes, so `New World` becomes `world_New%20World.json`
and `play.example.com:25566` becomes `server_play.example.com%3A25566.json`.

## Top level

The file is one JSON object.

| Field | Type | Meaning |
| --- | --- | --- |
| `schema_version` | integer | The format version, `1` for this page. |
| `chunks` | list of chunk | Every chunk the player has entered. |
| `structures` | list of structure | Structures whose pieces reach a chunk the player entered. Single-player only. |
| `deaths` | list of death | The player's deaths. |
| `portal_trips` | list of portal trip | Trips through a nether portal. |
| `containers` | list of container | The last recorded contents of each container the player opened. |
| `ender_chest` | ender chest | The player's ender chest. Missing until the player opens one. |

A reader must refuse a file whose `schema_version` is higher than the one it knows. The mod does
so and leaves such a file untouched.

## Shared objects

A place is a block position in a dimension:

| Field | Type | Meaning |
| --- | --- | --- |
| `dimension` | string | Dimension id, such as `minecraft:overworld`. |
| `x`, `y`, `z` | integer | Block coordinates. |

Times are ISO 8601 instants in UTC, such as `2026-12-13T10:15:30Z`, taken from the player's clock.

## Chunk

| Field | Type | Meaning |
| --- | --- | --- |
| `dimension` | string | Dimension id. |
| `x`, `z` | integer | Chunk coordinates, the block coordinates divided by 16 and rounded down. |
| `biomes` | list of string | Every biome id the chunk holds, sorted. |

The game stores a biome for each 4×4×4 block cell, so one chunk often holds several biomes, cave
biomes included. The list is the chunk's data as the game sent it to the player on the first visit.

## Structure

| Field | Type | Meaning |
| --- | --- | --- |
| `id` | string | Structure id, such as `minecraft:village_plains`. |
| `dimension` | string | Dimension id. |
| `start_chunk` | object | `x` and `z` of the chunk the structure starts in. |
| `box` | object | `min_x`, `min_y`, `min_z`, `max_x`, `max_y`, `max_z`: the block box around all its pieces, both corners included. |
| `first_seen` | time | When a piece of it first reached a chunk the player entered. |

A structure is listed once, identified by its id, dimension and start chunk. Structures are read
from the single-player world on the player's computer and never recorded on a server.

## Death

| Field | Type | Meaning |
| --- | --- | --- |
| `place` | place | Where the player died, as the game reports it for the recovery compass. |
| `time` | time | When the player respawned after the death. |

## Portal trip

| Field | Type | Meaning |
| --- | --- | --- |
| `from` | place | The player's block position just before the trip. |
| `to` | place | The player's block position once the new dimension had loaded. |

A trip is recorded when the player, standing in a nether portal, moves into or out of the Nether
alive.

## Container

| Field | Type | Meaning |
| --- | --- | --- |
| `places` | list of place | The block the player opened, both halves of a double chest, or empty when the block is not known. |
| `block` | string | Block id, such as `minecraft:chest`. Missing when `places` is empty. |
| `items` | list of item | What the container held when the player closed it. |

In single-player the place and block come from the world on the player's computer, which knows
which block the open container belongs to. On a server, the game does not say, so they come from
the block the player clicked just before the container opened, and only when that container's
kind of screen is one the block opens: a chest screen for a chest, trapped chest, copper chest or
barrel, a shulker box screen for a shulker box, and so on. Otherwise the contents are recorded
with no place.

A double chest lists both halves, read from the chest's own state saying whether it is joined and
on which side. The halves are in the same order whichever one was opened.

Opening a container again replaces its entry: a new entry with places replaces every entry that
shares one of them, so a chest that was joined or split replaces its old entry. An entry with no
places is added unless an identical one is already there.

## Ender chest

| Field | Type | Meaning |
| --- | --- | --- |
| `items` | list of item | What the ender chest held when the player last closed it. |

## Item

| Field | Type | Meaning |
| --- | --- | --- |
| `id` | string | Item id. |
| `count` | integer | Stack size. |
| `enchantments` | list of enchantment | Enchantments on the item. Missing when there are none. |
| `stored_enchantments` | list of enchantment | Enchantments stored in an enchanted book. Missing when there are none. |
| `repair_cost` | integer | The anvil repair cost. Missing when 0. |
| `custom_name` | string | The name given in an anvil, as plain text. Missing when there is none. |
| `contents` | list of item | What a shulker box, or another item that holds items, carries. Missing when empty. |

An enchantment is an object with `id`, such as `minecraft:sharpness`, and `level`, an integer.
Enchantments are sorted by id.

## Example

```json
{
  "schema_version": 1,
  "chunks": [
    { "dimension": "minecraft:overworld", "x": -3, "z": 7, "biomes": ["minecraft:plains", "minecraft:river"] }
  ],
  "structures": [
    {
      "id": "minecraft:village_plains",
      "dimension": "minecraft:overworld",
      "start_chunk": { "x": -4, "z": 6 },
      "box": { "min_x": -80, "min_y": 60, "min_z": 90, "max_x": -20, "max_y": 80, "max_z": 150 },
      "first_seen": "2026-12-13T10:15:30Z"
    }
  ],
  "deaths": [
    { "place": { "dimension": "minecraft:the_nether", "x": 10, "y": 31, "z": -5 }, "time": "2026-12-13T10:20:02Z" }
  ],
  "portal_trips": [
    {
      "from": { "dimension": "minecraft:overworld", "x": 80, "y": 64, "z": 8 },
      "to": { "dimension": "minecraft:the_nether", "x": 10, "y": 64, "z": 1 }
    }
  ],
  "containers": [
    {
      "places": [
        { "dimension": "minecraft:overworld", "x": 1, "y": 64, "z": 2 },
        { "dimension": "minecraft:overworld", "x": 2, "y": 64, "z": 2 }
      ],
      "block": "minecraft:chest",
      "items": [
        {
          "id": "minecraft:diamond_sword",
          "count": 1,
          "enchantments": [{ "id": "minecraft:sharpness", "level": 5 }],
          "repair_cost": 3,
          "custom_name": "Old Faithful"
        },
        {
          "id": "minecraft:shulker_box",
          "count": 1,
          "contents": [
            { "id": "minecraft:enchanted_book", "count": 1, "stored_enchantments": [{ "id": "minecraft:mending", "level": 1 }] }
          ]
        }
      ]
    },
    { "places": [], "items": [{ "id": "minecraft:cobblestone", "count": 64 }] }
  ],
  "ender_chest": { "items": [{ "id": "minecraft:stone", "count": 64 }] }
}
```
