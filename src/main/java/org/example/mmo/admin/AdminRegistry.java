package org.example.mmo.admin;

import net.minestom.server.command.CommandSender;
import net.minestom.server.command.ConsoleSender;
import net.minestom.server.command.builder.Command;
import net.minestom.server.entity.Player;
import org.example.config.Comment;
import org.example.config.ConfigService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Who may use dev commands and the admin panel. Read from {@code config/admins.json5} at boot and on {@code /reloadconfig}:
 * <pre>{ "admins": ["069a79f4-44e9-4726-a5be-fca90e38aaf5", "SomePlayerName"] }</pre>
 * Entries are UUIDs or usernames (the server runs in online mode, so both identify a real account;
 * prefer UUIDs since names can change). The console is always admin.
 *
 * <p>A listed admin can drop their rights with {@code /admin off} to play as a normal player;
 * that suspension is in-memory and lasts until {@code /admin on} or a server restart.</p>
 */
public final class AdminRegistry {

    private static final Logger LOG = LoggerFactory.getLogger(AdminRegistry.class);

    private static Set<UUID> uuids = Set.of();
    private static Set<String> names = Set.of();
    private static final Set<UUID> SUSPENDED = ConcurrentHashMap.newKeySet();

    private AdminRegistry() {}

    @Comment("Admins du serveur. Recharger avec /reloadconfig.")
    private static final class FileFormat {
        @Comment("UUID (recommandé : survit à un changement de pseudo) ou pseudo Minecraft.")
        List<String> admins = new ArrayList<>();
    }

    /** Registers {@code config/admins.json5} with {@link ConfigService} (loaded now, reloaded by {@code /reloadconfig}). */
    public static void load() {
        ConfigService.register("admins.json5", FileFormat.class, AdminRegistry::apply);
    }

    private static void apply(FileFormat format) {
        List<String> entries = format.admins == null ? List.of() : format.admins;
        uuids = entries.stream().map(AdminRegistry::parseUuid)
                .filter(u -> u != null).collect(Collectors.toUnmodifiableSet());
        names = entries.stream().filter(s -> parseUuid(s) == null)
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

    /** Listed in {@code admins.json5}, whether or not rights are currently suspended. */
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
