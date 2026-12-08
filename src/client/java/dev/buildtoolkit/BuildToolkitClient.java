package dev.buildtoolkit;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public final class BuildToolkitClient implements ClientModInitializer {
    private boolean wasOpenKeyDown;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.getWindow() == null) return;
            boolean down = GLFW.glfwGetKey(client.getWindow().getWindow(), GLFW.GLFW_KEY_B) == GLFW.GLFW_PRESS;
            if (down && !wasOpenKeyDown && client.screen == null) {
                client.setScreen(new BuildToolkitScreen());
            }
            wasOpenKeyDown = down;
        });
    }
}
