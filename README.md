# Pearl Preview

Client-side Fabric mod for Minecraft Java 1.21.11.

Pearl Preview displays a semi-transparent copy of the player who threw each nearby ender pearl at the predicted impact/teleport position. The preview uses that player's skin and model colours without applying a colour tint.

## Current implementation

- Tracks each nearby ender pearl independently, including pearls thrown by other players.
- Simulates the pearl's current velocity with vanilla gravity and drag.
- Uses Minecraft's block-collider ray trace, so non-full-block collision shapes are considered.
- Marks possible entity hits, fluids, bubble columns and portal interactions as uncertain; uncertain predictions are not drawn.
- Builds a separate player render state for every pearl and draws it with a translucent skin render type.
- Removes the preview when the pearl is no longer tracked as active.

The prediction is a client-side estimate, not a guarantee of the server's final teleport. Server corrections, moving entities, special blocks and environment changes can affect the result.

## Target

- Minecraft Java Edition 1.21.11
- Fabric Loader 0.18.1 or newer
- Fabric API 0.141.7+1.21.11
- Java 21
- Official Mojang mappings

## Build

Run `gradle build` from the project root. The remapped mod JAR is expected in `build/libs/`.

A successful build and in-game test have **not yet been confirmed**. Do not treat this repository state as a tested release. The GitHub Actions workflow is configured to build the project and upload the JAR as an artifact when the workflow runs successfully.
