package com.flameforge.albionmastery.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class KeyBindings {

    public static final String CATEGORY = "key.categories.albionmastery";

    public static final KeyMapping OPEN_MASTERY = new KeyMapping(
            "key.albionmastery.open_mastery",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            CATEGORY
    );

    private KeyBindings() {
    }
}
