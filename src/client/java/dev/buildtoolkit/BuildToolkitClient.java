package dev.buildtoolkit;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;

public final class BuildToolkitClient implements ClientModInitializer {
    private static final KeyMapping OPEN_BUILD_TOOLKIT = KeyBindingHelper.registerKeyBinding(
            new KeyMapping(
                    "key.buildtoolkit.open",
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_B,
                    KeyMapping.Category.register(Identifier.fromNamespaceAndPath("buildtoolkit", "main"))
            )
    );

    @Override
    public void onInitializeClient() {
        // Create the shared schematic directory as soon as the mod initializes.
        try {
            LitematicReader.getSchematicDirectory();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not create the BuildToolkit schematic folder", exception);
        }

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN_BUILD_TOOLKIT.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new BuildToolkitScreen());
                }
            }
        });
    }
}
