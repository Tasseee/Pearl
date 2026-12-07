# Pearl Preview

Client-side Fabric mod for Minecraft Java 1.21.11.

Pearl Preview displays a semi-transparent copy of the player who threw each nearby ender pearl at the predicted impact/teleport position. The preview uses that player's skin and model colours without applying a colour tint.

## Current implementation

- Tracks nearby ender pearls thrown by **you and other players** independently, as long as their player owner is available to the client.
- While you hold an ender pearl in either hand, previews the predicted throw from your current look direction without spawning or throwing a projectile.
- Searches within 128 blocks of the local player.
- Simulates each pearl from its current synchronized position and velocity, advancing one tick at a time with the ender pearl's air-flight gravity and drag estimate.
- Uses Minecraft's block-collider ray trace, so non-full-block collision shapes are considered.
- Checks possible entity intersections along the swept pearl path and ignores the thrower only while the pearl's simulated bounding box still overlaps them.
- Samples each path segment for fluids, portals and bubble columns. These cases are marked uncertain rather than shown as a guaranteed destination.
- Draws the predicted flight path. Possible entity/environment interceptions use a warning colour.
- Offers three destination display modes: the thrower's ghost player, an impact marker, or both.
- Displays an estimated countdown in seconds above each ghost, based on the simulated ticks remaining until the predicted impact.
- Smoothly interpolates ghost positions when consecutive predictions shift, reducing visual jitter.
- Includes an in-game settings screen, opened with `O` by default (the key can be changed under Controls).
- Lets you independently enable or disable your own pearl previews and other players' pearl previews.
- Plays a small portal-particle burst when a tracked pearl reaches a confirmed block impact.
- Measures how long your own or another tracked player's offhand stays without a totem, until a totem is seen in that slot again, then briefly displays the measured time beside their in-game name.
- Lets the countdown, trajectory, held-item preview, own/other pearl previews, arrival effect, totem refill timer and destination display mode be configured in-game or in `config/pearlpreview.properties`.
- Removes previews when the pearl is no longer tracked as active.

The path, countdown and destination are client-side estimates, not guarantees of the server's final teleport. Server corrections, moving entities, special blocks, fluids and environment changes can affect the result. The totem timer only measures visible offhand equipment changes; it cannot detect inventory actions the server does not synchronize to the client.

## Settings

The settings screen opens with `O` by default; change the key in Minecraft's Controls menu. Changes are saved automatically to `config/pearlpreview.properties`.

The file is created automatically on first launch:

```properties
countdown.enabled=true
trajectory.enabled=true
held-preview.enabled=true
preview.mode=ghost
own-pearls.enabled=true
other-pearls.enabled=true
arrival-effect.enabled=true
totem-refill.enabled=true
```

Set `held-preview.enabled` to `false` to disable the preview that appears while an ender pearl is in your hand.

Set `preview.mode` to:
- `ghost` — show the thrower's ghost at the predicted destination.
- `marker` — show the impact marker instead of the ghost.
- `both` — show the ghost and impact marker together.

Older config files are upgraded automatically and keep their existing countdown and trajectory settings.

## Target

- Minecraft Java Edition 1.21.11
- Fabric Loader 0.18.1 or newer
- Fabric API 0.141.7+1.21.11
- Java 21
- Official Mojang mappings

## Build

Run `gradle build` from the project root. The remapped mod JAR is expected in `build/libs/`.

The GitHub Actions workflow builds the mod on pushes and pull requests, then uploads the JAR as an artifact when the build succeeds. You can also start it manually from **Actions → Build → Run workflow** on this branch. An in-game test is still required to verify prediction and rendering behavior on a live server.


When a pearl may be intercepted by an entity or passes through an environment with special behavior, the destination preview and countdown are marked as approximate (`~`) instead of silently hiding the countdown. A simulation timeout still does not produce a destination ghost.


A completed totem refill result is shown for about three seconds; it measures the visible offhand slot transition, not private inventory actions.
