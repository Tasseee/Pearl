# Pearl Preview

Client-side Fabric mod for Minecraft Java 1.21.11.

Pearl Preview is intended to show a translucent preview of the thrower's own player model at the predicted ender-pearl teleport position. The preview should exist only while a pearl is in flight and retain the thrower's original skin colours.

## Current status

This repository is being built from an empty starting point. This first commit establishes the Fabric project and client entry point. Prediction and player-model rendering are separate implementation steps; this initial scaffold is not yet a playable release.

## Target
- Minecraft Java Edition 1.21.11
- Fabric Loader
- Java 21
- Official Mojang mappings

## Build
Open the project in IntelliJ IDEA (or another Gradle IDE), let Gradle import the project, then run `gradle build`. The remapped mod JAR will be in `build/libs/`.

## Planned behaviour
- Track each thrown ender pearl independently.
- Predict block impacts using Minecraft's own block collision shapes and raycasts.
- Account for current position and velocity, gravity, drag, and fluid/bubble-column effects where vanilla permits.
- Treat possible entity hits as uncertain rather than pretending they can be predicted reliably.
- Render a translucent copy of the thrower's current skin at the predicted destination.
- Remove the preview as soon as the pearl is no longer in flight.
