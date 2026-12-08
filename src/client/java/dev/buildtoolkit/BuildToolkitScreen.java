package dev.buildtoolkit;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.List;

public final class BuildToolkitScreen extends Screen {
    private boolean noMaterials;
    private int selectedIndex = -1;
    private String status = "Scanning for .litematic files...";
    private String loadedSummary = "No schematic loaded.";
    private List<LitematicReader.SchematicInfo> schematics = List.of();

    public BuildToolkitScreen() {
        super(Component.literal("BuildToolkit"));
    }

    @Override
    protected void init() {
        int center = this.width / 2;
        int top = this.height / 2 - 72;

        this.addRenderableWidget(Button.builder(Component.literal("Refresh"), button -> refreshSchematics())
                .bounds(center - 170, top, 82, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Load Selected"), button -> loadSelected())
                .bounds(center - 84, top, 112, 20).build());
        this.addRenderableWidget(Button.builder(materialButtonText(), button -> {
            noMaterials = !noMaterials;
            button.setMessage(materialButtonText());
            status = noMaterials
                    ? "Preview toggle only: it does not bypass inventory or server rules."
                    : "No-material preview toggle disabled.";
        }).bounds(center + 32, top, 138, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Close"), button -> this.onClose())
                .bounds(center - 45, top + 26, 90, 20).build());

        refreshSchematics();
    }

    private void refreshSchematics() {
        try {
            schematics = LitematicReader.scan();
            if (selectedIndex >= schematics.size()) selectedIndex = -1;
            status = schematics.isEmpty()
                    ? "No .litematic files found."
                    : "Found " + schematics.size() + " schematic file(s). Tap a row, then Load Selected.";
        } catch (IOException exception) {
            schematics = List.of();
            selectedIndex = -1;
            status = "Folder scan failed: " + exception.getMessage();
        }
    }

    private void loadSelected() {
        if (selectedIndex < 0 || selectedIndex >= schematics.size()) {
            status = "Select a schematic first.";
            return;
        }
        LitematicReader.SchematicInfo selected = schematics.get(selectedIndex);
        try {
            LitematicReader.SchematicData data = LitematicReader.load(selected.path());
            long paletteEntries = data.regions().stream()
                    .mapToLong(region -> region.palette().size()).sum();
            loadedSummary = data.info().name() + ": decoded " + data.totalBlocks()
                    + " block positions across " + data.regions().size()
                    + " region(s), " + paletteEntries + " palette entries.";
            status = "Schematic block data decoded successfully.";
        } catch (IOException | RuntimeException exception) {
            loadedSummary = "No schematic loaded.";
            status = "Could not decode file: " + exception.getMessage();
        }
    }

    private Component materialButtonText() {
        return Component.literal("No-Material Preview: " + (noMaterials ? "ON" : "OFF"));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int center = this.width / 2;
            int firstY = this.height / 2 - 34;
            if (mouseX >= center - 190 && mouseX <= center + 190) {
                int row = (int) Math.floor((mouseY - firstY) / 15.0);
                if (mouseY >= firstY && row >= 0 && row < Math.min(schematics.size(), 7)) {
                    selectedIndex = row;
                    status = "Selected: " + schematics.get(row).name();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        int center = this.width / 2;
        int middle = this.height / 2;

        graphics.drawCenteredString(this.font, this.title, center, middle - 112, 0xFFFFFF);
        graphics.drawCenteredString(this.font, "Folder: BuildToolkit/schematics", center, middle - 98, 0xA0A0A0);
        graphics.drawCenteredString(this.font, status, center, middle - 42, 0xD0D0D0);

        int shown = Math.min(schematics.size(), 7);
        for (int i = 0; i < shown; i++) {
            LitematicReader.SchematicInfo schematic = schematics.get(i);
            String line = (i == selectedIndex ? "> " : "  ") + schematic.name()
                    + " | " + schematic.sizeX() + " x " + schematic.sizeY() + " x " + schematic.sizeZ()
                    + " | " + schematic.regions() + " region(s)";
            int color = i == selectedIndex ? 0x55FF55 : 0xFFFFFF;
            graphics.drawCenteredString(this.font, line, center, middle - 30 + i * 15, color);
        }
        if (schematics.size() > shown) {
            graphics.drawCenteredString(this.font, "...and " + (schematics.size() - shown) + " more",
                    center, middle - 30 + shown * 15, 0xA0A0A0);
        }
        graphics.drawCenteredString(this.font, loadedSummary, center, middle + 84, 0x55FFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
