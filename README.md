# Endless Sands

Endless Sands is a survival and adventure mod for Minecraft Java Edition 1.20.1 (Forge) by MechGaming and TinyMoonMan. Inspired by Atum 2, it introduces a cursed desert dimension with its own story, resources, creatures, technology, and survival challenges.

**Current release:** 0.5.0

## Features

- Follow a mysterious voice, decode Morse messages, collect boss fragments, and uncover the buried battleground ruins.
- Restore liquid channels, power the Zenionite machinery, and perform a dragon egg sacrifice to enter Endless Sands. Multiplayer sacrifices require a unanimous vote and automatically save a pre-ritual world backup.
- Survive extreme heat, cursed sandstorms and quicksand. Discover forgotten structures, floating islands, unusual resources, and vultures.
- Unlock new crafting and inventory capabilities through glyphs. Use ancient ocean water, star-touched lava, and Zenionite energy systems.

## Installation

1. Install Minecraft Java Edition 1.20.1, Java 17 and Minecraft Forge 47.4.20 (the development version).
2. Place the Endless Sands release JAR in the Forge profile's `mods` folder.
3. For multiplayer, install the same mod version on both the server and clients.
4. Start playing and follow the A Far Off Voice advancement chain to progress through the story.

The mod's common configuration is in `config/endlesssands-common.toml`. Available options include starting new players in Endless Sands, desert generation settings, and Zenionite RF production and transfer rates.

The client configuration in `config/endlesssands-client.toml` includes `creativeInventory.useEndlessSandsCreativeTab` (enabled by default). Set it to `false` and restart Minecraft to browse the mod's items in the vanilla creative categories.

## Commands

All Endless Sands commands below require operator permission level 2 (or enabled cheats).

| Command | What it does |
| --- | --- |
| `/endlesssands battleground unbury` | Clears the nearest battleground's marked excavation areas and unwanted material or liquids, preserving the structure's intended liquid sources. |
| `/endlesssands battleground restore` | Unburies the battleground, fills in the required blueprint blocks and removes excluded liquid-lined stairs. |
| `/endlesssands battleground reset` | Resets the sacrifice and storm state, removes recorded storm deposits, restores repair guidance and returns a consumed dragon egg. Use the pre-sacrifice backup for a complete terrain rollback. |
| `/endlesssands sandstorm start` | Starts a manual cursed sandstorm throughout the Endless Sands dimension. |
| `/endlesssands sandstorm stop` | Stops the manual cursed sandstorm in the Endless Sands dimension. |

The ritual creates a ZIP of the world save in an `endlesssands-sacrifice-backups` folder beside the world folder before consuming the egg.

## Development

Open the project with a Java 17 JDK and import it as a Gradle project. Use `gradlew.bat` on Windows or `./gradlew` on Linux and macOS.

| Gradle task | What it does |
| --- | --- |
| `build` | Builds the release JAR in `build/libs`. |
| `runClient` | Starts the development Minecraft client. |
| `runServer` | Starts the development dedicated server. |
| `runData` | Regenerates block models, recipes, tags, advancements and other game data. |
| `runGameTestServer` | Runs the Forge gameplay tests. |
| `editBattlegroundRuins` | Opens the dedicated battleground structure editing world. |

The structure editor includes Creative-mode tools obtainable with `/give @s endlesssands:blueprint`, `/give @s endlesssands:un_blueprint` and `/give @s endlesssands:structure_void_marked_for_destruction`. These control repair blueprints and excavation markers.

## License and contact

See [License.md](License.md) for the source-available license, modpack and addon permissions. Third-party notices are in [docs/third-party](docs/third-party).

Report issues through the [project's issue tracker](https://github.com/Turked/EndlessSands-1.20.1-Forge/issues).

**This is an unofficial Minecraft mod. It is not approved by or associated with Mojang or Microsoft.**
