package org.example.mmo.dungeon;

import net.minestom.server.coordinate.Vec;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import org.example.mmo.dungeon.DungeonTuning.Box;
import org.example.mmo.dungeon.DungeonTuning.Room;
import org.example.mmo.dungeon.DungeonTuning.RoomType;
import org.example.mmo.dungeon.RoomScan.Facing;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * A declared room ready for the generator: its blocks and its well-placed doors, in coordinates relative
 * to the room's minimum corner (outer layer excluded). Misplaced Jigsaws are left out.
 */
record RoomTemplate(String name, RoomType type, RoomSnapshot snapshot, List<Door> doors, List<Marker> markers) {

    /** A marker sign, relative to the room's minimum corner. */
    record Marker(Vec pos, MarkerSpec spec, List<String> warnings, String facing) {}

    /** @param pos relative to the room's minimum corner */
    record Door(Vec pos, Facing facing, String label) {
        boolean fits(Door other) {
            return other.facing == facing.opposite()
                    && (label.isEmpty() || other.label.isEmpty() || label.equals(other.label));
        }
    }

    int sizeX() { return snapshot.sizeX(); }

    int sizeY() { return snapshot.sizeY(); }

    int sizeZ() { return snapshot.sizeZ(); }

    /** Solid in the copy: a wall or floor block, as opposed to an opening. */
    boolean solidAt(int x, int y, int z) {
        if (x < 0 || y < 0 || z < 0 || x >= sizeX() || y >= sizeY() || z >= sizeZ()) return true;
        Block b = snapshot.get(x, y, z);
        return b.solid() || b.liquid();
    }

    static CompletableFuture<RoomTemplate> load(Instance build, Room room, Block wall) {
        Box box = room.inner();
        return RoomSnapshot.capture(build, room.name, box, wall).thenCombine(RoomScan.scan(build, box), (snap, scan) -> {
            List<Door> doors = scan.doors().stream().filter(RoomScan.Door::valid)
                    .map(d -> new Door(d.pos().sub(box.minX(), box.minY(), box.minZ()), d.facing(), d.label()))
                    .toList();
            List<Marker> markers = new java.util.ArrayList<>();
            for (RoomScan.Marker m : scan.markers()) {
                MarkerSpec.Parsed parsed = MarkerSpec.parse(m.lines());
                if (parsed == null) continue;
                markers.add(new Marker(m.pos().sub(box.minX(), box.minY(), box.minZ()), parsed.spec(), parsed.warnings(), m.facing()));
            }
            return new RoomTemplate(room.name, room.type, snap, doors, List.copyOf(markers));
        });
    }
}
