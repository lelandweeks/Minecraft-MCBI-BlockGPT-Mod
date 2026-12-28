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

Type `/mcbi` and your question. The first paragraph of the answer shows up in chat, with a link to
the whole answer on mcbi.ai. When you are [signed in](#mcbi-account), the whole answer shows up in
chat, and the link comes with it only when mcbi.ai has pictures or tables to show.

Some questions to try:

- `/mcbi How do you tame a horse?`
- `/mcbi What's the best way to find diamonds?`
- `/mcbi How do people break bedrock in survival with pistons?`
- `/mcbi How long does the llama guy who sells random stuff stick around before he disappears?`
- `/mcbi Wait...when does the game start? How do you win?`

Some questions about your own world, answered from your world history:

- `/mcbi which way haven't I explored?`
- `/mcbi where was that cherry grove?`
- `/mcbi who sells mending?`
- `/mcbi what did I do last session?`
- `/mcbi where do my portals go?`
- `/mcbi where did I die?`

`/bi` is a short form of `/mcbi`.

You can ask one question at a time. If you ask again before the answer arrives, the mod tells you to
wait.

## What the mod sends

The mod sends to mcbi.ai and nowhere else. Everything it sends says which version of the mod and of
Minecraft you are playing. There is no telemetry.

Every question you ask with `/mcbi` sends to mcbi.ai, signed in or not:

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

mcbi.ai uses these details for that answer and does not keep them. It keeps the questions it is
asked, with their answers, for 90 days. When you are signed in, the answer is saved to your account
and opens only for you. When you are not, anyone with its link can open it. Answers are written by
AI and can be wrong.

Signing in sends your operating system (Windows, macOS or Linux) and the random id for your
computer. From then on, the id goes wherever your sign-in does, so your account page on mcbi.ai can
tell your computers apart.

While you are signed in with "Back up your worlds to mcbi.ai" on, the mod also sends your
[world history](#back-up-your-worlds-to-mcbiai). It is on once you sign in, unless you turn it off
when you approve the sign-in or in the settings.

Your ender chest is part of that history. What is in other containers is not stored on mcbi.ai. Naming
your favorite places sends how many containers each place has and the most common items in them, for
that request only. See [Back up your worlds to mcbi.ai](#back-up-your-worlds-to-mcbiai). The mod never
sends your player name, your items' custom names, or the enchantments on items you carry or keep in
other containers.

## World history

The mod keeps a history of each world you play in, saved on your computer: for a single-player
world in `mcbi/journal/` inside its save folder, and for a server or Realm in `mcbi/journal/`
inside your game folder. It holds:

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

A question you ask sends what your ender chest held. The pictures of portals never leave your
computer. The rest of world history stays there too, unless you are signed in with
[Back up your worlds to mcbi.ai](#back-up-your-worlds-to-mcbiai) on. Type `/mcbi memory` to see what
it holds for the world you are in and where its folder is.

To pause world history, open the settings with `/mcbi settings`, set "World history" to Paused and
press Done. What it holds is kept, and nothing new is added. Turning it back on adds to the world you
are in at once, including the chunks already loaded around you.

## World answers

Ask about your world in your own words, as in the questions [above](#ask-a-question). Only the
question goes to mcbi.ai, with the details every question sends. mcbi.ai answers with which lookup
to make, and the mod makes it on your computer from the history of the world you are in. It can tell
you:

- which way from you is the least and the most explored
- where you last saw a biome nearest to you
- which villagers sell or buy something, at what price, and where they were last seen
- what you did in this session or the last one: time played, new chunks, structures found, deaths and
  portal trips
- where each nether portal leads, whether it brings you back, and where to build one when two portals
  share a way back, or which other portal's link that would move

Ask to see your stats, your portals or the settings, and the mod opens that tab of its
[screen](#settings). If you have something else open by then, such as a chest, it waits until you
close it.

After you respawn, a line in chat says where you died. In single-player it also says how long your
items have left, and a line with a compass in the corner of the [structure stack](#structure-stack)
counts that time down, even with the stack hidden. The compass points at your items. The timer stops
while their chunk is not loaded, and it is still there when you open the world again. Turn both off
with "Show where you died" in the settings.

In single-player, when you go through a nether portal and the game has to make the portal you arrive
at, a line in chat says so.

![After a respawn, the line in chat, and a compass with the time left in the lower left corner](docs/screenshots/items-timer.png)

These short commands answer from the history of the world you are in, in chat. They know only the
parts of the world you have been near with the mod installed.

- `/mcbi structures` lists up to ten kinds of structure found in your dimension, nearest first: how
  many of each, and where the nearest one is and how far. The position and distance are the ones the
  game's `/locate` command shows. When you are in it, above it or below it, the answer says so. End
  Cities with a ship are listed as "End City with Ship", apart from other End Cities. On a server,
  only structures you found with `/locate structure` are listed.
- `/mcbi death` shows where and how long ago you last died, and in single-player what killed you and
  how long the items you dropped have left.
- `/mcbi places` lists up to five places where you spend the most time, with the time you spent
  there, how many of your containers stand there, and how far away they are when you are in the same
  dimension. Containers in world history count, and those you placed even before you open them.
  On a server or Realm, only those you placed or put an item into count. A chunk counts once you
  have spent 10 minutes in it, and chunks that touch form one place. While you are signed in with
  [Back up your worlds to mcbi.ai](#back-up-your-worlds-to-mcbiai) on, a place can also show a name
  and a kind that BlockGPT suggested, such as "Main base (base)".

Type the word alone. With more words after it, or with capital letters, it is a question for
BlockGPT.

![The answer to /mcbi what are my favorite places: one place in the Overworld, 10 minutes spent](docs/screenshots/places.png)

## Structure stack

In single-player, the structure stack lists every structure with a piece in the chunk you are
standing in: its icon from mcbi.ai's seed map, then its name. It sits in the corner of the screen
chosen in the settings, the lower left until you choose another. An End City with a ship shows as
"End City with Ship" wherever you stand in it. In a lower corner, the list moves up while chat is
open.

To show or hide the stack, or move it to another corner, open the settings with `/mcbi settings`.
To turn it on or off with a key, set one for "Show or hide the structure stack" in Options,
Controls, Key Binds. The mod sets no key for it.

A server does not tell the game which structures it has. On a server, a Realm or a world someone else
opened to LAN, the stack shows nothing until you turn on "Show on servers" in the settings. The mod
then estimates the structures from the blocks in your chunk. It is off until you turn it on.

- Some servers don't allow this. Check the server's rules first.
- An estimate can be wrong, and a structure can be missing. What players build can look like a structure.
- The mod can estimate these: Abandoned Camp, Ancient City, Bastion Remnant, Desert Temple, End City,
  Igloo, Jungle Temple, Mineshaft, Nether Fortress, Ocean Monument, Ocean Ruins, Pillager Outpost,
  Ruined Portal, Shipwreck, Stronghold, Trail Ruins, Trial Chamber, Village, Witch Hut and Woodland
  Mansion. It does not estimate Nether Fossils or Buried Treasure, or whether an End City has a ship.
- A structure is listed only in the kind of world the game makes it in, so an End City that players
  built in an Overworld is not listed. A server's extra worlds count by their kind, whatever their
  names. A world that is not like the Overworld, the Nether or the End lists nothing.
- Estimates are not kept in world history or used in answers.
- A server can turn the stack off for its players. The setting then says so and can't be changed until
  you leave.

The stack sends nothing to mcbi.ai, to the server or anywhere else.

![The structure stack in the lower left corner, listing a Mineshaft and a Trial Chamber](docs/screenshots/structure-stack.png)

## MCBI account

When you are signed in, you see whole answers in chat, and
"[Back up your worlds to mcbi.ai](#back-up-your-worlds-to-mcbiai)" is on unless you turn it off.
BlockGPT questions and world history never need an account.

- `/mcbi signin` shows a code and a link. Approve the code on mcbi.ai to sign in.
- `/mcbi signout` signs you out and turns "Back up your worlds to mcbi.ai" off. Worlds already
  stored on mcbi.ai stay until you delete them.

The settings have a button for both. The mod keeps your sign-in in the `.mcbi` folder in your home
folder, outside Minecraft, and sends it only to mcbi.ai. Do not share that folder: anyone who has
your sign-in can use the mod as you. If you shared it, press Unlink on your mcbi.ai account page.

## Back up your worlds to mcbi.ai

While you are signed in, this switch in the settings keeps your world history on mcbi.ai. It is on
once you sign in, unless you turn it off when you approve the sign-in. Your world history follows you
to any computer you sign in on, and you can ask BlockGPT about your world on mcbi.ai. The mod sends
your sign-in and, for each world you play in:

- the world's name, its Minecraft version, whether it is single-player, a server or a Realm, and in
  single-player its seed
- an id for the world: a random one kept in the save folder, the server's address, or the Realm's id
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

The first time, it sends all of this that world history already holds for the world, even from before
you signed in. After that it sends what is new, at most once a minute and once when you leave the
world. What does not arrive is sent again later. The other containers world history holds, which of
them are yours and what is in them are not stored on mcbi.ai. Neither are the pictures of your
portals: they never leave your computer.

What the backup includes can change without notice. The current list is at https://mcbi.ai/privacy.

When you open a world, the mod downloads what your other computers added there and adds it to the
world history on this computer. Answers about your world, and the
Your world and Portals tabs, then use all of them.

When one of your favorite places has no name, the mod also asks BlockGPT to name them, at most once
a day for each world. It looks for such a place when you open a world, every 10 minutes while you
play, and when you list your favorite places. It sends each place's dimension, the time you spent
there, how many containers of each kind stand there, the 20 most common items in them with their
counts, its biomes and its kinds of structure. On a server or Realm, only containers you placed or
put an item into count. For a container you placed and have not opened, only its kind is sent.
mcbi.ai does not keep these.

Turning the switch off, or signing out, stops all of this at once. What is already on mcbi.ai stays
until you delete it. "Delete this world from mcbi.ai" in the settings deletes the world you are in
from mcbi.ai for every computer. "Sync again" starts sending it again.

## Settings

Type `/mcbi settings`, or press the key you set for "Open the MCBI BlockGPT settings" in Key Binds,
to open the mod's screen. With [Mod Menu](https://modrinth.com/mod/modmenu) installed, its
Configure button opens it too; the mod works without Mod Menu. It has three tabs. Settings holds
every setting the mod has:

- Your world: "World history" is On or Paused. "Show where you died" turns the
  line after you respawn and the timer for your items on or off. While you are signed in,
  [Back up your worlds to mcbi.ai](#back-up-your-worlds-to-mcbiai) is below it. Inside a world,
  while you are signed in and world history is on, it also says whether the world is synced, with
  "Delete this world from mcbi.ai".
- Structure stack: "Show the stack", "Show on servers" and "Corner".
- Controls: "Keys" opens the game's Key Binds screen.
- Account: "MCBI account" signs you in or out at once, without Done.

Done saves your changes and applies them at once, on any tab. Cancel and Escape
change nothing. "Turn on world history", which the other tabs show while it is paused, saves at once.

![The settings screen, signed in, with "Back up your worlds to mcbi.ai" on](docs/screenshots/settings.png)

Your world shows what world history holds about the world you are in: how far you explored and how
long you played in each dimension, what your containers hold, what you found, how you died and your
favorite places. What it doesn't know is left out. Your ender chest is not shown or counted.

![The Your world tab, with chunks, time, storage, structures, deaths and favorite places](docs/screenshots/your-world.png)

Portals shows where each nether portal you used leads: both ways, or one way when coming back takes
you to a different portal, and then where to build one of its own. The star on a row
keeps it at the top. In a window that is wide enough, the tab also shows a picture of each portal.

To take a picture, look at a portal from 3 to 12 blocks away in first person and hold still for 3
seconds. A line in the structure stack's corner tells you how. The portal keeps its picture until
you press "Remove picture", and then you can take a new one.

![The Portals tab, listing where portals lead, with pictures of them](docs/screenshots/portals.png)

## FAQ

### Which file do I download?

The one whose name ends in the first two numbers of your Minecraft version:
`mcbi-0.2.0+26.4.jar` is for 26.4 and 26.4.1. For 1.21.11 it is `mcbi-0.2.0+1.21.11.jar`. 1.21.11
needs Java 21 or newer, the 26 versions Java 25.

### Is it free?

Yes. There is a limit on how many questions you can ask in an hour, and BlockGPT has a daily limit.
When you reach one, the mod says so in chat.

### Do I need an account?

Not for BlockGPT questions or world history, and no API key ever. See [MCBI account](#mcbi-account).

### I copied a world to another computer and now play both. Why do they show as one world on mcbi.ai?

The mod treats a world it sees on two computers as the same world played in two places, so their
data is combined. To keep a copy separate, open it on the same computer as the original first. The
mod then gives the copy its own entry. To remove mixed data, use "Delete this world" on mcbi.ai.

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
