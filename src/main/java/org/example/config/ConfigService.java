package org.example.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * JSON config files under {@code config/}, reloadable at runtime ({@code /reloadconfig}).
 *
 * <p>Each registered path maps to a POJO whose field initialisers are the defaults: a missing file is created
 * from them, and keys missing from an existing file keep their default. A file that fails to parse is left
 * untouched and the previous values stay active.</p>
 *
 * <p>A path ending in {@code .json5} is one file. A path without extension is a <b>folder</b>: the POJO is split
 * into files by its fields — {@link ConfigFile} names the file of a field ({@code general.json5} by default),
 * {@link ConfigFolder} stores a map one entry per file. The game still sees one POJO.</p>
 *
 * <p>Files are parsed leniently ({@code //} comments allowed) and are <b>regenerated</b> from the POJO after each
 * successful load: values are kept, while key order and the {@link Comment} descriptions follow the code.
 * A missing {@code foo.json5} is migrated from a legacy {@code foo.json}; a missing folder {@code foo/} is
 * migrated from a legacy single file {@code foo.json5}, which is then moved to {@code config/ancien/}.</p>
 */
public final class ConfigService {

    private static final Logger LOG = LoggerFactory.getLogger(ConfigService.class);
    private static final Path DIR = Path.of("config");
    private static final Path OLD = DIR.resolve("ancien");
    private static final String EXT = ".json5";
    private static final String GENERAL = "general";
    private static final String REMINDER = """
            Modifie, sauvegarde, puis /reloadconfig.
            Ce fichier est régénéré au chargement : garde les valeurs, mais tes propres commentaires seront écrasés.""";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private record Entry<T>(String path, Class<T> type, Consumer<T> apply) {}

    private static final Map<String, Entry<?>> ENTRIES = new ConcurrentHashMap<>();

    private ConfigService() {}

    /**
     * Registers a config and loads it immediately. {@code apply} receives every successful (re)load.
     * @param path {@code "groupe.json5"} for one file, {@code "donjons"} for a folder (see the class doc)
     */
    public static <T> void register(String path, Class<T> type, Consumer<T> apply) {
        Entry<T> entry = new Entry<>(path, type, apply);
        ENTRIES.put(path, entry);
        String error = load(entry);
        if (error != null) LOG.error(error);
    }

    /** Reloads every registered config. Returns one error message per config that failed (empty = all good). */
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
     * Writes a registered config from its live POJO (for values changed in game, e.g. dungeon rooms).
     * @return null on success, else the error message
     */
    public static String save(String path, Object value) {
        try {
            if (isFolder(path)) writeFolder(DIR.resolve(path), value);
            else writeIfChanged(DIR.resolve(path), CommentedJsonWriter.write(value, GSON));
            return null;
        } catch (IOException | RuntimeException | IllegalAccessException e) {
            LOG.error("Could not save {}", path, e);
            return path + " : " + e.getMessage();
        }
    }

    public static List<String> fileNames() {
        return ENTRIES.keySet().stream().map(p -> isFolder(p) ? p + "/" : p).sorted().toList();
    }

    private static boolean isFolder(String path) {
        return !path.endsWith(EXT) && !path.endsWith(".json");
    }

    private static <T> String load(Entry<T> entry) {
        try {
            T value = isFolder(entry.path()) ? loadFolder(entry) : loadFile(entry);
            entry.apply().accept(value);
            return null;
        } catch (IOException | RuntimeException | ReflectiveOperationException e) {
            return entry.path() + " : " + e.getMessage();
        }
    }

    // ------------------------------------------------------------------------------------------ one file

    private static <T> T loadFile(Entry<T> entry) throws IOException, ReflectiveOperationException {
        Path file = DIR.resolve(entry.path());
        Path legacy = legacyJson(file);
        if (!Files.exists(file) && legacy != null && Files.exists(legacy)) {
            Files.move(legacy, file);
            LOG.info("Migrated {} to {}", legacy, file);
        }
        if (!Files.exists(file)) {
            T defaults = newInstance(entry.type());
            writeIfChanged(file, CommentedJsonWriter.write(defaults, GSON));
            LOG.info("Created {} with default values", file);
            return defaults;
        }
        String raw = Files.readString(file);
        T value = GSON.fromJson(JsonParser.parseString(raw), entry.type());
        if (value == null) value = newInstance(entry.type());
        String regenerated = CommentedJsonWriter.write(value, GSON);
        if (!regenerated.equals(raw)) Files.writeString(file, regenerated);
        return value;
    }

    private static Path legacyJson(Path file) {
        String name = file.getFileName().toString();
        if (!name.endsWith(EXT)) return null;
        return file.resolveSibling(name.substring(0, name.length() - 1));
    }

    // ------------------------------------------------------------------------------------------ folder

    /** The files of a folder config: file name → its fields, and the map fields stored one entry per file. */
    private record Layout(Map<String, List<Field>> files, List<Field> folders) {}

    private static Layout layout(Class<?> type) {
        Map<String, List<Field>> files = new LinkedHashMap<>();
        List<Field> folders = new ArrayList<>();
        for (Field f : CommentedJsonWriter.dataFields(type)) {
            f.setAccessible(true);
            if (f.isAnnotationPresent(ConfigFolder.class)) {
                folders.add(f);
                continue;
            }
            ConfigFile file = f.getAnnotation(ConfigFile.class);
            files.computeIfAbsent(file != null ? file.value() : GENERAL, k -> new ArrayList<>()).add(f);
        }
        return new Layout(files, folders);
    }

    /** A file holding one object (or map) field contains it directly, without the field name around it. */
    private static boolean unwrapped(List<Field> fields) {
        if (fields.size() != 1) return false;
        Class<?> t = fields.getFirst().getType();
        if (Map.class.isAssignableFrom(t)) return true;
        return !(t.isPrimitive() || t.isEnum() || t.isArray() || Number.class.isAssignableFrom(t)
                || CharSequence.class.isAssignableFrom(t) || t == Boolean.class || Collection.class.isAssignableFrom(t));
    }

    private static <T> T loadFolder(Entry<T> entry) throws IOException, ReflectiveOperationException, IllegalAccessException {
        Path dir = DIR.resolve(entry.path());
        Path legacy = DIR.resolve(entry.path() + EXT);
        boolean migrate = !Files.isDirectory(dir) && Files.exists(legacy);
        Layout layout = layout(entry.type());
        JsonObject merged = migrate ? JsonParser.parseString(Files.readString(legacy)).getAsJsonObject() : readFolder(dir, layout);
        T value = GSON.fromJson(merged, entry.type());
        if (value == null) value = newInstance(entry.type());
        boolean created = !Files.isDirectory(dir);
        writeFolder(dir, value);
        if (migrate) {
            Files.createDirectories(OLD);
            Files.move(legacy, OLD.resolve(legacy.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            LOG.info("Migrated {} into {}/ (old file kept in {})", legacy, dir, OLD);
        } else if (created) {
            LOG.info("Created {}/ with default values", dir);
        }
        return value;
    }

    private static JsonObject readFolder(Path dir, Layout layout) throws IOException {
        JsonObject out = new JsonObject();
        for (Map.Entry<String, List<Field>> part : layout.files().entrySet()) {
            Path file = dir.resolve(part.getKey() + EXT);
            if (!Files.exists(file)) continue;
            JsonElement element = JsonParser.parseString(Files.readString(file));
            if (unwrapped(part.getValue())) {
                out.add(part.getValue().getFirst().getName(), element);
            } else if (element.isJsonObject()) {
                for (Field f : part.getValue()) {
                    JsonElement v = element.getAsJsonObject().get(f.getName());
                    if (v != null) out.add(f.getName(), v);
                }
            }
        }
        for (Field f : layout.folders()) {
            Path sub = dir.resolve(f.getAnnotation(ConfigFolder.class).value());
            if (Files.isDirectory(sub)) out.add(f.getName(), readTree(sub, f.getAnnotation(ConfigFolder.class).depth()));
        }
        return out;
    }

    private static JsonObject readTree(Path dir, int depth) throws IOException {
        JsonObject out = new JsonObject();
        List<Path> children;
        try (Stream<Path> list = Files.list(dir)) {
            children = list.sorted().toList();
        }
        for (Path p : children) {
            String name = p.getFileName().toString();
            if (depth > 1 && Files.isDirectory(p)) {
                out.add(name, readTree(p, depth - 1));
            } else if (depth == 1 && name.endsWith(EXT) && Files.isRegularFile(p)) {
                out.add(name.substring(0, name.length() - EXT.length()), JsonParser.parseString(Files.readString(p)));
            }
        }
        return out;
    }

    private static void writeFolder(Path dir, Object value) throws IOException, IllegalAccessException {
        Layout layout = layout(value.getClass());
        Comment classComment = value.getClass().getAnnotation(Comment.class);
        for (Map.Entry<String, List<Field>> part : layout.files().entrySet()) {
            List<Field> fields = part.getValue();
            String content;
            if (unwrapped(fields)) {
                Object v = fields.getFirst().get(value);
                if (v == null) continue;
                content = CommentedJsonWriter.writeValue(v, GSON, header(fields.getFirst().getAnnotation(Comment.class)));
            } else {
                String header = part.getKey().equals(GENERAL) && classComment != null ? classComment.value() : REMINDER;
                content = CommentedJsonWriter.writeFields(value, fields, GSON, header);
            }
            writeIfChanged(dir.resolve(part.getKey() + EXT), content);
        }
        for (Field f : layout.folders()) {
            ConfigFolder folder = f.getAnnotation(ConfigFolder.class);
            Object map = f.get(value);
            if (map instanceof Map<?, ?> m) writeTree(dir.resolve(folder.value()), m, folder.depth(), header(f.getAnnotation(Comment.class)));
        }
    }

    private static void writeTree(Path dir, Map<?, ?> map, int depth, String header) throws IOException, IllegalAccessException {
        Files.createDirectories(dir);
        for (Map.Entry<?, ?> e : map.entrySet()) {
            String key = String.valueOf(e.getKey());
            if (depth > 1 && e.getValue() instanceof Map<?, ?> inner) {
                writeTree(dir.resolve(key), inner, depth - 1, header);
            } else if (e.getValue() != null) {
                writeIfChanged(dir.resolve(key + EXT), CommentedJsonWriter.writeValue(e.getValue(), GSON, header));
            }
        }
    }

    private static String header(Comment comment) {
        return comment == null ? REMINDER : comment.value() + "\n" + REMINDER;
    }

    private static void writeIfChanged(Path file, String content) throws IOException {
        if (Files.exists(file) && Files.readString(file).equals(content)) return;
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private static <T> T newInstance(Class<T> type) throws ReflectiveOperationException {
        Constructor<T> constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        return constructor.newInstance();
    }
}
