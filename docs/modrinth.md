Free answers in chat about Minecraft and about your own world. No API key needed.

![BlockGPT's answer to "how do you tame a horse in minecraft", in Minecraft chat](https://raw.githubusercontent.com/lelandweeks/Minecraft-MCBI-BlockGPT-Mod/v0.2.0/docs/screenshots/answer.png)

## Ask a question

Type `/mcbi` and your question. The first paragraph of the answer shows up in chat, with a link to the rest on [mcbi.ai](https://mcbi.ai).

- `/mcbi What's the best way to find diamonds?`
- `/mcbi How do people break bedrock in survival with pistons?`
- `/mcbi How long does the llama guy who sells random stuff stick around before he disappears?`

Answers are written by AI and can be wrong. There is an hourly limit on questions, and BlockGPT has a daily limit.

## Ask about your world

The mod remembers the worlds you play in.

- `/mcbi who sells mending?`
- `/mcbi where was that cherry grove?`
- `/mcbi where do my portals go?`
- `/mcbi which way haven't I explored?`
- `/mcbi what did I do last session?`
- `/mcbi structures` lists the structures you have found, nearest first. On servers, it lists only those you found with `/locate structure`.
- `/mcbi death` shows where you last died.
- `/mcbi places` lists where you spend the most time.

![The answer to /mcbi what are my favorite places: one place in the Overworld, 10 minutes spent](https://raw.githubusercontent.com/lelandweeks/Minecraft-MCBI-BlockGPT-Mod/v0.2.0/docs/screenshots/places.png)

When you die, chat shows where. In single-player, a timer shows how long until your stuff despawns, and a compass points to it.

Type `/mcbi settings` to see how far you've explored, what you've found and where each of your Nether portals goes. If you come back out of the wrong portal, it shows where to build one to fix that.

## See the structures around you

In single-player, a list in the corner of your screen shows every structure in the chunk you are in. On servers, the list is a guess and is off until you turn it on. Some servers don't allow it.

![The structure stack in the lower left corner, listing a Mineshaft and a Trial Chamber](https://raw.githubusercontent.com/lelandweeks/Minecraft-MCBI-BlockGPT-Mod/v0.2.0/docs/screenshots/structure-stack.png)

## MCBI account (optional)

Type `/mcbi signin` to see whole answers in chat and sync your world history with mcbi.ai. You can then ask about your world there too, and use its history on any computer you sign in on.

## What the mod sends

The mod sends to mcbi.ai and nowhere else. There is no telemetry.

**Every question** sends the question, your Minecraft version, position, dimension, biome, the item in your main hand, how many of each item you carry and what your ender chest held when you last opened it. mcbi.ai keeps questions and answers for 90 days, but not those details. When you are not signed in, anyone with an answer's link can open it.

**Signing in** sends your operating system and a random id for your computer. Every request after that includes the id.

**While you are signed in, "Sync history with mcbi.ai" is on** unless you turn it off. It sends each world's name and id (the server's address on a server), its seed in single-player, the chunks and biomes around you, where you go and when you play, structures, deaths, portal trips, villager trades and your ender chest. It stays on mcbi.ai until you delete it. `/mcbi places` also sends how many containers each place has and their most common items, to name it. mcbi.ai does not keep those.

The mod never sends your player name. Turn off world history or syncing in `/mcbi settings`.

[Everything the mod records and sends](https://github.com/lelandweeks/Minecraft-MCBI-BlockGPT-Mod/tree/v0.3.0#what-the-mod-sends)

## Install

Needs [Fabric Loader](https://fabricmc.net/use/) and [Fabric API](https://modrinth.com/mod/fabric-api). Works on Minecraft 1.21.11 and 26.1 to 26.4, in single-player and on any server. The server does not need the mod.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
