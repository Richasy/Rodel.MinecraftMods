package io.github.richasy.rodel.buildsim.core.format;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Strict portable JSON parser and RFC 8785 (JCS) canonical byte emitter aligned byte-for-byte with
 * {@code Rodel.MinecraftLauncher.Core} ({@code AbpJson.cs}) and {@code artifact-blueprint}
 * ({@code AbpJson.java}).
 */
public final class AbpCanonicalJson {
    private static final int MAX_DEPTH = 128;

    private AbpCanonicalJson() {}

    /**
     * Parses strict UTF-8 JSON, rejecting duplicate object keys, unpaired UTF-16 surrogates,
     * non-finite numbers, lossy integers, and trailing content.
     */
    public static JsonElement parse(byte[] bytes) throws IOException {
        String text = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString();
        try (JsonReader reader = new JsonReader(new StringReader(text))) {
            reader.setStrictness(Strictness.STRICT);
            JsonElement result = read(reader, 0);
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IOException("Trailing ABP JSON data");
            }
            return result;
        } catch (IllegalStateException | NumberFormatException ex) {
            throw new IOException("Invalid ABP JSON", ex);
        }
    }

    private static JsonElement read(JsonReader reader, int depth) throws IOException {
        if (depth > MAX_DEPTH) {
            throw new IOException("ABP JSON nesting limit exceeded");
        }
        return switch (reader.peek()) {
            case BEGIN_OBJECT -> {
                reader.beginObject();
                JsonObject result = new JsonObject();
                while (reader.hasNext()) {
                    String key = reader.nextName();
                    validateUnicode(key);
                    if (result.has(key)) {
                        throw new IOException("Duplicate ABP JSON key: " + key);
                    }
                    result.add(key, read(reader, depth + 1));
                }
                reader.endObject();
                yield result;
            }
            case BEGIN_ARRAY -> {
                reader.beginArray();
                JsonArray result = new JsonArray();
                while (reader.hasNext()) {
                    result.add(read(reader, depth + 1));
                }
                reader.endArray();
                yield result;
            }
            case STRING -> {
                String value = reader.nextString();
                validateUnicode(value);
                yield new JsonPrimitive(value);
            }
            case NUMBER -> {
                String raw = reader.nextString();
                double number = Double.parseDouble(raw);
                if (!Double.isFinite(number)) {
                    throw new IOException("ABP JSON number is not finite");
                }
                if (!raw.contains(".") && !raw.contains("e") && !raw.contains("E")
                    && !new BigDecimal(number).toBigInteger().equals(new BigInteger(raw))) {
                    throw new IOException("ABP JSON integer would lose precision");
                }
                yield new JsonPrimitive(new BigDecimal(raw));
            }
            case BOOLEAN -> new JsonPrimitive(reader.nextBoolean());
            case NULL -> {
                reader.nextNull();
                yield JsonNull.INSTANCE;
            }
            default -> throw new IOException("Invalid ABP JSON token");
        };
    }

    /**
     * Serializes {@code value} into RFC 8785 canonical UTF-8 JSON bytes (UTF-16 code-unit key order,
     * shortest round-tripping IEEE-754 decimal numbers, no whitespace).
     */
    public static byte[] canonical(@Nullable JsonElement value) throws IOException {
        StringBuilder out = new StringBuilder();
        write(out, value);
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void write(StringBuilder out, @Nullable JsonElement value) throws IOException {
        if (value == null || value.isJsonNull()) {
            out.append("null");
            return;
        }
        if (value.isJsonObject()) {
            out.append('{');
            boolean comma = false;
            TreeMap<String, JsonElement> sorted = new TreeMap<>(value.getAsJsonObject().asMap());
            for (Map.Entry<String, JsonElement> pair : sorted.entrySet()) {
                if (comma) {
                    out.append(',');
                }
                comma = true;
                writeString(out, pair.getKey());
                out.append(':');
                write(out, pair.getValue());
            }
            out.append('}');
            return;
        }
        if (value.isJsonArray()) {
            out.append('[');
            boolean comma = false;
            for (JsonElement child : value.getAsJsonArray()) {
                if (comma) {
                    out.append(',');
                }
                comma = true;
                write(out, child);
            }
            out.append(']');
            return;
        }
        JsonPrimitive primitive = value.getAsJsonPrimitive();
        if (primitive.isString()) {
            writeString(out, primitive.getAsString());
        } else if (primitive.isBoolean()) {
            out.append(primitive.getAsBoolean());
        } else {
            out.append(formatNumber(primitive.getAsDouble()));
        }
    }

    private static String formatNumber(double value) throws IOException {
        if (!Double.isFinite(value)) {
            throw new IOException("ABP JSON number is not finite");
        }
        if (value == 0.0) {
            return "0";
        }
        double abs = Math.abs(value);
        // Java 19+/25 Double.toString implements Schubfach shortest round-trip IEEE-754 decimal
        // serialization with ties-to-even, matching ECMAScript Number::toString / RFC 8785 Section 3.2.2.3.
        String raw = Double.toString(abs);
        int e = raw.indexOf('E');
        int exponent = e < 0 ? 0 : Integer.parseInt(raw.substring(e + 1));
        String mantissa = e < 0 ? raw : raw.substring(0, e);
        int dot = mantissa.indexOf('.');
        int position = (dot < 0 ? mantissa.length() : dot) + exponent;
        String digits = mantissa.replace(".", "");
        int start = 0;
        while (start < digits.length() - 1 && digits.charAt(start) == '0') {
            start++;
            position--;
        }
        int end = digits.length();
        while (end > start + 1 && digits.charAt(end - 1) == '0') {
            end--;
        }
        digits = digits.substring(start, end);
        String prefix = value < 0 ? "-" : "";
        if (abs >= 1e-6 && abs < 1e21) {
            if (position <= 0) {
                return prefix + "0." + "0".repeat(-position) + digits;
            }
            if (position >= digits.length()) {
                return prefix + digits + "0".repeat(position - digits.length());
            }
            return prefix + digits.substring(0, position) + "." + digits.substring(position);
        }
        int power = position - 1;
        return prefix + digits.charAt(0)
            + (digits.length() == 1 ? "" : "." + digits.substring(1))
            + "e" + (power >= 0 ? "+" : "") + power;
    }

    private static void writeString(StringBuilder out, String value) throws IOException {
        validateUnicode(value);
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\t' -> out.append("\\t");
                case '\n' -> out.append("\\n");
                case '\f' -> out.append("\\f");
                case '\r' -> out.append("\\r");
                default -> {
                    if (c < 32) {
                        out.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
    }

    private static void validateUnicode(String value) throws IOException {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!Character.isSurrogate(c)) {
                continue;
            }
            if (!Character.isHighSurrogate(c) || ++i == value.length() || !Character.isLowSurrogate(value.charAt(i))) {
                throw new IOException("ABP JSON contains an unpaired surrogate");
            }
        }
    }
}
