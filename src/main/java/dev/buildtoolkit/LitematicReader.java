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

/**
 * Reads metadata from Litematica .litematic files and discovers schematics
 * in the BuildToolkit folder inside the Minecraft game directory.
 */
public final class LitematicReader {
    private static final int MAX_NBT_DEPTH = 512;
    private static final int MAX_ARRAY_LENGTH = 16_000_000;

    private LitematicReader() {
    }

    public record SchematicInfo(Path path, String name, int regions,
                                int sizeX, int sizeY, int sizeZ) {
    }

    public static Path getSchematicDirectory() throws IOException {
        Path gameDirectory = FabricLoader.getInstance().getGameDir();
        Path directory = gameDirectory.resolve("BuildToolkit").resolve("schematics");
        Files.createDirectories(directory);

        // Migrate files from both previous BuildToolkit folder locations.
        Path configDirectory = FabricLoader.getInstance().getConfigDir().resolve("buildtoolkit");
        migrateFiles(configDirectory.resolve("Build schematic"), directory);
        migrateFiles(configDirectory.resolve("schematics"), directory);
        return directory;
    }

    private static void migrateFiles(Path oldDirectory, Path newDirectory) throws IOException {
        if (!Files.isDirectory(oldDirectory)) {
            return;
        }

        try (var files = Files.list(oldDirectory)) {
            for (Path oldFile : files.toList()) {
                if (!Files.isRegularFile(oldFile)
                        || !oldFile.getFileName().toString().toLowerCase().endsWith(".litematic")) {
                    continue;
                }

                Path destination = newDirectory.resolve(oldFile.getFileName());
                if (!Files.exists(destination)) {
                    Files.move(oldFile, destination);
                }
            }
        }
    }

    public static List<SchematicInfo> scan() throws IOException {
        Path directory = getSchematicDirectory();

        List<SchematicInfo> schematics = new ArrayList<>();
        try (var files = Files.list(directory)) {
            for (Path path : files.filter(Files::isRegularFile)
                    .filter(file -> file.getFileName().toString().toLowerCase().endsWith(".litematic"))
                    .sorted(Comparator.comparing(file -> file.getFileName().toString().toLowerCase()))
                    .toList()) {
                try {
                    schematics.add(readMetadata(path));
                } catch (IOException | RuntimeException exception) {
                    schematics.add(new SchematicInfo(path,
                            path.getFileName() + " (invalid file)", 0, 0, 0, 0));
                }
            }
        }
        return schematics;
    }

    private static SchematicInfo readMetadata(Path path) throws IOException {
        if (Files.size(path) > 128L * 1024 * 1024) {
            throw new IOException("Schematic file is larger than 128 MiB");
        }

        Map<String, Object> root;
        try (DataInputStream input = new DataInputStream(
                new GZIPInputStream(Files.newInputStream(path)))) {
            int rootType = input.readUnsignedByte();
            if (rootType != 10) {
                throw new IOException("Root NBT tag is not a compound");
            }
            input.readUTF();
            Object payload = readPayload(input, rootType, 0);
            if (!(payload instanceof Map<?, ?> map)) {
                throw new IOException("Invalid root compound");
            }
            root = stringMap(map);
        }

        Map<String, Object> metadata = compound(root.get("Metadata"));
        Map<String, Object> regions = compound(root.get("Regions"));
        String name = stringValue(metadata.get("Name"), path.getFileName().toString());

        int maxX = 0, maxY = 0, maxZ = 0;
        for (Object value : regions.values()) {
            Map<String, Object> region = compound(value);
            Map<String, Object> size = compound(region.get("Size"));
            maxX = Math.max(maxX, Math.abs(numberValue(size.get("x"))));
            maxY = Math.max(maxY, Math.abs(numberValue(size.get("y"))));
            maxZ = Math.max(maxZ, Math.abs(numberValue(size.get("z"))));
        }

        return new SchematicInfo(path, name, regions.size(), maxX, maxY, maxZ);
    }

    private static Object readPayload(DataInputStream input, int type, int depth) throws IOException {
        if (depth > MAX_NBT_DEPTH) {
            throw new IOException("NBT nesting limit exceeded");
        }
        return switch (type) {
            case 1 -> input.readByte();
            case 2 -> input.readShort();
            case 3 -> input.readInt();
            case 4 -> input.readLong();
            case 5 -> input.readFloat();
            case 6 -> input.readDouble();
            case 7 -> {
                int length = checkedLength(input.readInt());
                byte[] values = new byte[length];
                input.readFully(values);
                yield values;
            }
            case 8 -> input.readUTF();
            case 9 -> {
                int elementType = input.readUnsignedByte();
                int length = checkedLength(input.readInt());
                List<Object> values = new ArrayList<>(length);
                for (int i = 0; i < length; i++) {
                    values.add(readPayload(input, elementType, depth + 1));
                }
                yield values;
            }
            case 10 -> {
                Map<String, Object> values = new LinkedHashMap<>();
                while (true) {
                    int childType = input.readUnsignedByte();
                    if (childType == 0) break;
                    String name = input.readUTF();
                    values.put(name, readPayload(input, childType, depth + 1));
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
        if (length < 0 || length > MAX_ARRAY_LENGTH) {
            throw new IOException("Invalid NBT array/list length: " + length);
        }
        return length;
    }

    private static Map<String, Object> compound(Object value) throws IOException {
        if (!(value instanceof Map<?, ?> map)) {
            throw new IOException("Expected NBT compound");
        }
        return stringMap(map);
    }

    private static Map<String, Object> stringMap(Map<?, ?> map) throws IOException {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!(entry.getKey() instanceof String key)) {
                throw new IOException("Invalid NBT compound key");
            }
            result.put(key, entry.getValue());
        }
        return result;
    }

    private static int numberValue(Object value) {
        return value instanceof Number number ? number.intValue() : 0;
    }

    private static String stringValue(Object value, String fallback) {
        return value instanceof String string && !string.isBlank() ? string : fallback;
    }
}
