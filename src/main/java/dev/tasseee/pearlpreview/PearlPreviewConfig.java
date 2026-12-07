package dev.tasseee.pearlpreview;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Small client-side settings file for Pearl Preview.
 */
public final class PearlPreviewConfig {
    private static final Path CONFIG_FILE =
            FabricLoader.getInstance().getConfigDir().resolve("pearlpreview.properties");

    private static boolean countdownEnabled = true;

    private PearlPreviewConfig() {
    }

    public static void load() {
        Properties properties = new Properties();

        try {
            Files.createDirectories(CONFIG_FILE.getParent());

            if (Files.notExists(CONFIG_FILE)) {
                properties.setProperty("countdown.enabled", "true");
                try (Writer writer = Files.newBufferedWriter(
                        CONFIG_FILE,
                        StandardCharsets.UTF_8
                )) {
                    properties.store(writer, "Pearl Preview client settings");
                }
            } else {
                try (Reader reader = Files.newBufferedReader(
                        CONFIG_FILE,
                        StandardCharsets.UTF_8
                )) {
                    properties.load(reader);
                }
            }

            countdownEnabled = Boolean.parseBoolean(
                    properties.getProperty("countdown.enabled", "true")
            );
        } catch (IOException exception) {
            countdownEnabled = true;
            PearlPreview.LOGGER.warn(
                    "Could not read Pearl Preview settings; using defaults.",
                    exception
            );
        }
    }

    public static boolean isCountdownEnabled() {
        return countdownEnabled;
    }
}
