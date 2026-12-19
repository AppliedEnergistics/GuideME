package guideme.fabric;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The client configuration of GuideME on Fabric. NeoForge's ModConfigSpec is not available, so this reads and writes
 * the same file (config/guideme.toml) with the same sections, keys and defaults. Only boolean values are needed.
 */
public final class FabricClientConfig {
    private static final Logger LOG = LoggerFactory.getLogger(FabricClientConfig.class);

    public final BooleanValue ignoreTranslatedGuides;
    public final BooleanValue hideMissingRecipeErrors;
    public final BooleanValue adaptiveScaling;
    public final BooleanValue fullWidthLayout;
    public final BooleanValue showDebugGuiOverlays;

    private final Path file;
    private final List<BooleanValue> values = new ArrayList<>();

    public FabricClientConfig(Path file) {
        this.file = file;
        ignoreTranslatedGuides = define("guides", "ignoreTranslatedGuides", false,
                "Never load translated guide pages for your current language.");
        hideMissingRecipeErrors = define("guides", "hideMissingRecipeErrors", false,
                "Never show errors in guides when recipes can't be found (i.e. because they were hidden by a datapack).");
        adaptiveScaling = define("gui", "adaptiveScaling", true,
                "Adapt GUI scaling for the Guide screen to fix Minecraft font issues at GUI scale 1 and 3.");
        fullWidthLayout = define("gui", "fullWidthLayout", true,
                "Use the full width of the screen for the guide when it is opened.");
        showDebugGuiOverlays = define("debug", "showDebugGuiOverlays", false,
                "Show debugging overlays in GUI on mouse-over.");
        load();
    }

    private BooleanValue define(String section, String key, boolean defaultValue, String comment) {
        var value = new BooleanValue(section, key, defaultValue, comment);
        values.add(value);
        return value;
    }

    private void load() {
        if (!Files.isRegularFile(file)) {
            save();
            return;
        }
        try {
            String section = "";
            for (var raw : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                var line = raw.strip();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                if (line.startsWith("[") && line.endsWith("]")) {
                    section = line.substring(1, line.length() - 1).strip();
                    continue;
                }
                var eq = line.indexOf('=');
                if (eq < 0) {
                    continue;
                }
                var key = line.substring(0, eq).strip();
                var text = line.substring(eq + 1).strip();
                var comment = text.indexOf('#');
                if (comment >= 0) {
                    text = text.substring(0, comment).strip();
                }
                for (var value : values) {
                    if (value.section.equals(section) && value.key.equals(key)) {
                        switch (text.toLowerCase(Locale.ROOT)) {
                            case "true" -> value.value = true;
                            case "false" -> value.value = false;
                            default -> LOG.warn("{}: {}.{} is not a boolean: {}", file, section, key, text);
                        }
                    }
                }
            }
        } catch (IOException e) {
            LOG.error("Failed to read {}", file, e);
        }
    }

    public void save() {
        Map<String, List<BooleanValue>> bySection = new LinkedHashMap<>();
        for (var value : values) {
            bySection.computeIfAbsent(value.section, s -> new ArrayList<>()).add(value);
        }
        var out = new StringBuilder();
        for (var entry : bySection.entrySet()) {
            if (!out.isEmpty()) {
                out.append('\n');
            }
            out.append('[').append(entry.getKey()).append("]\n");
            for (var value : entry.getValue()) {
                out.append("\t#").append(value.comment).append('\n');
                out.append('\t').append(value.key).append(" = ").append(value.value).append('\n');
            }
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, out.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.error("Failed to write {}", file, e);
        }
    }

    public static final class BooleanValue {
        private final String section;
        private final String key;
        private final String comment;
        private boolean value;

        private BooleanValue(String section, String key, boolean defaultValue, String comment) {
            this.section = section;
            this.key = key;
            this.value = defaultValue;
            this.comment = comment;
        }

        public boolean getAsBoolean() {
            return value;
        }

        public void set(boolean value) {
            this.value = value;
        }
    }
}
