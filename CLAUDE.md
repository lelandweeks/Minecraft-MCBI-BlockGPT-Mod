# CLAUDE.md

## Repo overview
MCBI BlockGPT is a Fabric mod for Minecraft: Java Edition that brings mcbi.ai into the game. Mod id `mcbi`. All rights reserved, public source.

- Minecraft 1.21.11 and 26.1 to 26.4, one jar per release line, Fabric Loader, Fabric API. Java 21 for 1.21.11, Java 25 for the 26.x lines. Each line's versions and its own classes are in `versions/<line>/`; see `docs/release-lines.md`.
- Build with the Gradle wrapper only: `./gradlew build` builds every line, `-Pline=26.4` one. Never a system Gradle.
- Run the game: `./gradlew :26.4:runClient`. Format: `./gradlew spotlessApply`. Test: `./gradlew test`.
- Before writing code that depends on Fabric or Minecraft APIs, read the current Fabric documentation and each line's template for the exact names. Do not write from memory; these APIs change every Minecraft version.

## Features
- `/mcbi <question>` sends the question to mcbi.ai's BlockGPT with what the player carries, where they are and what their ender chest held when they last opened it. A player who is not linked sees the first paragraph in chat and a link to the full answer on mcbi.ai. A linked player sees the whole answer, and the link only when mcbi.ai draws pictures or tables with it.
- A question about the player's own world is answered on their computer from world history: the least and most explored directions, the nearest recorded biome, villager trades, a recap of a session, and where portals lead. mcbi.ai answers the question with a world action, and the mod looks it up.
- World history follows each villager whose trades the player opened: where it was last seen, and whether it is gone.
- The mod's screen has three tabs: Settings, World history and Portals. The last two show what world history holds about the open world, worked out on the journal thread when the tab opens. A question can open a tab.
- The mod takes a small picture of a nether portal that has none when the player looks at it from 3 to 12 blocks away and holds still for 3 seconds. The structure stack's corner shows "Look at the portal", "Step back from the portal" or "Hold still 3". The Portals tab shows the pictures, and a button there removes one. A mixin takes the picture before the game draws the hand and its interface.
- In single-player, chat shows "The game made a new portal here." when the game creates a portal for the player's trip. A mixin detects it, and nothing is stored or sent.
- A star on a row of the Portals tab keeps the row at the top. It is part of world history and is synced.
- After a respawn, chat shows where the player died, and in single-player how long until their items despawn. In single-player, a timer above the structure stack counts that down for each of the last deaths, with a compass that points at the items, and shows with the stack hidden too. The time is kept with the world. One setting turns off both.
- On a server or Realm, "Start a new history" in the settings leaves the history there as it is and starts an empty one, for a server that starts a new map at the same address. The new one's world id has a number after it. See `docs/journal-format.md`.
- "Sync history with mcbi.ai" sends the journal's world history to mcbi.ai and fetches it back, for a player who is signed in. It is on once they sign in, unless they turn it off.
- A stack in the lower-left corner of the screen lists every structure whose pieces touch the player's current chunk: one line per structure, the game's icon and the structure's name, no distances. In single-player it reads the structure data from the game running on the player's computer, never from the seed. On a server it estimates them from the blocks in the chunk, only while "Show on servers" is on. That setting is off by default, and a server can turn the stack off. Estimates never go into world history, an answer or a request. See `docs/structure-estimates.md`. It moves up or hides while chat is open. A key turns it on or off, and its corner can be changed in the config.

## Branching
- Never commit directly to `main` or `develop`. All changes reach them through pull requests.
- Small features: branch off `develop`, pull request back into `develop`.
- Large features: an epic branch off `develop` (`epic/<name>`). Its features branch off the epic and pull request back into it; the finished epic goes back into `develop` as one pull request.
- Hotfixes: branch off `main`, pull request back into `main`, then merge `main` into `develop`.
- Leland reviews and merges every pull request. Never merge and never push to `main`. The only pull requests into `main` are hotfixes and releases. A release is `develop` into `main`, titled `Release 0.3.0`, opened as a draft when Leland asks for it.
- Never push a commit whose build or tests fail. Amend rather than adding fix commits before a push.
- No trailers or attribution in commit messages or pull request descriptions: no `Co-Authored-By`, no `Claude-Session`, no "Generated with" line. Strip any that tooling adds by default.
- No adjacent work. Name anything else worth doing in one line in the report; do not start it.
- A pull request description says what changed, in a few bullets. No test checklist, no "not checked" section, no review notes and no decision log.
- A pull request title follows the commit subject rule: `area: what changed`.
- Open every pull request as a draft. Leland marks it ready.

## Code quality and taste
- All code must be human readable by someone who has not seen it before.
- Follow the code style in `CLAUDE.local.md`. Where it is silent, match the nearest existing code. Where neither decides, choose the plainer form and add the rule to `CLAUDE.local.md`.
- Keep each change as small as possible. Smaller diffs carry less unneeded complexity.
- Use existing methods before writing new ones. Search the repo first.
- Trust internal data. Do not validate or re-check values passed between methods inside the mod.
- Validate all external data at the point it enters the mod: responses from mcbi.ai, the config file, and anything a server sends. Parse it into a typed record with explicit checks, using the Gson that ships with Minecraft. Never cast a value whose shape is unknown.
- Compare identifiers exactly: `equals` or `Set.contains`, never `String.contains`, `startsWith` or a regex.
- Return an empty collection, never `null`. A single value that may be missing is an `Optional`.
- Log only through the mod's logger. Configuration comes only from the config file and the one development system property under Network and privacy. Whether the world features need a linked account is the one setting read from mcbi.ai, at startup.

## Minecraft and Fabric
- Client-only code lives in the client source set (`src/client`). The common source set must never import a client class.
- Use Fabric API events and callbacks. A mixin is allowed only when no event exists, and it carries a one-line comment naming why no event works.
- No access wideners, reflection or bundled libraries beyond Fabric API without Leland's approval.
- Touch client game state only on the client thread. Touch the integrated server's world only on the server thread, by scheduling the work on it.
- Nothing runs every frame except drawing values that are already computed. The structure stack recomputes when the player enters a new chunk, and at most once a second otherwise.
- Keep version-specific code in as few classes as possible, so a port to a new Minecraft version touches little.
- Pure logic, such as reading the streamed answer and cutting the first paragraph, lives in plain Java classes with no Minecraft imports.

## Network and privacy
- Send requests only to mcbi.ai. The address lives in one constant. For local development, a JVM system property may override it for every request, only with an `http` or `https` address on this computer (`localhost`, `127.0.0.1` or `[::1]`). The override is logged at startup, and any other is ignored with a warning. To use it: `JAVA_TOOL_OPTIONS="-Dmcbi.address=http://localhost:3000" ./gradlew :26.4:runClient`.
- Never make a web request on the client or server thread. Every request has a timeout.
- One question at a time per player. A second `/mcbi` while one is in flight says so in chat and sends nothing.
- For a player who is not linked, close the connection once the first paragraph has arrived. For a linked player, read the stream to its end.
- Requests identify the mod, its version and the Minecraft version in the `User-Agent`.
- Every BlockGPT question carries what the player carries, their position, dimension, biome, game version and the journal's record of the ender chest, from every player, and the account token when the player is linked. Every request with the token also carries this computer's random id. Account requests send nothing more, except that linking sends the operating system and that id. No telemetry. Apart from the ender chest in a question, world history and details of favorite places are sent only while the player is linked and has "Sync history with mcbi.ai" on. Signing in turns it on, unless the player turns it off while approving the code, and signing out turns it off. Every request that carries world history goes through `SyncClient`. The ender chest is synced, with only the item fields in `SentItem`. The journal's other containers, whose they are and their items are never synced. Portal pictures are never sent. Every detail that can be sent is listed in `docs/what-is-sent.md`.
- The mod makes one request at startup to read whether the world features need a linked account, plus one to check the saved token when the player is signed in.
- Never write question or answer text to the log.

## Player-visible text
- Every message the player can see is a key in `assets/mcbi/lang/en_us.json`, never a string in code.
- Sentence case. Plain words. No "please", no exclamation marks, no "successfully".
- Say what the player gets or should do, in words players use: "You dropped your stuff. It despawns in 4 min 59 s." Do not explain how the mod works. The same goes for the README and pull request descriptions.
- Every failure shows the player a short message that says what happened and what to do: rate limited, daily limit reached, busy, offline, timed out. Never a stack trace or a raw error string. Log the details at warn.
- A failed startup request or sync with mcbi.ai is logged at warn and shows the player nothing.

## Formatting
- Spotless with google-java-format, checked by the build. Run `./gradlew spotlessApply` before every commit.

## Dependencies
- Fabric API only. Adding any other dependency needs Leland's approval.

## Testing
- Unit tests are regression guards for critical logic, not a way to anchor behavior.
- Write unit tests only for critical pure logic, to keep CI time down: the streamed-answer readers, the first-paragraph cut, response parsing and error mapping, the sync cursor, merging, world identity and trail sampling, sessions, villager trades and which containers are the player's, and that no world history is sent without a link or with the switch off.
- JUnit. The build fails when a test fails.
- Every feature a player can see gets a client game test in `src/gametest/`. A feature is not done until its test passes on every line.
- Run the game tests on one line: `./gradlew :26.4:runClientGameTest`. CI runs them on every line.

## Docs
- The README is for players: what the mod does, how to install it, its commands, what it sends in short, its settings. Everything in it is something a player can see or do. It says "signed in", not "linked", and holds no endpoint addresses. A feature adds a row or a line, not a section.
- `CONTRIBUTING.md` says how to build and release the mod. The README does not link to it.
- `docs/modrinth.md` is the text of the Modrinth page. It and the README say the same, and change in the same pull request.
- `SECURITY.md` lists what the mod sends and stores, with the file that shows each. A change to either updates it in the same pull request.
- `docs/` holds what a contributor needs that the code does not show. It describes what is true now.
- None of them holds history, decisions, research or plans.

## Versioning and release
- Mod version is semantic version plus Minecraft version: `0.2.0+26.4`.
- The Modrinth page states that the mod sends the typed question to mcbi.ai, and carries the AI-generated content disclosure.

## Scratch files
- `CLAUDE.local.md` and scratch or experiment files are gitignored and never committed. Delete anything untracked before staging.
