package dev.buildtoolkit;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class BuildToolkitScreen extends Screen {
    private boolean noMaterials;
    private String status = "No schematic loaded";

    public BuildToolkitScreen() {
        super(Component.literal("BuildToolkit"));
    }

    @Override
    protected void init() {
        int center = this.width / 2;
        int top = this.height / 2 - 70;

        this.addRenderableWidget(Button.builder(Component.literal("Load Schematic"), button -> {
            status = "Schematic importer is the next implementation milestone.";
        }).bounds(center - 100, top, 200, 20).build());

        this.addRenderableWidget(Button.builder(materialButtonText(), button -> {
            noMaterials = !noMaterials;
            button.setMessage(materialButtonText());
            status = noMaterials
                    ? "No-material mode enabled (local setting prototype)."
                    : "No-material mode disabled.";
        }).bounds(center - 100, top + 28, 200, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Close"), button -> this.onClose())
                .bounds(center - 100, top + 56, 200, 20).build());
    }

    private Component materialButtonText() {
        return Component.literal("No Material Needed: " + (noMaterials ? "ON" : "OFF"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 100, 0xFFFFFF);
        graphics.drawCenteredString(this.font, status, this.width / 2, this.height / 2 + 4, 0xD0D0D0);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
