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
 * Client-side settings for Pearl Preview.
 */
public final class PearlPreviewConfig {
    private static final Path CONFIG_FILE =
            FabricLoader.getInstance().getConfigDir().resolve("pearlpreview.properties");

    private static boolean countdownEnabled = true;
    private static boolean trajectoryEnabled = true;
    private static boolean heldPreviewEnabled = true;
    private static boolean ownPearlsEnabled = true;
    private static boolean otherPearlsEnabled = true;
    private static boolean arrivalEffectEnabled = true;
    private static boolean totemRefillEnabled = true;
    private static PreviewMode previewMode = PreviewMode.GHOST;

    private PearlPreviewConfig() {
    }

    public static void load() {
        Properties properties = new Properties();

        try {
            Files.createDirectories(CONFIG_FILE.getParent());
            if (Files.exists(CONFIG_FILE)) {
                try (Reader reader = Files.newBufferedReader(CONFIG_FILE, StandardCharsets.UTF_8)) {
                    properties.load(reader);
                }
            }

            boolean changed = putDefault(properties, "countdown.enabled", "true");
            changed |= putDefault(properties, "trajectory.enabled", "true");
            changed |= putDefault(properties, "held-preview.enabled", "true");
            changed |= putDefault(properties, "preview.mode", "ghost");
            changed |= putDefault(properties, "own-pearls.enabled", "true");
            changed |= putDefault(properties, "other-pearls.enabled", "true");
            changed |= putDefault(properties, "arrival-effect.enabled", "true");
            changed |= putDefault(properties, "totem-refill.enabled", "true");

            countdownEnabled = Boolean.parseBoolean(properties.getProperty("countdown.enabled"));
            trajectoryEnabled = Boolean.parseBoolean(properties.getProperty("trajectory.enabled"));
            heldPreviewEnabled = Boolean.parseBoolean(properties.getProperty("held-preview.enabled"));
            ownPearlsEnabled = Boolean.parseBoolean(properties.getProperty("own-pearls.enabled"));
            otherPearlsEnabled = Boolean.parseBoolean(properties.getProperty("other-pearls.enabled"));
            arrivalEffectEnabled = Boolean.parseBoolean(properties.getProperty("arrival-effect.enabled"));
            totemRefillEnabled = Boolean.parseBoolean(properties.getProperty("totem-refill.enabled"));
            previewMode = parseMode(properties.getProperty("preview.mode"));

            if (changed || !Files.exists(CONFIG_FILE)) {
                write(properties);
            }
        } catch (IOException exception) {
            PearlPreview.LOGGER.warn("Could not read Pearl Preview settings; using defaults.", exception);
        }
    }

    private static boolean putDefault(Properties properties, String key, String value) {
        if (properties.containsKey(key)) {
            return false;
        }
        properties.setProperty(key, value);
        return true;
    }

    private static PreviewMode parseMode(String value) {
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "marker" -> PreviewMode.MARKER;
            case "both" -> PreviewMode.BOTH;
            default -> PreviewMode.GHOST;
        };
    }

    private static void save() {
        Properties properties = new Properties();
        try {
            if (Files.exists(CONFIG_FILE)) {
                try (Reader reader = Files.newBufferedReader(CONFIG_FILE, StandardCharsets.UTF_8)) {
                    properties.load(reader);
                }
            }

            properties.setProperty("countdown.enabled", Boolean.toString(countdownEnabled));
            properties.setProperty("trajectory.enabled", Boolean.toString(trajectoryEnabled));
            properties.setProperty("held-preview.enabled", Boolean.toString(heldPreviewEnabled));
            properties.setProperty("preview.mode", previewMode.name().toLowerCase(Locale.ROOT));
            properties.setProperty("own-pearls.enabled", Boolean.toString(ownPearlsEnabled));
            properties.setProperty("other-pearls.enabled", Boolean.toString(otherPearlsEnabled));
            properties.setProperty("arrival-effect.enabled", Boolean.toString(arrivalEffectEnabled));
            properties.setProperty("totem-refill.enabled", Boolean.toString(totemRefillEnabled));
            write(properties);
        } catch (IOException exception) {
            PearlPreview.LOGGER.warn("Could not save Pearl Preview settings.", exception);
        }
    }

    private static void write(Properties properties) throws IOException {
        Files.createDirectories(CONFIG_FILE.getParent());
        try (Writer writer = Files.newBufferedWriter(CONFIG_FILE, StandardCharsets.UTF_8)) {
            properties.store(writer, "Pearl Preview client settings");
        }
    }

    public static boolean isCountdownEnabled() {
        return countdownEnabled;
    }

    public static void setCountdownEnabled(boolean enabled) {
        countdownEnabled = enabled;
        save();
    }

    public static boolean isTrajectoryEnabled() {
        return trajectoryEnabled;
    }

    public static void setTrajectoryEnabled(boolean enabled) {
        trajectoryEnabled = enabled;
        save();
    }

    public static boolean isHeldPreviewEnabled() {
        return heldPreviewEnabled;
    }

    public static void setHeldPreviewEnabled(boolean enabled) {
        heldPreviewEnabled = enabled;
        save();
    }

    public static boolean isOwnPearlsEnabled() {
        return ownPearlsEnabled;
    }

    public static void setOwnPearlsEnabled(boolean enabled) {
        ownPearlsEnabled = enabled;
        save();
    }

    public static boolean isOtherPearlsEnabled() {
        return otherPearlsEnabled;
    }

    public static void setOtherPearlsEnabled(boolean enabled) {
        otherPearlsEnabled = enabled;
        save();
    }

    public static boolean isArrivalEffectEnabled() {
        return arrivalEffectEnabled;
    }

    public static void setArrivalEffectEnabled(boolean enabled) {
        arrivalEffectEnabled = enabled;
        save();
    }

    public static boolean isTotemRefillEnabled() {
        return totemRefillEnabled;
    }

    public static void setTotemRefillEnabled(boolean enabled) {
        totemRefillEnabled = enabled;
        save();
    }

    public static boolean isGhostEnabled() {
        return previewMode != PreviewMode.MARKER;
    }

    public static boolean isMarkerEnabled() {
        return previewMode != PreviewMode.GHOST;
    }

    public static String getPreviewModeKey() {
        return previewMode.name().toLowerCase(Locale.ROOT);
    }

    public static void cyclePreviewMode() {
        previewMode = switch (previewMode) {
            case GHOST -> PreviewMode.MARKER;
            case MARKER -> PreviewMode.BOTH;
            case BOTH -> PreviewMode.GHOST;
        };
        save();
    }

    private enum PreviewMode {
        GHOST,
        MARKER,
        BOTH
    }
}
