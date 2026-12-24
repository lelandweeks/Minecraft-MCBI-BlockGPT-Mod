# Structure guesses

A server does not tell the game which structures it has. The mod has two ways to guess them from the
blocks it was sent. Nothing in the mod uses either yet.

- **Counting blocks.** `ai.mcbi.guesses` counts the blocks in the player's chunk and applies rules.
- **Whole pieces.** `ai.mcbi.pieces` looks for the fixed shapes structures are built from, in the
  chunk and the 8 around it.

## The rules for counting blocks

They are in `src/main/resources/assets/mcbi/structure-guesses.json`. Each entry is for one group in
`structures.json`:

- `key`: the group's key.
- `dimensions`: the chunk must be in one of them.
- `strict`, `wide` and `chosen`: three sets of rules. `strict` makes the fewest wrong guesses,
  `wide` finds more, and `chosen` is as wide as it can be without guessing what players build.

Each set has:

- `biomes`: the chunk must have at least one of them. An empty list is any biome.
- `anyOf`: a list of rules, and one that holds is enough. A rule is a list of signs that must all be
  in the chunk. A sign is a list of blocks, counted together, and the number needed. With `minY` or
  `maxY` it counts only blocks from `minY` up to and not including `maxY`. Both are multiples of 16,
  since the game stores a chunk in layers of 16 blocks.

Two limits, which `GuessRulesTest` checks:

- A rule needs two different kinds of block, unless a survival player can neither get nor place the
  one it uses.
- No rule counts a block in the `hidden-blocks` lists of Paper's anti-xray documentation, since a
  server can send false ones.

A block that a Minecraft version does not have is left out when the game starts, so a sign that
lists only such blocks never shows there.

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
  makes the file again, in `versions/26.4/build/structure-guesses/`:

  ```sh
  ./gradlew -Pline=26.4 :26.4:runStructureMeasurement -Precord=101,102,103,104
  ```

  It keeps the blocks that at least half of a piece's copies share. Use seeds the measurement does
  not.

`piece-needs.json` says what makes a match, for each structure: `share`, how much of the compared
blocks must be right, and `kinds`, how many different blocks must be among them. A structure without
an entry has no pieces.

`piece-blocks.json` sorts the blocks:

- `hidden`: Paper's lists, as above. One in the world counts neither for nor against a match. Air is
  on those lists too but counts against one.
- `ground`: blocks of the land. They are not compared, since a hill would match them.
- `swapped`: blocks the game swaps at random, which count as the first of their list.
- `common`: blocks with more than one in every four chunks players built in, where starting from
  each one takes too long. They are never an anchor, so a piece of nothing else is not found.

## Measuring them

```sh
./gradlew -Pline=26.4 :26.4:runStructureMeasurement
./gradlew -Pline=26.4 :26.4:runStructureMeasurement -Pseeds=1,2
```

This opens the game, which looks frozen while it works. For each seed it starts a server with a new
world and generates chunks: every chunk that at least three structures of each kind touch, and 44
squares of 17 by 17 chunks at random places. It then compares the guesses with the structures whose
pieces touch each chunk.

`versions/<line>/build/structure-guesses/` holds the results:

- `report.md`: the wrong guesses, what was found and how long a chunk takes.
- `seed-<seed>.tsv.gz`: each chunk's structures, block counts and matched pieces. A seed with a file
  is not generated again, so after a change to the counting rules the same command takes under a
  minute. After a change to the pieces, delete the files first.

The report compares the `chosen` rules with whole pieces, at three shares and as `piece-needs.json`
has them, with either of the two, and with Nether Fortresses also guessed from nether brick fences
alone. Its last way is the one recommended for each structure, listed in `RecommendedGuesser`.

### A world players built in

```sh
./gradlew -Pline=26.4 :26.4:runStructureMeasurement -Pworld=<path to a copy of the world>
```

This samples every finished chunk of a saved world and writes `report-saved-world.md` and
`saved-world.tsv.gz`. Give it a copy: opening a world saves it in the newer version's form. The
game's record of each chunk's structures is in the save, so the true answer is known.

The report counts the chunks where players spent at least 10 minutes apart from the rest. It also
counts the odd regions alone, those whose x and z add up to an odd number, since `chosen` was
written from the even ones.

CI compiles the measurement and does not run it.
