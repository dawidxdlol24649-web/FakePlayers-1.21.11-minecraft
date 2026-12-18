# FakePlayers

A configurable simulated-player plugin project for **Paper 1.21.11**.

> **Development status:** this is the initial buildable project scaffold. The management command and configuration are present; NPC spawning, skins, TAB integration, movement, chat, PvP, death handling and respawns are not implemented yet.

## Important technical limitation

Plugin-created NPCs are simulated entities, not independent Minecraft client connections. They cannot genuinely log into the server or consume real player slots. A real client connection requires a separate Minecraft client process.

## Build

Requires Java 21 and Maven:

```bash
mvn clean package
```

The JAR is created in `target/`.

## GitHub Actions

The included workflow builds the plugin on pushes and pull requests to `main`. Download the compiled JAR from the workflow run's **Artifacts** section.

## Commands

- `/fakeplayers on`
- `/fakeplayers off`
- `/fakeplayers status`
- `/fakeplayers reload`

Permission: `fakeplayers.admin` (operators by default).

## Configuration

Edit `plugins/FakePlayers/config.yml`. The initial roster contains 19 example names and can be changed by each server owner.

## Unofficial project

Creator names are optional example NPC profile names. This project is not affiliated with or endorsed by the creators referenced in the default configuration.
