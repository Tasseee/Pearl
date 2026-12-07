package dev.tasseee.pearlpreview;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PearlPreview implements ModInitializer {
    public static final String MOD_ID = "pearlpreview";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Pearl Preview loaded.");
    }
}
