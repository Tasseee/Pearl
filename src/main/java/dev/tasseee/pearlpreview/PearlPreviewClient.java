package dev.tasseee.pearlpreview;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class PearlPreviewClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Client-only tracking keeps this mod usable without server installation.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Pearl prediction and player-model rendering are the next step.
        });

        PearlPreview.LOGGER.info("Pearl Preview client initialized.");
    }
}
