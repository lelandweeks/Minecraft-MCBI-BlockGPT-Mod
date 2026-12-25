# Structure estimates

A server does not tell the game which structures it has. With "Show on servers" on, the structure
stack shows estimates from the blocks the server sent. There are two ways to estimate:

- **Counting blocks.** `EstimateRules` counts the blocks in the player's chunk and applies rules.
- **Whole pieces.** `ai.mcbi.pieces` looks for the fixed shapes structures are built from, in the
  chunk and the 8 around it.

`StructureEstimator` estimates a structure when either way finds it. Ancient Cities, End Cities, Nether
Fortresses and Strongholds have both. Ocean Ruins and Witch Huts have only a rule, since their
pieces match what players build. Every other kind has only pieces. Nether Fossils and Buried
Treasure are not estimated: they are made of blocks that servers fake or that prove nothing.

`ServerEstimates` runs it: it copies the blocks on the client thread and compares them on a thread of
its own. It reads the pieces the first time it needs them. It also reads the message a server sends
to turn the stack off, `mcbi:no-structure-guesses`, which must be the whole message.

## The rules for counting blocks

They are in `src/main/resources/assets/mcbi/structure-estimates.json`. Each entry is for one group in
`structures.json`:

- `key`: the group's key.
- `dimensionTypes`: the chunk's dimension must be of one of these types. Its own id is not compared,
  since a server names its extra worlds as it likes.
- `biomes`: the chunk must have at least one of them. An empty list is any biome.
- `anyOf`: a list of rules, and one that holds is enough. A rule is a list of signs that must all be
  in the chunk. A sign is a list of blocks, counted together, and the number needed. With `minY` or
  `maxY` it counts only blocks from `minY` up to and not including `maxY`. Both are multiples of 16,
  since the game stores a chunk in layers of 16 blocks.

Two limits, which `EstimateRulesTest` checks:

- A rule needs two different kinds of block, unless a survival player can neither get nor place the
  one it uses. Nether brick fences are the one exception, for Nether Fortresses.
- No rule counts a block in the `hidden-blocks` lists of Paper's anti-xray documentation, since a
  server can send false ones.

A block that a Minecraft version does not have is left out, so a sign that lists only such blocks
never shows there.

## Whole pieces

`PieceFinder` starts from an anchor, a block that is rare in the piece, and compares the blocks
around it with the piece, in each of the 8 ways the game turns and mirrors one. It does not use
Minecraft's classes and runs on any thread. `NearbyChunks` copies the blocks for it on the game's
own thread.

The pieces come from two places:

- `TemplatePieces` reads those the game stores as templates from the player's own game, so each
  version has its own shapes. `template-pieces.json` says which folder belongs to which structure,
  and which hold no building: streets, animals and villagers.
- `recorded-pieces.json` holds those the game builds in code, recorded from new worlds. This command
  makes the file again, in `versions/26.4/build/structure-estimates/`:

  ```sh
  ./gradlew -Pline=26.4 :26.4:runStructureMeasurement -Precord=101,102,103,104
  ```

  It keeps the blocks that at least half of a piece's copies share. Use seeds the measurement does
  not.

`piece-needs.json` says what makes a match, for each structure: `share`, how much of the compared
blocks must be right, and `kinds`, how many different blocks must be among them. A structure without
an entry has no pieces. Its `dimensionTypes` are the types of dimension the game generates the
structure in, and its pieces are not looked for in any other.

`piece-blocks.json` sorts the blocks:

- `hidden`: Paper's lists, as above. One in the world counts neither for nor against a match. Air is
  on those lists too but counts against one.
- `ground`: blocks of the land. They are not compared, since a hill would match them.
- `swapped`: blocks the game swaps at random, which count as the first of their list.
- `common`: blocks with more than one in every four chunks players built in, where starting from
  each one takes too long. They are never an anchor, so a piece of nothing else is not found.

## What the measurement found

On Minecraft 26.4, on 2026-12-24, in two kinds of world:

- A copy of a world many players built in for a long time. The first columns count the 95,096
  chunks where players spent at least 10 minutes. 10 of them show a wrong estimate, which is 0.11 of
  every 1,000.
- New worlds from the seeds 1 to 8. 11 of 101,728 random chunks show a wrong estimate, and 6 of the
  13,275 chunks of structures that were searched for. The last two columns count both groups for
  the wrong estimates and the second for the chunks found.

| Structure | Found by | Wrong | Its chunks found | Structures found | Wrong, new worlds | Its chunks found, new worlds |
|---|---|---|---|---|---|---|
| Abandoned Camp | pieces | 0 | none there | none there | 0 | 83% of 504 |
| Ancient City | both | 2 | 94% of 892 | 100% of 8 | 6 | 97% of 3377 |
| Bastion Remnant | pieces | 2 | 85% of 252 | 100% of 18 | 6 | 72% of 386 |
| Desert Temple | pieces | 0 | 100% of 4 | 100% of 1 | 0 | 100% of 96 |
| End City | both | 0 | 93% of 74 | 100% of 4 | 0 | 100% of 300 |
| Igloo | pieces | 0 | 38% of 8 | 50% of 6 | 0 | 100% of 31 |
| Jungle Temple | pieces | 0 | none there | none there | 0 | 100% of 24 |
| Mineshaft | pieces | 0 | 76% of 12926 | 95% of 413 | 2 | 56% of 3251 |
| Nether Fortress | both | 0 | 88% of 783 | 100% of 22 | 0 | 84% of 1612 |
| Ocean Monument | pieces | 0 | 30% of 99 | 57% of 7 | 0 | 75% of 387 |
| Ocean Ruins | blocks | 1 | 69% of 156 | 92% of 40 | 3 | 78% of 152 |
| Pillager Outpost | pieces | 1 | 29% of 65 | 83% of 6 | 0 | 50% of 229 |
| Ruined Portal | pieces | 0 | 31% of 78 | 29% of 52 | 0 | 25% of 122 |
| Shipwreck | pieces | 0 | 87% of 95 | 89% of 28 | 0 | 100% of 117 |
| Stronghold | both | 0 | 66% of 38 | 100% of 1 | 0 | 87% of 1030 |
| Trail Ruins | pieces | 0 | 76% of 98 | 100% of 14 | 0 | 88% of 198 |
| Trial Chamber | pieces | 3 | 98% of 793 | 100% of 31 | 0 | 99% of 1138 |
| Village | pieces | 1 | 41% of 737 | 79% of 24 | 0 | 46% of 1603 |
| Witch Hut | blocks | 0 | 0% of 4 | 0% of 4 | 0 | 100% of 24 |
| Woodland Mansion | pieces | 0 | 100% of 28 | 100% of 1 | 0 | 100% of 699 |

"Found by" says whether a structure is estimated from counted blocks, whole pieces or both.

9 of the 10 wrong estimates are a real structure beside the chunk or reaching into it: 8 a piece whose
recorded edge is just outside the chunk, and 1 the suspicious gravel of Trail Ruins that counted for
Ocean Ruins. The last is a Trial Chamber hallway that matches block for block, where the world has
no record of one.

Only one such world was measured, and the shares in `piece-needs.json` were chosen after looking at
it. Another world can have more wrong estimates.

A Shipwreck on a beach is often missed where 1.21.11 made it, since that version mixes the woods of
one ship.

## How long an estimate takes

Timed in a game played at normal speed, on an Apple silicon Mac on 2026-12-24. The player went from
structure to structure in a new world, and around a copy of the world many players built in.
Copying runs on the client thread and comparing on the estimates' own. The 99th percentile is the
time that 99 of every 100 estimates stay within.

| Minecraft | World | Estimates | Copying, 99th percentile | Comparing, 99th percentile | Comparing, longest |
|---|---|---|---|---|---|
| 1.21.11 | new | 899 | 0.21 ms | 50.28 ms | 79.3 ms |
| 1.21.11 | played in | 1,167 | 0.16 ms | 23.49 ms | 44.8 ms |
| 26.4 | new | 1,375 | 0.61 ms | 38.23 ms | 77.5 ms |
| 26.4 | played in | 1,166 | 0.68 ms | 27.23 ms | 72.7 ms |

The chosen limits are 1 ms for copying and 50 ms for comparing, both at the 99th percentile. The
1.21.11 run in a new world was 0.28 ms over the limit for comparing, and was accepted: the limit was
a starting value, and comparing does not hold up the game.

## Measuring them

```sh
./gradlew -Pline=26.4 :26.4:runStructureMeasurement
./gradlew -Pline=26.4 :26.4:runStructureMeasurement -Pseeds=1,2
```

This opens the game, which looks frozen while it works. For each seed it starts a server with a new
world and generates chunks: every chunk that at least three structures of each kind touch, and 44
squares of 17 by 17 chunks at random places. It then compares the estimates with the structures whose
pieces touch each chunk.

`versions/<line>/build/structure-estimates/` holds the results:

- `report.md`: the wrong estimates, what was found and how long a chunk takes.
- `seed-<seed>.tsv.gz`: each chunk's structures, block counts and matched pieces. A seed with a file
  is not generated again, so after a change to the counting rules the same command takes under a
  minute. After a change to the pieces, delete the files first.

### A world players built in

```sh
./gradlew -Pline=26.4 :26.4:runStructureMeasurement -Pworld=<path to a copy of the world>
```

This samples every finished chunk of a saved world and writes `report-saved-world.md` and
`saved-world.tsv.gz`. Give it a copy: opening a world saves it in the newer version's form. The
game's record of each chunk's structures is in the save, so the true answer is known.

The report counts the chunks where players spent at least 10 minutes apart from the rest. It also
counts the odd regions alone, those whose x and z add up to an odd number, since the counting rules
were written from the even ones.

CI compiles the measurement and does not run it.
