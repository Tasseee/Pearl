package dev.tasseee.pearlpreview;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Small client-side settings file for Pearl Preview.
 */
public final class PearlPreviewConfig {
    private static final Path CONFIG_FILE =
            FabricLoader.getInstance().getConfigDir().resolve("pearlpreview.properties");

    private static boolean countdownEnabled = true;
    private static boolean trajectoryEnabled = true;
    private static boolean heldPreviewEnabled = true;
    private static PreviewMode previewMode = PreviewMode.GHOST;

    private PearlPreviewConfig() {
    }

    public static void load() {
        Properties properties = new Properties();

        try {
            Files.createDirectories(CONFIG_FILE.getParent());

            if (Files.notExists(CONFIG_FILE)) {
                properties.setProperty("countdown.enabled", "true");
                properties.setProperty("trajectory.enabled", "true");
                properties.setProperty("held-preview.enabled", "true");
                properties.setProperty("preview.mode", "ghost");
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

                // Add new settings to older config files without
                // overwriting any of the user's existing preferences.
                boolean needsSave = false;
                if (!properties.containsKey("preview.mode")) {
                    properties.setProperty("preview.mode", "ghost");
                    needsSave = true;
                }
                if (!properties.containsKey("held-preview.enabled")) {
                    properties.setProperty("held-preview.enabled", "true");
                    needsSave = true;
                }
                if (needsSave) {
                    try (Writer writer = Files.newBufferedWriter(
                            CONFIG_FILE,
                            StandardCharsets.UTF_8
                    )) {
                        properties.store(writer, "Pearl Preview client settings");
                    }
                }
            }

            countdownEnabled = Boolean.parseBoolean(
                    properties.getProperty("countdown.enabled", "true")
            );
            trajectoryEnabled = Boolean.parseBoolean(
                    properties.getProperty("trajectory.enabled", "true")
            );
            heldPreviewEnabled = Boolean.parseBoolean(
                    properties.getProperty("held-preview.enabled", "true")
            );
            previewMode = switch (properties.getProperty("preview.mode", "ghost")
                    .trim().toLowerCase(Locale.ROOT)) {
                case "marker" -> PreviewMode.MARKER;
                case "both" -> PreviewMode.BOTH;
                default -> PreviewMode.GHOST;
            };
        } catch (IOException exception) {
            countdownEnabled = true;
            trajectoryEnabled = true;
            heldPreviewEnabled = true;
            previewMode = PreviewMode.GHOST;
            PearlPreview.LOGGER.warn(
                    "Could not read Pearl Preview settings; using defaults.",
                    exception
            );
        }
    }

    public static boolean isCountdownEnabled() {
        return countdownEnabled;
    }

    public static boolean isTrajectoryEnabled() {
        return trajectoryEnabled;
    }

    public static boolean isHeldPreviewEnabled() {
        return heldPreviewEnabled;
    }

    public static boolean isGhostEnabled() {
        return previewMode != PreviewMode.MARKER;
    }

    public static boolean isMarkerEnabled() {
        return previewMode != PreviewMode.GHOST;
    }

    private enum PreviewMode {
        GHOST,
        MARKER,
        BOTH
    }
}
