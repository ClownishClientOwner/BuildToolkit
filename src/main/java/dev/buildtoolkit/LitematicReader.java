package dev.buildtoolkit;

import net.fabricmc.loader.api.FabricLoader;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Discovers, validates, and decodes Litematica schematic block data. */
public final class LitematicReader {
    private static final int MAX_NBT_DEPTH = 512;
    private static final int MAX_ARRAY_LENGTH = 16_000_000;
    private static final long MAX_FILE_SIZE = 128L * 1024 * 1024;

    private LitematicReader() {}

    public record SchematicInfo(Path path, String name, int regions,
                                int sizeX, int sizeY, int sizeZ) {}
    public record BlockState(String name, Map<String, String> properties) {}
    public record RegionData(String name, int originX, int originY, int originZ,
                             int sizeX, int sizeY, int sizeZ,
                             List<BlockState> palette, int[] blockStateIndices) {
        public int blockCount() { return blockStateIndices.length; }
        public BlockState stateAt(int x, int y, int z) {
            if (x < 0 || y < 0 || z < 0 || x >= sizeX || y >= sizeY || z >= sizeZ) {
                throw new IndexOutOfBoundsException("Block coordinate outside region");
            }
            int paletteIndex = blockStateIndices[(y * sizeZ + z) * sizeX + x];
            return palette.get(paletteIndex);
        }
    }
    public record SchematicData(SchematicInfo info, List<RegionData> regions) {
        public long totalBlocks() {
            long total = 0;
            for (RegionData region : regions) total += region.blockCount();
            return total;
        }
    }

    public static Path getSchematicDirectory() throws IOException {
        Path directory = FabricLoader.getInstance().getGameDir()
                .resolve("BuildToolkit").resolve("schematics");
        Files.createDirectories(directory);
        Path oldConfig = FabricLoader.getInstance().getConfigDir().resolve("buildtoolkit");
        migrateFiles(oldConfig.resolve("Build schematic"), directory);
        migrateFiles(oldConfig.resolve("schematics"), directory);
        return directory;
    }

    private static void migrateFiles(Path oldDirectory, Path newDirectory) throws IOException {
        if (!Files.isDirectory(oldDirectory)) return;
        try (var files = Files.list(oldDirectory)) {
            for (Path file : files.toList()) {
                if (!Files.isRegularFile(file)
                        || !file.getFileName().toString().toLowerCase().endsWith(".litematic")) continue;
                Path destination = newDirectory.resolve(file.getFileName());
                if (!Files.exists(destination)) Files.move(file, destination);
            }
        }
    }

    public static List<SchematicInfo> scan() throws IOException {
        Path directory = getSchematicDirectory();
        List<SchematicInfo> result = new ArrayList<>();
        try (var files = Files.list(directory)) {
            for (Path path : files.filter(Files::isRegularFile)
                    .filter(file -> file.getFileName().toString().toLowerCase().endsWith(".litematic"))
                    .sorted(Comparator.comparing(file -> file.getFileName().toString().toLowerCase()))
                    .toList()) {
                try {
                    result.add(readMetadata(path));
                } catch (IOException | RuntimeException exception) {
                    result.add(new SchematicInfo(path,
                            path.getFileName() + " (invalid: " + safeMessage(exception) + ")",
                            0, 0, 0, 0));
                }
            }
        }
        return result;
    }

    /** Fully decodes each region's palette and packed block-state indices. */
    public static SchematicData load(Path path) throws IOException {
        Map<String, Object> root = readRoot(path);
        Map<String, Object> metadata = compound(root.get("Metadata"));
        Map<String, Object> regionsTag = compound(root.get("Regions"));
        List<RegionData> regions = new ArrayList<>();
        int totalX = 0, totalY = 0, totalZ = 0;

        for (Map.Entry<String, Object> entry : regionsTag.entrySet()) {
            Map<String, Object> region = compound(entry.getValue());
            Map<String, Object> position = compound(region.get("Position"));
            Map<String, Object> size = compound(region.get("Size"));
            int sx = Math.abs(numberValue(size.get("x")));
            int sy = Math.abs(numberValue(size.get("y")));
            int sz = Math.abs(numberValue(size.get("z")));
            if (sx == 0 || sy == 0 || sz == 0) throw new IOException("Region has an empty size");
            long volume = (long) sx * sy * sz;
            if (volume > MAX_ARRAY_LENGTH) throw new IOException("Region is too large to decode");

            Object paletteTag = region.get("BlockStatePalette");
            if (!(paletteTag instanceof List<?> paletteList) || paletteList.isEmpty()) {
                throw new IOException("Region has no block-state palette");
            }
            List<BlockState> palette = new ArrayList<>(paletteList.size());
            for (Object paletteEntry : paletteList) palette.add(readBlockState(paletteEntry));

            Object packedTag = region.get("BlockStates");
            if (!(packedTag instanceof long[] packed)) throw new IOException("Region has no packed BlockStates array");
            int[] indices = unpackBlockStates(packed, (int) volume, palette.size());

            regions.add(new RegionData(entry.getKey(),
                    numberValue(position.get("x")), numberValue(position.get("y")),
                    numberValue(position.get("z")), sx, sy, sz,
                    List.copyOf(palette), indices));
            totalX = Math.max(totalX, sx);
            totalY = Math.max(totalY, sy);
            totalZ = Math.max(totalZ, sz);
        }

        String name = stringValue(metadata.get("Name"), path.getFileName().toString());
        SchematicInfo info = new SchematicInfo(path, name, regions.size(), totalX, totalY, totalZ);
        return new SchematicData(info, List.copyOf(regions));
    }

    private static SchematicInfo readMetadata(Path path) throws IOException {
        Map<String, Object> root = readRoot(path);
        Map<String, Object> metadata = compound(root.get("Metadata"));
        Map<String, Object> regions = compound(root.get("Regions"));
        int maxX = 0, maxY = 0, maxZ = 0;
        for (Object value : regions.values()) {
            Map<String, Object> size = compound(compound(value).get("Size"));
            maxX = Math.max(maxX, Math.abs(numberValue(size.get("x"))));
            maxY = Math.max(maxY, Math.abs(numberValue(size.get("y"))));
            maxZ = Math.max(maxZ, Math.abs(numberValue(size.get("z"))));
        }
        return new SchematicInfo(path, stringValue(metadata.get("Name"), path.getFileName().toString()),
                regions.size(), maxX, maxY, maxZ);
    }

    private static Map<String, Object> readRoot(Path path) throws IOException {
        if (Files.size(path) > MAX_FILE_SIZE) throw new IOException("Schematic file is larger than 128 MiB");
        try (DataInputStream input = new DataInputStream(new GZIPInputStream(Files.newInputStream(path)))) {
            int type = input.readUnsignedByte();
            if (type != 10) throw new IOException("Root NBT tag is not a compound");
            input.readUTF();
            Object value = readPayload(input, type, 0);
            if (!(value instanceof Map<?, ?> map)) throw new IOException("Invalid root compound");
            return stringMap(map);
        }
    }

    private static BlockState readBlockState(Object value) throws IOException {
        Map<String, Object> state = compound(value);
        String name = stringValue(state.get("Name"), "");
        if (name.isBlank()) throw new IOException("Palette entry has no block name");
        Map<String, String> properties = new LinkedHashMap<>();
        Object props = state.get("Properties");
        if (props instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> property : map.entrySet()) {
                if (property.getKey() instanceof String key) {
                    properties.put(key, String.valueOf(property.getValue()));
                }
            }
        }
        return new BlockState(name, Map.copyOf(properties));
    }

    private static int[] unpackBlockStates(long[] packed, int blockCount, int paletteSize) throws IOException {
        int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(paletteSize - 1));
        if (bits > 32) throw new IOException("Unsupported palette size");
        long mask = (1L << bits) - 1L;
        long requiredBits = (long) blockCount * bits;
        if (packed.length * 64L < requiredBits) throw new IOException("Packed BlockStates array is truncated");

        int[] result = new int[blockCount];
        for (int i = 0; i < blockCount; i++) {
            long bitIndex = (long) i * bits;
            int wordIndex = (int) (bitIndex >>> 6);
            int bitOffset = (int) (bitIndex & 63);
            long value = packed[wordIndex] >>> bitOffset;
            if (bitOffset + bits > 64) value |= packed[wordIndex + 1] << (64 - bitOffset);
            int paletteIndex = (int) (value & mask);
            if (paletteIndex >= paletteSize) throw new IOException("Block state palette index is out of range");
            result[i] = paletteIndex;
        }
        return result;
    }

    private static Object readPayload(DataInputStream input, int type, int depth) throws IOException {
        if (depth > MAX_NBT_DEPTH) throw new IOException("NBT nesting limit exceeded");
        return switch (type) {
            case 1 -> input.readByte();
            case 2 -> input.readShort();
            case 3 -> input.readInt();
            case 4 -> input.readLong();
            case 5 -> input.readFloat();
            case 6 -> input.readDouble();
            case 7 -> {
                int length = checkedLength(input.readInt());
                byte[] values = new byte[length]; input.readFully(values); yield values;
            }
            case 8 -> input.readUTF();
            case 9 -> {
                int elementType = input.readUnsignedByte();
                int length = checkedLength(input.readInt());
                if (elementType == 0 && length != 0) throw new IOException("Invalid NBT list type");
                List<Object> values = new ArrayList<>(length);
                for (int i = 0; i < length; i++) values.add(readPayload(input, elementType, depth + 1));
                yield values;
            }
            case 10 -> {
                Map<String, Object> values = new LinkedHashMap<>();
                while (true) {
                    int childType = input.readUnsignedByte();
                    if (childType == 0) break;
                    values.put(input.readUTF(), readPayload(input, childType, depth + 1));
                }
                yield values;
            }
            case 11 -> {
                int length = checkedLength(input.readInt());
                int[] values = new int[length];
                for (int i = 0; i < length; i++) values[i] = input.readInt();
                yield values;
            }
            case 12 -> {
                int length = checkedLength(input.readInt());
                long[] values = new long[length];
                for (int i = 0; i < length; i++) values[i] = input.readLong();
                yield values;
            }
            default -> throw new IOException("Unknown NBT tag type: " + type);
        };
    }

    private static int checkedLength(int length) throws IOException {
        if (length < 0 || length > MAX_ARRAY_LENGTH) throw new IOException("Invalid NBT length: " + length);
        return length;
    }
    private static Map<String, Object> compound(Object value) throws IOException {
        if (!(value instanceof Map<?, ?> map)) throw new IOException("Expected NBT compound");
        return stringMap(map);
    }
    private static Map<String, Object> stringMap(Map<?, ?> map) throws IOException {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!(entry.getKey() instanceof String key)) throw new IOException("Invalid NBT compound key");
            result.put(key, entry.getValue());
        }
        return result;
    }
    private static int numberValue(Object value) { return value instanceof Number n ? n.intValue() : 0; }
    private static String stringValue(Object value, String fallback) {
        return value instanceof String s && !s.isBlank() ? s : fallback;
    }
    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null ? "read error" : message;
    }
}
