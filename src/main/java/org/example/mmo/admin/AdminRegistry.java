package org.example.mmo.admin;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minestom.server.command.CommandSender;
import net.minestom.server.command.ConsoleSender;
import net.minestom.server.command.builder.Command;
import net.minestom.server.entity.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Who may use dev commands and the admin panel. Read once at boot from {@code config/admins.json}:
 * <pre>{ "admins": ["069a79f4-44e9-4726-a5be-fca90e38aaf5", "SomePlayerName"] }</pre>
 * Entries are UUIDs or usernames (the server runs in online mode, so both identify a real account;
 * prefer UUIDs since names can change). The console is always admin.
 *
 * <p>A listed admin can drop their rights with {@code /admin off} to play as a normal player;
 * that suspension is in-memory and lasts until {@code /admin on} or a server restart.</p>
 */
public final class AdminRegistry {

    private static final Logger LOG = LoggerFactory.getLogger(AdminRegistry.class);
    private static final Path FILE = Path.of("config", "admins.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Set<UUID> uuids = Set.of();
    private static Set<String> names = Set.of();
    private static final Set<UUID> SUSPENDED = ConcurrentHashMap.newKeySet();

    private AdminRegistry() {}

    private static final class FileFormat {
        List<String> admins = new ArrayList<>();
    }

    public static void load() {
        FileFormat format = new FileFormat();
        if (Files.exists(FILE)) {
            try (Reader reader = Files.newBufferedReader(FILE)) {
                FileFormat read = GSON.fromJson(reader, FileFormat.class);
                if (read != null && read.admins != null) format = read;
            } catch (IOException | RuntimeException e) {
                LOG.error("Could not read {} - nobody is admin except the console", FILE, e);
            }
        } else {
            try {
                Files.createDirectories(FILE.getParent());
                try (Writer writer = Files.newBufferedWriter(FILE)) {
                    GSON.toJson(format, writer);
                }
                LOG.warn("Created empty {} - add your UUID or username to get admin rights", FILE);
            } catch (IOException e) {
                LOG.error("Could not create {}", FILE, e);
            }
        }

        uuids = format.admins.stream().map(AdminRegistry::parseUuid)
                .filter(u -> u != null).collect(Collectors.toUnmodifiableSet());
        names = format.admins.stream().filter(s -> parseUuid(s) == null)
                .map(s -> s.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
        LOG.info("Loaded {} admin entries", uuids.size() + names.size());
    }

    public static boolean isAdmin(CommandSender sender) {
        if (sender instanceof ConsoleSender) return true;
        return sender instanceof Player player && isAdmin(player);
    }

    public static boolean isAdmin(Player player) {
        return isListed(player) && !SUSPENDED.contains(player.getUuid());
    }

    /** Listed in {@code admins.json}, whether or not rights are currently suspended. */
    public static boolean isListed(Player player) {
        return uuids.contains(player.getUuid())
                || names.contains(player.getUsername().toLowerCase(Locale.ROOT));
    }

    public static void setSuspended(Player player, boolean suspended) {
        if (suspended) SUSPENDED.add(player.getUuid());
        else SUSPENDED.remove(player.getUuid());
    }

    /** Restricts a command to admins; it is also hidden from non-admins' tab completion. */
    public static <C extends Command> C adminOnly(C command) {
        command.setCondition((sender, commandString) -> isAdmin(sender));
        return command;
    }

    private static UUID parseUuid(String raw) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
