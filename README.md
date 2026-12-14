# ShortsActor — Fake Player POV Recorder (Minecraft Fabric 1.21.11)

A Fabric mod built for solo Minecraft Shorts creators. Spawn realistic fake players, step directly into their POV to record any action (walking, sprinting, sneaking, breaking/placing blocks, opening doors, combat, hotbar switching), then snap back to your personal camera POV while the fake player replays your exact performance!

## Features
- **Real Fake Players**: Full `ServerPlayerEntity` actors with player models, name tags, held items, armor, physics, gravity, and world interactions (pressure plates, doors, mobs, sculk sensors).
- **One-Click POV Recording**: Click **Record POV** in the GUI (`R` key) to take control of the fake player from its first-person perspective. Your original position, rotation, gamemode, and inventory are safely saved.
- **Instant POV Return + Auto-Play**: Press `K` (or click **Stop REC**) to snap right back to your personal camera POV while the fake player automatically starts performing what you just recorded.
- **Clean Studio GUI (`R` key or `/fp gui`)**:
  - Spawn / Teleport / Remove fake players
  - Start/Stop POV Recording
  - Play / Stop / Loop individual actors
  - Play All / Stop All for multi-actor scenes
  - Auto-Play toggle
- **Minimal Recording HUD**: Only shows a clean `● REC` timer bar while recording so your final Shorts footage stays 100% clean.

## Default Keybinds (Customizable in Controls)
- `R` — Open Fake Player Studio GUI
- `K` — Stop Recording & Return to Personal POV
- `P` — Play All Fake Players
- `O` — Stop All Fake Players

## Commands
- `/fp gui` (or `/fakeplayer gui`) — Open the GUI
- `/fp spawn <name>` — Spawn a fake player at your position
- `/fp remove <name>` — Remove a fake player
- `/fp record <name>` — Start POV recording for an actor
- `/fp stoprec` — Stop recording and return to your POV
- `/fp play <name>` / `/fp stop <name>` / `/fp loop <name> <true|false>`
- `/fp playall` / `/fp stopall`

## How to Build the `.jar`
Requirements: **Java 21** (JDK 21) and internet access for Gradle to download Minecraft 1.21.11 + Fabric dependencies.

1. Extract this folder.
2. Open a terminal in the extracted `ShortsActor-1.21.11` folder.
3. Run:
   - **Windows**: `gradle build` (or `.\gradlew.bat build` if Gradle Wrapper is initialized)
   - **macOS / Linux**: `gradle build` (or `./gradlew build`)
   *(Note: If you don't have Gradle installed globally, run `gradle wrapper` once or open the folder in IntelliJ IDEA, which automatically downloads Gradle and builds the project!)*
4. Copy `build/libs/shortsactor-1.0.0.jar` (NOT `-sources.jar`) into your `.minecraft/mods/` folder alongside **Fabric API 0.141.1+1.21.11** and **Fabric Loader 0.18.4+**.
