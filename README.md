# Pearl Preview

Client-side Fabric mod for Minecraft Java 1.21.11.

Pearl Preview displays a semi-transparent copy of the player who threw each nearby ender pearl at the predicted impact/teleport position. The preview uses that player's skin and model colours without applying a colour tint.

## Current implementation

- Tracks nearby ender pearls thrown by **you and other players** independently, as long as their player owner is available to the client.
- Searches within 128 blocks of the local player.
- Simulates each pearl's current velocity with vanilla gravity and drag.
- Uses Minecraft's block-collider ray trace, so non-full-block collision shapes are considered.
- Marks possible entity hits, fluids, bubble columns and portal interactions as uncertain; uncertain predictions are not drawn.
- Draws a preview only when the simulation finds a confirmed block impact. A simulation timeout is not shown as a valid destination.
- Displays an estimated countdown in seconds above each ghost, based on the simulated ticks remaining until the predicted impact.
- Lets the countdown be enabled or disabled in `config/pearlpreview.properties` with `countdown.enabled=true` or `false`. The file is created automatically on first launch.
- Builds a separate player render state for every pearl and draws it with a translucent skin render type.
- Removes the preview when the pearl is no longer tracked as active.

The countdown and destination are client-side estimates, not guarantees of the server's final teleport. Server corrections, moving entities, special blocks and environment changes can affect the result.

## Target

- Minecraft Java Edition 1.21.11
- Fabric Loader 0.18.1 or newer
- Fabric API 0.141.7+1.21.11
- Java 21
- Official Mojang mappings

## Build

Run `gradle build` from the project root. The remapped mod JAR is expected in `build/libs/`.

The GitHub Actions build completed successfully on 7 December 2026 using Gradle 9.9.1 and Java 25; the produced mod classes target Java 21. The JAR was checked for the expected mod entry points and mixin configuration. An in-game test has **not yet been performed**, so this is a build-verified preview release, not a gameplay-verified release. The GitHub Actions workflow uploads the JAR as an artifact.
