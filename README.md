# MCBI BlockGPT

Free answers to Minecraft questions, right in chat. No API key or account needed. Type `/mcbi` and
ask.

A Fabric mod for Minecraft: Java Edition 26.4. The answers come from BlockGPT on
[mcbi.ai](https://mcbi.ai).

## What it does

Type `/mcbi` followed by your question, for example `/mcbi how do I get obsidian`. The first
paragraph of the answer appears in chat, followed by a link to the full answer on mcbi.ai. One
question at a time; asking again while an answer is on its way says so in chat.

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
