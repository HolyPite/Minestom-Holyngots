package org.example.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * JSON config files under {@code config/}, reloadable at runtime ({@code /reloadconfig}).
 *
 * <p>Each file maps to a POJO whose field initialisers are the defaults: a missing file is created
 * from them, and keys missing from an existing file keep their default. A file that fails to parse
 * is left untouched and the previous values stay active.</p>
 *
 * <p>Files are parsed leniently ({@code //} comments allowed) and are <b>regenerated</b> from the POJO
 * after each successful load: values are kept, while key order and the {@link Comment} descriptions
 * follow the code. Use the {@code .json5} extension for commented files so editors accept comments.
 * A {@code foo.json5} that doesn't exist yet is migrated from a legacy {@code foo.json}.</p>
 */
public final class ConfigService {

    private static final Logger LOG = LoggerFactory.getLogger(ConfigService.class);
    private static final Path DIR = Path.of("config");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private record Entry<T>(String fileName, Class<T> type, Consumer<T> apply) {}

    private static final Map<String, Entry<?>> ENTRIES = new ConcurrentHashMap<>();

    private ConfigService() {}

    /** Registers a config file and loads it immediately. {@code apply} receives every successful (re)load. */
    public static <T> void register(String fileName, Class<T> type, Consumer<T> apply) {
        Entry<T> entry = new Entry<>(fileName, type, apply);
        ENTRIES.put(fileName, entry);
        String error = load(entry);
        if (error != null) LOG.error(error);
    }

    /** Reloads every registered file. Returns one error message per file that failed (empty = all good). */
    public static List<String> reloadAll() {
        List<String> errors = new ArrayList<>();
        for (Entry<?> entry : ENTRIES.values()) {
            String error = load(entry);
            if (error != null) {
                LOG.error(error);
                errors.add(error);
            }
        }
        return errors;
    }

    /**
     * Writes a registered file from its live POJO (for values changed in game, e.g. dungeon rooms).
     * @return null on success, else the error message
     */
    public static String save(String fileName, Object value) {
        try {
            Files.createDirectories(DIR);
            Files.writeString(DIR.resolve(fileName), CommentedJsonWriter.write(value, GSON));
            return null;
        } catch (IOException | RuntimeException | IllegalAccessException e) {
            LOG.error("Could not save {}", fileName, e);
            return fileName + " : " + e.getMessage();
        }
    }

    public static List<String> fileNames() {
        return ENTRIES.keySet().stream().sorted().toList();
    }

    private static <T> String load(Entry<T> entry) {
        Path file = DIR.resolve(entry.fileName());
        try {
            T defaults = newInstance(entry.type());
            T value;
            Path legacy = legacyJson(file);
            if (!Files.exists(file) && legacy != null && Files.exists(legacy)) {
                Files.move(legacy, file);
                LOG.info("Migrated {} to {}", legacy, file);
            }
            if (Files.exists(file)) {
                String raw = Files.readString(file);
                JsonElement fromFile = JsonParser.parseString(raw);
                value = GSON.fromJson(fromFile, entry.type());
                if (value == null) value = defaults;
                String regenerated = CommentedJsonWriter.write(value, GSON);
                if (!regenerated.equals(raw)) Files.writeString(file, regenerated);
            } else {
                value = defaults;
                Files.createDirectories(DIR);
                Files.writeString(file, CommentedJsonWriter.write(value, GSON));
                LOG.info("Created {} with default values", file);
            }
            entry.apply().accept(value);
            return null;
        } catch (IOException | RuntimeException | ReflectiveOperationException e) {
            return entry.fileName() + " : " + e.getMessage();
        }
    }

    private static Path legacyJson(Path file) {
        String name = file.getFileName().toString();
        if (!name.endsWith(".json5")) return null;
        return file.resolveSibling(name.substring(0, name.length() - 1));
    }

    private static <T> T newInstance(Class<T> type) throws ReflectiveOperationException {
        Constructor<T> constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        return constructor.newInstance();
    }
}
