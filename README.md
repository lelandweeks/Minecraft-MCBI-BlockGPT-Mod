# MCBI BlockGPT

Forgot where you died, or where that cherry grove was? Ask in chat. It knows your world and the
rest of Minecraft. Free, no API key needed.

![BlockGPT's answer to "how do you tame a horse in minecraft", in Minecraft chat](docs/screenshots/answer.png)

[Download from Modrinth](https://modrinth.com/project/1thgUngo)

A Fabric mod for Minecraft: Java Edition 1.21.11 and 26.1 to 26.4. Every feature works on every
one of them. The answers come from BlockGPT on [mcbi.ai](https://mcbi.ai).

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) for your Minecraft version.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) for that version in your `mods` folder.
3. Put the MCBI BlockGPT jar for your Minecraft version in your `mods` folder.
4. Start Minecraft with the Fabric profile.

## Ask a question

Type `/mcbi` and your question. You get the first paragraph in chat and a link to the full answer on
mcbi.ai. [Sign in](#mcbi-account) to get the full answer in chat. You then get a link only when
mcbi.ai has pictures or tables to show.

Some questions to try:

- `/mcbi How do you tame a horse?`
- `/mcbi What's the best way to find diamonds?`
- `/mcbi How do people break bedrock in survival with pistons?`
- `/mcbi How long does the llama guy who sells random stuff stick around before he disappears?`
- `/mcbi Wait...when does the game start? How do you win?`

Ask about your own world too:

- `/mcbi which way haven't I explored?`
- `/mcbi where was that cherry grove?`
- `/mcbi who sells mending?`
- `/mcbi what did I do last session?`
- `/mcbi where do my portals go?`
- `/mcbi where did I die?`

`/bi` is a short form of `/mcbi`.

You can ask one question at a time.

## What the mod sends

The mod only sends data to mcbi.ai. There is no telemetry. Every request includes your mod and
Minecraft versions.

When you ask a question, signed in or not, the mod sends:

- the question you typed
- your Minecraft version
- the dimension you are in, and your position in it as block x, y and z
- the biome you are in
- the item in your main hand
- how many of each item you carry, armor and offhand included
- what your ender chest held in this world when you last opened it, and when that was: each item with
  its count, enchantments and potion, and what the shulker boxes and bundles in it held. While
  "World history" is Paused, only that there is none.
- when you are signed in, your sign-in and a random id for your computer

mcbi.ai uses these details for that answer and does not keep them. It keeps questions and answers for
90 days. If you are signed in, your answers are saved to your account and only you can open them. If
not, anyone with the link can open them. Answers are written by AI and can be wrong.

Signing in sends your operating system (Windows, macOS or Linux) and the random id for your
computer. After that, every request with your sign-in includes the id, so your account page on
mcbi.ai can tell your computers apart.

While you are signed in with "Sync history with mcbi.ai" on, the mod also sends your
[world history](#sync-history-with-mcbiai). It is on once you sign in, unless you turn it off
when you approve the sign-in or in the settings.

That includes your ender chest. What is in other containers is not stored on mcbi.ai. To name your
favorite places, the mod sends how many containers each place has and the most common items in them.
mcbi.ai does not keep those. The mod never sends your player name, your items' custom names, or the
enchantments on items you carry or keep in other containers.

## World history

The mod saves a history of each world you play in on your computer. For single-player, it is in
`mcbi/journal/` in the world's save folder. For a server or Realm, it is in `mcbi/journal/` in your
game folder. It saves:

- every chunk loaded around you and the biomes in it
- structures that reach those chunks or that your explorer maps show, in single-player only, and
  structures you find with `/locate structure`, on servers too
- where and when you die, and what killed you. On a server, that is the last hit the server told the
  game about.
- where you leave and arrive when you go through a nether portal, and which portals you starred
- a small picture of each nether portal you hold still in front of. It shows only the world, without
  your hand, chat or the rest of the interface.
- how long you spend in each chunk, not counting time paused in single-player
- where you go: your position each time you are 8 blocks from the last one, change
  dimension or teleport
- the world's name and Minecraft version, and in single-player its seed
- when you start and stop playing, and how long the game was paused
- the trades of each villager whose trade screen you open: who it is, where it stands and what it
  offers. Not wandering traders.
- whether such a villager is still where it was last seen, and where it went
- which containers you place, and their kind, and which you put an item into
- what is inside each container you open, including the shulker boxes and bundles in it, and your
  ender chest. On a server, a Realm or a world open to LAN, only containers you placed or put an
  item into, never one you only look into.

Portal pictures never leave your computer. Your ender chest is sent when you ask a question. The rest
stays on your computer too, unless you are signed in with
[Sync history with mcbi.ai](#sync-history-with-mcbiai) on. Type `/mcbi history` to see how much is
saved for the world you are in, and where.

To pause world history, type `/mcbi settings`, set "World history" to Paused and press Done. You keep
everything already saved, and nothing new is added until you turn it back on.

### When a server starts a new map

On a server or Realm, type `/mcbi settings` and press "Start new" next to "Start a new history". You
get an empty history for the new map. Your old history is kept, but you can't switch back to it. If you
play there on another computer too, press "Start new" on that one as well, so both add to the same
new history.

## World answers

Ask about your world in your own words, as in the questions [above](#ask-a-question). mcbi.ai gets
your question and the [details every question sends](#what-the-mod-sends), and works out what to look
up. The mod then looks it up in the history on your computer. You can ask:

- which direction you have explored the least or the most
- where the nearest biome of a kind is that you have already seen
- which villagers sell or buy something, at what price, and where you last saw them
- what you did this session or last session
- where your nether portals go, and where to build one so it links the way you want

Ask to see your stats, your portals or the settings, and the mod opens that [screen](#settings).

### When you die

Chat shows where you died. In single-player, a timer shows how long until your stuff despawns, and a
compass points to it. The timer pauses while you are far away, because the game doesn't despawn items
there. It is still there after you leave the world and come back. To turn all of this off, use "Show
where you died" in the settings.

![Where you died, in chat, and a compass with the time left in the lower left corner](docs/screenshots/items-timer.png)

### Short commands

These only know the parts of the world you have been near with the mod installed.

- `/mcbi structures` lists up to ten kinds of structure you have found in your dimension, with how many
  and where the nearest one is. End Cities with a ship are listed as "End City with Ship". On a
  server, it only lists structures you found with `/locate structure`.
- `/mcbi death` shows where and when you last died. In single-player, it also shows what killed you and
  how long until your stuff despawns.
- `/mcbi places` lists up to five places where you spend the most time, and how many of your containers
  are there. A chunk counts once you have spent 10 minutes in it, and chunks that touch count as one
  place. On a server or Realm, only containers you placed or put an item into count. While you are
  signed in with [Sync history with mcbi.ai](#sync-history-with-mcbiai) on, BlockGPT gives your places
  names, such as "Main base (base)".

Type them exactly as shown. With extra words or capital letters, BlockGPT gets them as a question.

![The answer to /mcbi what are my favorite places: one place in the Overworld, 10 minutes spent](docs/screenshots/places.png)

## Structure stack

The structure stack lists the structures in the chunk you are standing in, in the lower left corner of
your screen. To hide it or move it to another corner, type `/mcbi settings`. To show or hide it with a
key, pick one for "Show or hide the structure stack" in Options, Controls, Key Binds.

On a server, a Realm or a world someone else opened to LAN, the stack is empty until you turn on "Show
on servers" in the settings. Servers don't share where their structures are, so the mod estimates them
from the blocks in your chunk.

- Some servers don't allow this. Check the server's rules first.
- An estimate can be wrong, and a structure can be missing. What players build can look like a structure.
- The mod can estimate these: Abandoned Camp, Ancient City, Bastion Remnant, Desert Temple, End City,
  Igloo, Jungle Temple, Mineshaft, Nether Fortress, Ocean Monument, Ocean Ruins, Pillager Outpost,
  Ruined Portal, Shipwreck, Stronghold, Trail Ruins, Trial Chamber, Village, Witch Hut and Woodland
  Mansion. It does not estimate Nether Fossils or Buried Treasure, or whether an End City has a ship.
- It works in a server's extra worlds too, such as a mining world, as long as they are like the
  Overworld, the Nether or the End.
- Estimates are not saved in world history or used in answers.
- A server can turn the stack off for its players.

The stack sends nothing to mcbi.ai, to the server or anywhere else.

![The structure stack in the lower left corner, listing a Mineshaft and a Trial Chamber](docs/screenshots/structure-stack.png)

## MCBI account

Sign in to get full answers in chat and to
[sync your history with mcbi.ai](#sync-history-with-mcbiai). You don't need an account for BlockGPT
questions or world history.

- `/mcbi signin` shows a code and a link. Approve the code on mcbi.ai to sign in.
- `/mcbi signout` signs you out and stops syncing. History already on mcbi.ai stays until you delete it.

You can also do both in the settings. The mod keeps your sign-in in the `.mcbi` folder in your home
folder, outside Minecraft, and sends it only to mcbi.ai. Do not share that folder: anyone who has
your sign-in can use the mod as you. If you shared it, press Unlink on your mcbi.ai account page.

## Sync history with mcbi.ai

Get your world history on any computer you sign in on, and ask BlockGPT about your world on mcbi.ai.
Syncing is on once you sign in, unless you turn it off when you approve the sign-in or in the
settings. The mod sends your history, never your world files. With your sign-in, it sends for each
world you play in:

- the world's name, its Minecraft version, whether it is single-player, a server or a Realm, and in
  single-player its seed
- an id for the world: a random one kept in the save folder, or the server's address or the Realm's id,
  with a number after it once you start a new history
- a random id for your computer
- each chunk loaded around you, with its biomes, and the time you spent in it
- your position over time, one point each time you are 8 blocks from the last, change dimension or
  teleport
- the structures found, your deaths, your trips through nether portals and the portals you
  starred
- the names BlockGPT gave your favorite places
- when you start and stop playing, and how long the game was paused
- the villager trades you opened, with who each villager is and where it stands, and whether it is
  still where it was last seen, and where it went
- what your ender chest held when you opened it, and when that was: each item with its count,
  enchantments and potion, and what the shulker boxes and bundles in it held. Custom names are left
  out.

The first sync sends everything already saved for the world, even from before you signed in. After
that, it sends what is new at most once a minute and when you leave the world. Your other containers,
what is in them and your portal pictures are not stored on mcbi.ai.

What is synced can change without notice. The current list is at https://mcbi.ai/privacy.

When you open a world, the mod downloads what you did there on your other computers and adds it to the
history on this one.

BlockGPT also names your favorite places, at most once a day for each world. The mod checks for places
without a name when you open a world, every 10 minutes while you play, and when you list your favorite
places. To name them, it sends each place's dimension, the time you spent
there, how many containers of each kind stand there, the 20 most common items in them with their
counts, its biomes and its kinds of structure. On a server or Realm, only containers you placed or
put an item into count. For a container you placed and have not opened, only its kind is sent.
mcbi.ai does not keep these.

To stop syncing, turn it off in the settings or sign out. What is already on mcbi.ai stays until you
delete it. "Delete this history from mcbi.ai" in the settings deletes the history of the
world you are in from mcbi.ai, for every computer. Your Minecraft world stays. "Sync again" starts
sending it again.

## Settings

Type `/mcbi settings`, pick a key for "Open the MCBI BlockGPT settings" in Key Binds, or press Configure
in [Mod Menu](https://modrinth.com/mod/modmenu) if you have it.

Press Done to save your changes. Cancel and Escape discard them. Signing in or out, starting a new
history and deleting your history from mcbi.ai work right away, without Done.

![The settings screen, signed in, with "Sync history with mcbi.ai" on](docs/screenshots/settings.png)

The World history tab shows how far you have explored, how long you have played, what is in your
containers, what you have found, how you died and your favorite places. Your ender chest is not
counted.

![The World history tab, with chunks, time, storage, structures, deaths and favorite places](docs/screenshots/your-world.png)

The Portals tab shows where each of your nether portals goes. If the way back takes you to a different
portal, it shows where to build one to fix that. Star a portal to keep it at the top. If you don't see
pictures, make the window wider.

To take a portal's picture, stand 3 to 12 blocks away in first person, look at it and hold still for 3
seconds. To take a new one, press "Remove picture" first.

In single-player, chat tells you when the game creates a new portal for your trip.

![The Portals tab, with pictures of portals and where they go](docs/screenshots/portals.png)

## FAQ

### Which file do I download?

The one whose name ends in the first two numbers of your Minecraft version:
`mcbi-0.2.0+26.4.jar` is for 26.4 and 26.4.1. For 1.21.11 it is `mcbi-0.2.0+1.21.11.jar`. 1.21.11
needs Java 21 or newer, the 26 versions Java 25.

### Is it free?

Yes. There is a limit on how many questions you can ask in an hour, and BlockGPT has a daily limit.

### Do I need an account?

Not for BlockGPT questions or world history, and no API key ever. See [MCBI account](#mcbi-account).

### I copied a world to another computer and now play both. Why do they show as one world on mcbi.ai?

The mod sees both as the same world played on two computers and combines their history. To keep the
copy separate, open it on the same computer as the original first. To remove mixed history, use
"Delete this world" on mcbi.ai.

### I copied my Minecraft instance. Why am I signed out in the copy?

Each instance has its own sign-in. [Sign in](#mcbi-account) once in the copy. The original stays signed
in, and so does an instance you rename or move.

### Does it work on servers?

Yes. The mod runs on your computer only, so it works in single-player and on any server, and the
server does not need it installed.

### I run a server. How do I turn the structure stack off for my players?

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
