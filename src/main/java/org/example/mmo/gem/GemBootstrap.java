package org.example.mmo.gem;

import io.github.classgraph.ClassGraph;
import io.github.classgraph.ScanResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Touches every class in {@code org.example.mmo.gem.gems} so their static blocks run, registering
 * both the gem's GameItem (ItemRegistry) and its GemDefinition (GemRegistry). Mirrors PlayerMenuBootstrap.
 */
public final class GemBootstrap {

    private static final Logger LOG = LoggerFactory.getLogger(GemBootstrap.class);
    private static final String GEM_PACKAGE = "org.example.mmo.gem.gems";

    private GemBootstrap() {}

    public static void init() {
        try (ScanResult scan = new ClassGraph()
                .enableClassInfo()
                .acceptPackages(GEM_PACKAGE)
                .scan()) {
            scan.getAllClasses().forEach(info -> {
                try {
                    Class.forName(info.getName());
                } catch (ClassNotFoundException e) {
                    LOG.error("Failed to load gem class {}", info.getName(), e);
                }
            });
        }
        LOG.info("Registered {} gems", GemRegistry.all().size());
    }
}
