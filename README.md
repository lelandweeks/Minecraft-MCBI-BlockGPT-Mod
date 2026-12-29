# MCBI BlockGPT

Free answers in chat about Minecraft and about your own world. No API key needed.

![BlockGPT's answer to "how do you tame a horse in minecraft", in Minecraft chat](docs/screenshots/answer.png)

[Download from Modrinth](https://modrinth.com/project/1thgUngo)

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) for your Minecraft version, 1.21.11 or 26.1 to 26.4.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) and the MCBI BlockGPT jar for that version in
   your `mods` folder.
3. Start Minecraft with the Fabric profile.

It works in single-player and on any server. The server does not need the mod.

## Ask a question

Type `/mcbi` and your question. The first paragraph of the answer shows up in chat, with a link to
the rest on [mcbi.ai](https://mcbi.ai).

- `/mcbi What's the best way to find diamonds?`
- `/mcbi How do people break bedrock in survival with pistons?`
- `/mcbi How long does the llama guy who sells random stuff stick around before he disappears?`

Answers are written by AI and can be wrong. There is an hourly limit on questions, and BlockGPT has
a daily limit.

## Ask about your world

The mod remembers the worlds you play in.

- `/mcbi who sells mending?`
- `/mcbi where was that cherry grove?`
- `/mcbi where do my portals go?`
- `/mcbi which way haven't I explored?`
- `/mcbi what did I do last session?`
- `/mcbi structures` lists the structures you have found, nearest first. On servers, it lists only
  those you found with `/locate structure`.
- `/mcbi death` shows where you last died.
- `/mcbi places` lists where you spend the most time.

![The answer to /mcbi what are my favorite places: one place in the Overworld, 10 minutes spent](docs/screenshots/places.png)

When you die, chat shows where. In single-player, a timer shows how long until your stuff despawns,
and a compass points to it.

Type `/mcbi settings` to see how far you've explored, what you've found and where each of your
Nether portals goes. If you come back out of the wrong portal, it shows where to build one to fix
that.

## See the structures around you

In single-player, a list in the corner of your screen shows every structure in the chunk you are in.
On servers, the list is a guess and is off until you turn it on. Some servers don't allow it.

![The structure stack in the lower left corner, listing a Mineshaft and a Trial Chamber](docs/screenshots/structure-stack.png)

## MCBI account

Type `/mcbi signin` to see whole answers in chat and sync your world history with mcbi.ai. You can
then ask about your world there too, and use its history on any computer you sign in on.

To sign out, type `/mcbi signout`. History already on mcbi.ai stays until you delete it.

## Settings

Type `/mcbi settings`, pick a key for it in Key Binds, or press Configure in
[Mod Menu](https://modrinth.com/mod/modmenu) if you have it. There you can pause world history, hide or
move the list of structures, and turn off the timer after you die.

The Portals tab can show a picture of each Nether portal. To take one, stand 3 to 12 blocks away, look at
the portal and hold still for 3 seconds. Star a portal to keep it at the top.

![The settings screen, signed in, with "Sync history with mcbi.ai" on](docs/screenshots/settings.png)

### When a server starts a new map

On a server or Realm, type `/mcbi settings` and press "Start new" next to "Start a new history". You
get an empty history for the new map. Your old history is kept, but you can't switch back to it. If you
play there on another computer too, press "Start new" on that one as well, so both add to the same
new history.

## What the mod sends

The mod sends to mcbi.ai and nowhere else. There is no telemetry.

**Every question** sends the question, your Minecraft version, position, dimension, biome, the item
in your main hand, how many of each item you carry and what your ender chest held when you last
opened it. mcbi.ai keeps questions and answers for 90 days, but not those details. When you are not
signed in, anyone with an answer's link can open it.

**Signing in** sends your operating system and a random id for your computer. Every request after
that includes the id.

**While you are signed in, "Sync history with mcbi.ai" is on** unless you turn it off. It sends each
world's name and id (the server's address on a server), its seed in single-player, the chunks and
biomes around you, where you go and when you play, structures, deaths, portal trips, villager trades
and your ender chest. It stays on mcbi.ai until you delete it. `/mcbi places` also sends how many
containers each place has and their most common items, to name it. mcbi.ai does not keep those.

The mod never sends your player name. Turn off world history or syncing in `/mcbi settings`.

[Everything the mod sends and saves](docs/what-is-sent.md) lists each detail, and
[SECURITY.md](SECURITY.md) names the code that shows it.

## FAQ

### Which file do I download?

The one whose name ends in the first two numbers of your Minecraft version: `+26.4.jar` is for 26.4
and 26.4.1. For 1.21.11 it is `+1.21.11.jar`. 1.21.11 needs Java 21 or newer, the 26 versions Java
25.

### Is it free?

Yes. There is a limit on how many questions you can ask in an hour, and BlockGPT has a daily limit.

### I copied a world to another computer and now play both. Why do they show as one world on mcbi.ai?

The mod sees both as the same world played on two computers and combines their history. To keep the
copy separate, open it on the same computer as the original first. To remove mixed history, use
"Delete this world" on mcbi.ai.

### I copied my Minecraft instance. Why am I signed out in the copy?

Each instance has its own sign-in. [Sign in](#mcbi-account) once in the copy. The original stays signed
in, and so does an instance you rename or move.

### I run a server. How do I turn the structure list off for my players?

Send each player this text when they join, in a chat message of its own:

```text
mcbi:no-structure-guesses
```

With [EssentialsX](https://essentialsx.net), put it on a line of its own in
`plugins/Essentials/motd.txt`, and give your players the `essentials.motd` permission. EssentialsX
sends that file only to players who have it.

The mod lists no structures until the player leaves your server, and leaves the message out of their
chat. Players without the mod see it. To try it, run `/tellraw @a "mcbi:no-structure-guesses"`.

### How can I check what the mod does?

All of its code is in this repository. [SECURITY.md](SECURITY.md) lists what it sends and stores
with the code that shows it, how to check that your download was built from this code, and a prompt
for having an AI review it.

## License

All rights reserved. You can play with the mod and read its code, but not reuse or republish the code. See [LICENSE](LICENSE).

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
