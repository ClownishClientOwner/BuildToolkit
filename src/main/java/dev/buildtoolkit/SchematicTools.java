package dev.buildtoolkit;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/** Pure schematic utilities shared by preview, material planning, and placement code. */
public final class SchematicTools {
    private SchematicTools() {}

    public enum Mirror { NONE, X, Z }

    public record Transform(int quarterTurns, Mirror mirror) {
        public Transform {
            quarterTurns = Math.floorMod(quarterTurns, 4);
            if (mirror == null) mirror = Mirror.NONE;
        }

        public Position apply(int x, int y, int z, int sizeX, int sizeZ) {
            int mx = mirror == Mirror.X ? sizeX - 1 - x : x;
            int mz = mirror == Mirror.Z ? sizeZ - 1 - z : z;
            return switch (quarterTurns) {
                case 1 -> new Position(sizeZ - 1 - mz, y, mx);
                case 2 -> new Position(sizeX - 1 - mx, y, sizeZ - 1 - mz);
                case 3 -> new Position(mz, y, sizeX - 1 - mx);
                default -> new Position(mx, y, mz);
            };
        }

        public int outputSizeX(int sizeX, int sizeZ) {
            return (quarterTurns & 1) == 0 ? sizeX : sizeZ;
        }

        public int outputSizeZ(int sizeX, int sizeZ) {
            return (quarterTurns & 1) == 0 ? sizeZ : sizeX;
        }
    }

    public record Position(int x, int y, int z) {}

    /** Counts required block states across every region, including air entries. */
    public static Map<String, Long> countMaterials(LitematicReader.SchematicData schematic) {
        Map<String, Long> counts = new TreeMap<>();
        for (LitematicReader.RegionData region : schematic.regions()) {
            int[] indices = region.blockStateIndices();
            var palette = region.palette();
            for (int index : indices) {
                String block = palette.get(index).name();
                counts.merge(block, 1L, Long::sum);
            }
        }
        return Map.copyOf(counts);
    }

    public static Map<String, Long> countPlaceableMaterials(LitematicReader.SchematicData schematic) {
        Map<String, Long> counts = new TreeMap<>(countMaterials(schematic));
        counts.remove("minecraft:air");
        counts.remove("minecraft:cave_air");
        counts.remove("minecraft:void_air");
        return Map.copyOf(counts);
    }
}
