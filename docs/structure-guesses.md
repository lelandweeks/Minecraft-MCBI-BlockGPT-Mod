# Structure guesses

A server does not tell the game which structures it has. The rules in
`src/main/resources/assets/mcbi/structure-guesses.json` name the structures that the blocks in a
chunk point to. `ai.mcbi.guesses` reads the chunk and applies the rules. Nothing in the mod uses
them yet.

## The rules

Each entry is for one group in `structures.json`:

- `key`: the group's key.
- `dimensions` and `biomes`: the chunk must be in one of the dimensions and have at least one of the
  biomes. An empty list of biomes is any biome.
- `strict` and `wide`: two sets of rules. `strict` makes the fewest wrong guesses, `wide` finds more.
  Each is a list of rules, and one that holds is enough. A rule is a list of signs that must all be
  in the chunk. A sign is a list of blocks, counted together, and the number needed.

Two limits, which `GuessRulesTest` checks:

- A rule needs two different kinds of block, unless a survival player can neither get nor place the
  one it uses.
- No rule counts a block in the `hidden-blocks` lists of Paper's anti-xray documentation, since a
  server can send false ones.

A block that a Minecraft version does not have is left out when the game starts, so a sign that lists
only such blocks never shows there.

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

- `report.md`: the wrong guesses, what was found and how long a chunk takes to read.
- `seed-<seed>.tsv.gz`: each chunk's structures and blocks. A seed with a file is not generated
  again, so after a change to the rules the same command takes under a minute. Delete the files to
  generate the worlds again.

CI compiles the measurement and does not run it.
