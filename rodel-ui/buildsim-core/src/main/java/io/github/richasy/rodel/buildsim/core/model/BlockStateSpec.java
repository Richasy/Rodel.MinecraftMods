package io.github.richasy.rodel.buildsim.core.model;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Platform-neutral Minecraft block state specification with validated namespaced identifier and
 * lexicographically sorted string property map.
 */
public record BlockStateSpec(String blockId, Map<String, String> properties) {
    private static final Pattern VALID_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    public static final BlockStateSpec AIR = new BlockStateSpec("minecraft:air", Map.of());

    public BlockStateSpec {
        Objects.requireNonNull(blockId, "blockId");
        if (!VALID_ID.matcher(blockId).matches()) {
            throw new IllegalArgumentException("Invalid namespaced block id: " + blockId);
        }
        TreeMap<String, String> sorted = new TreeMap<>();
        if (properties != null) {
            for (Map.Entry<String, String> entry : properties.entrySet()) {
                String key = Objects.requireNonNull(entry.getKey(), "property key");
                String value = Objects.requireNonNull(entry.getValue(), "property value");
                if (key.isBlank() || value.isBlank()) {
                    throw new IllegalArgumentException("Block state property key/value must not be blank");
                }
                sorted.put(key, value);
            }
        }
        properties = Collections.unmodifiableMap(sorted);
    }

    public static BlockStateSpec of(String blockId) {
        return new BlockStateSpec(blockId, Map.of());
    }

    public static BlockStateSpec of(String blockId, String key, String value) {
        return new BlockStateSpec(blockId, Map.of(key, value));
    }

    public static BlockStateSpec of(String blockId, Map<String, String> properties) {
        return new BlockStateSpec(blockId, properties);
    }

    public boolean isAir() {
        return "minecraft:air".equals(blockId)
            || "minecraft:cave_air".equals(blockId)
            || "minecraft:void_air".equals(blockId);
    }

    public String toCanonicalString() {
        if (properties.isEmpty()) {
            return blockId;
        }
        StringBuilder sb = new StringBuilder(blockId).append('[');
        boolean first = true;
        for (Map.Entry<String, String> entry : properties.entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append(entry.getKey()).append('=').append(entry.getValue());
        }
        sb.append(']');
        return sb.toString();
    }

    public static BlockStateSpec parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        int bracket = raw.indexOf('[');
        if (bracket < 0) {
            return of(raw.trim());
        }
        if (!raw.endsWith("]")) {
            throw new IllegalArgumentException("Malformed block state string: " + raw);
        }
        String id = raw.substring(0, bracket).trim();
        String body = raw.substring(bracket + 1, raw.length() - 1).trim();
        if (body.isEmpty()) {
            return of(id);
        }
        TreeMap<String, String> props = new TreeMap<>();
        int start = 0;
        while (start <= body.length()) {
            int comma = body.indexOf(',', start);
            String pair = comma < 0 ? body.substring(start) : body.substring(start, comma);
            start = comma < 0 ? body.length() + 1 : comma + 1;
            int eq = pair.indexOf('=');
            if (eq <= 0 || eq >= pair.length() - 1) {
                throw new IllegalArgumentException("Malformed block state property: " + pair);
            }
            String k = pair.substring(0, eq).trim();
            String v = pair.substring(eq + 1).trim();
            if (props.put(k, v) != null) {
                throw new IllegalArgumentException("Duplicate block state property: " + k);
            }
        }
        return new BlockStateSpec(id, props);
    }
}
