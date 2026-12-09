package io.github.richasy.hearthharvest.content.workstation;

import net.minecraft.util.StringRepresentable;

/** Visual mount state for a placed Cooking Pot (resting directly, over a fire tray, or hanging by its handle). */
public enum CookingPotSupport implements StringRepresentable {
    NONE("none"),
    TRAY("tray"),
    HANDLE("handle");

    private final String serializedName;

    CookingPotSupport(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }
}
