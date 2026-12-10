package io.github.richasy.rodel.buildsim.core.model;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Objects;

/**
 * Losslessly preserved non-BuildSim archive entry (such as third-party extensions, Launcher
 * {@code authoring-plan} sources, or {@code user-asset} payloads) retaining its original archive
 * path, manifest role, owner identifier, and exact raw bytes.
 */
public final class PreservedAbpEntry {
    private final String path;
    private final String role;
    private final @Nullable String ownerId;
    private final byte[] bytes;

    public PreservedAbpEntry(String path, String role, @Nullable String ownerId, byte[] bytes) {
        this.path = Objects.requireNonNull(path, "path");
        this.role = Objects.requireNonNull(role, "role");
        this.ownerId = ownerId;
        this.bytes = Objects.requireNonNull(bytes, "bytes").clone();
    }

    public String path() {
        return path;
    }

    public String role() {
        return role;
    }

    public @Nullable String ownerId() {
        return ownerId;
    }

    public byte[] bytesCopy() {
        return bytes.clone();
    }

    @Override
    public boolean equals(@Nullable Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof PreservedAbpEntry other)) {
            return false;
        }
        return path.equals(other.path)
            && role.equals(other.role)
            && Objects.equals(ownerId, other.ownerId)
            && Arrays.equals(bytes, other.bytes);
    }

    @Override
    public int hashCode() {
        int h = Objects.hash(path, role, ownerId);
        return 31 * h + Arrays.hashCode(bytes);
    }
}
