# Structure guesses

A server does not tell the game which structures it has. The rules in
`src/main/resources/assets/mcbi/structure-guesses.json` name the structures that the blocks in a
chunk point to. `ai.mcbi.guesses` reads the chunk and applies the rules. Nothing in the mod uses
them yet.

## The rules

Each entry is for one group in `structures.json`:

- `key`: the group's key.
- `dimensions`: the chunk must be in one of them.
- `strict`, `wide` and `chosen`: three sets of rules. `strict` makes the fewest wrong guesses, `wide`
  finds more, and `chosen` is as wide as it can be without guessing what players build.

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

### A world players built in

```sh
./gradlew -Pline=26.4 :26.4:runStructureMeasurement -Pworld=<path to a copy of the world>
```

This samples every finished chunk of a saved world and writes `report-saved-world.md` and
`saved-world.tsv.gz`. Give it a copy: opening a world saves it in the newer version's form. The
game's record of each chunk's structures is in the save, so the true answer is known.

The report counts the chunks where players spent at least 10 minutes apart from the rest. It also
counts the odd regions alone, those whose x and z add up to an odd number, since `chosen` was
written from the even ones. "Fences alone" is a Nether Fortress guessed from nether brick fences and
nothing else, which no rule does.

CI compiles the measurement and does not run it.
