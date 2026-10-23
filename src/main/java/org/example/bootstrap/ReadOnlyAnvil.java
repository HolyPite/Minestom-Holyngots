package org.example.bootstrap;

import net.kyori.adventure.key.Key;
import net.minestom.server.instance.Chunk;
import net.minestom.server.instance.ChunkLoader;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.anvil.AnvilLoader;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Files;
import java.nio.file.Path;

/** Anvil loader for a hand-built map in {@code worlds/<name>} that never writes back (arena, dungeon build worlds). */
public final class ReadOnlyAnvil {

    private ReadOnlyAnvil() {}

    /** @return null when {@code worlds/<name>} has no region folder (legacy {@code region/} or 26.x {@code dimensions/} layout) */
    public static @Nullable ChunkLoader open(String name) {
        Path folder = Path.of("worlds", name);
        AnvilLoader anvil;
        if (Files.isDirectory(folder.resolve("region"))) {
            anvil = new AnvilLoader(folder);
        } else if (Files.isDirectory(folder.resolve("dimensions/minecraft/overworld/region"))) {
            anvil = new AnvilLoader(folder, Key.key("minecraft", "overworld"));
        } else {
            return null;
        }
        return new ChunkLoader() {
            @Override
            public Chunk loadChunk(Instance instance, int chunkX, int chunkZ) {
                return anvil.loadChunk(instance, chunkX, chunkZ);
            }

            @Override
            public void loadInstance(Instance instance) {
                anvil.loadInstance(instance);
            }

            @Override
            public void saveChunk(Chunk chunk) {
                // read-only: blocks broken in game come back on restart
            }

            @Override
            public void saveInstance(Instance instance) {
            }
        };
    }

    public static Path folder(String name) {
        return Path.of("worlds", name).toAbsolutePath();
    }
}
