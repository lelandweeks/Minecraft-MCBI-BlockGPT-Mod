# MCBI BlockGPT

Free answers to Minecraft questions, right in chat. No API key or account needed. Type `/mcbi` and
ask.

A Fabric mod for Minecraft: Java Edition 26.4. The answers come from BlockGPT on
[mcbi.ai](https://mcbi.ai).

## What it does

Type `/mcbi` followed by your question, for example `/mcbi how do I get obsidian`. The first
paragraph of the answer appears in chat, followed by a link to the full answer on mcbi.ai. One
question at a time; asking again while an answer is on its way says so in chat.

## Structure stack

In the lower-left corner of the screen, the mod lists every structure with a piece in the chunk you
are standing in: the item icon mcbi.ai's seed map uses for it, then its name. The list moves up
while chat is open. Press J to turn it on or off; you can change the key in Controls, and the mod
remembers your choice.

The structure stack works in single player only. It reads the structures from the world running on
your computer, never from the seed. On a multiplayer server there is no such world, so it shows
nothing there. It sends nothing to mcbi.ai or anywhere else.

## What it sends to mcbi.ai

Only when you type `/mcbi`, the mod sends the question you typed to `https://mcbi.ai/api/oracle`,
and nothing else: no account, no player name, no world or game data, no telemetry. The request names
the mod and its version in its `User-Agent`. Once the first paragraph has arrived the mod closes the
connection.

mcbi.ai keeps the questions it is asked, with their answers, for 90 days, and nothing about who
asked them. Answers are written by AI and can be wrong.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) for Minecraft 26.4.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) for 26.4 in your `mods` folder.
3. Put the `mcbi-0.1.0+26.4.jar` from the releases in your `mods` folder.

The mod runs on the client only; a server does not need it.

## Settings

`config/mcbi.json` holds the structure stack's corner and whether it is shown. The mod writes it with
the defaults the first time the game starts, and saves it again when you press J:

```json
{
  "corner": "lower_left",
  "structure_stack_shown": true
}
```

The corner is one of `lower_left`, `lower_right`, `upper_left` and `upper_right`. Restart the game
after changing it.

## Building

```sh
./gradlew build       # formatting check, tests and the jar in build/libs
./gradlew runClient   # the game with the mod
./gradlew spotlessApply
```

For development against a local copy of mcbi.ai, start the game with
`-Dmcbi.address=http://localhost:3000`.

## License

MIT
