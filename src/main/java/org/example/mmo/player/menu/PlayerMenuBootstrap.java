package org.example.mmo.player.menu;

import io.github.classgraph.ClassGraph;
import io.github.classgraph.ScanResult;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.trait.PlayerEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PlayerMenuBootstrap {

    private static final Logger LOG = LoggerFactory.getLogger(PlayerMenuBootstrap.class);

    private PlayerMenuBootstrap() {}

    public static void init(EventNode<Event> gameNode, EventNode<PlayerEvent> playerNode) {
        scanEntries();
        PlayerMenuService.registerRecipes();
        PlayerMenuService.init(gameNode, playerNode);
    }

    private static void scanEntries() {
        try (ScanResult scan = new ClassGraph()
                .enableClassInfo()
                .acceptPackages("org.example.mmo.player.menu.entries")
                .scan()) {
            scan.getAllClasses().forEach(info -> {
                try {
                    Class.forName(info.getName());
                } catch (ClassNotFoundException e) {
                    LOG.error("Failed to load menu entry class {}", info.getName(), e);
                }
            });
        }
    }
}
