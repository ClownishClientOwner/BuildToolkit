package dev.buildtoolkit;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.List;

public final class BuildToolkitScreen extends Screen {
    private boolean noMaterials;
    private String status = "Scanning for .litematic files...";
    private List<LitematicReader.SchematicInfo> schematics = List.of();

    public BuildToolkitScreen() {
        super(Component.literal("BuildToolkit"));
    }

    @Override
    protected void init() {
        int center = this.width / 2;
        int top = this.height / 2 - 52;

        this.addRenderableWidget(Button.builder(Component.literal("Refresh Schematics"), button -> refreshSchematics())
                .bounds(center - 100, top, 200, 20).build());

        this.addRenderableWidget(Button.builder(materialButtonText(), button -> {
            noMaterials = !noMaterials;
            button.setMessage(materialButtonText());
            status = noMaterials
                    ? "No-material mode is a local prototype; server rules still apply."
                    : "No-material mode disabled.";
        }).bounds(center - 100, top + 28, 200, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Close"), button -> this.onClose())
                .bounds(center - 100, top + 56, 200, 20).build());

        refreshSchematics();
    }

    private void refreshSchematics() {
        try {
            schematics = LitematicReader.scan();
            status = schematics.isEmpty()
                    ? "No .litematic files found."
                    : "Found " + schematics.size() + " .litematic file(s).";
        } catch (IOException exception) {
            schematics = List.of();
            status = "Could not scan schematics folder: " + exception.getMessage();
        }
    }

    private Component materialButtonText() {
        return Component.literal("No Material Needed: " + (noMaterials ? "ON" : "OFF"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        int center = this.width / 2;
        int middle = this.height / 2;

        graphics.drawCenteredString(this.font, this.title, center, middle - 104, 0xFFFFFF);
        graphics.drawCenteredString(this.font, "Folder: config/buildtoolkit/schematics", center, middle - 86, 0xA0A0A0);
        graphics.drawCenteredString(this.font, status, center, middle + 16, 0xD0D0D0);

        int shown = Math.min(schematics.size(), 5);
        for (int i = 0; i < shown; i++) {
            LitematicReader.SchematicInfo schematic = schematics.get(i);
            String line = schematic.name() + "  |  " + schematic.sizeX() + " x "
                    + schematic.sizeY() + " x " + schematic.sizeZ()
                    + "  |  " + schematic.regions() + " region(s)";
            graphics.drawCenteredString(this.font, Component.literal(this.font.substrByWidth(Component.literal(line), this.width - 24)),
                    center, middle + 34 + i * 12, 0xFFFFFF);
        }
        if (schematics.size() > shown) {
            graphics.drawCenteredString(this.font, "...and " + (schematics.size() - shown) + " more",
                    center, middle + 34 + shown * 12, 0xA0A0A0);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
