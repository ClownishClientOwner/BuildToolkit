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
    private LitematicReader.SchematicData loadedData;
    private int quarterTurns;
    private SchematicTools.Mirror mirror = SchematicTools.Mirror.NONE;

    public BuildToolkitScreen() {
        super(Component.literal("BuildToolkit"));
    }

    @Override
    protected void init() {
        int center = this.width / 2;
        int top = this.height / 2 - 72;

        this.addRenderableWidget(Button.builder(Component.literal("Refresh"), button -> refreshSchematics())
                .bounds(center - 170, top, 82, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Previous"), button -> moveSelection(-1))
                .bounds(center - 84, top, 82, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Next"), button -> moveSelection(1))
                .bounds(center + 2, top, 82, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Load Selected"), button -> loadSelected())
                .bounds(center + 88, top, 92, 20).build());
        this.addRenderableWidget(Button.builder(materialButtonText(), button -> {
            noMaterials = !noMaterials;
            button.setMessage(materialButtonText());
            status = noMaterials
                    ? "Preview toggle only: it does not bypass inventory or server rules."
                    : "No-material preview toggle disabled.";
        }).bounds(center - 90, top + 26, 180, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Rotate: 0°"), button -> {
            quarterTurns = (quarterTurns + 1) % 4;
            button.setMessage(Component.literal("Rotate: " + (quarterTurns * 90) + "°"));
        }).bounds(center - 170, top + 52, 105, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Mirror: NONE"), button -> {
            mirror = switch (mirror) {
                case NONE -> SchematicTools.Mirror.X;
                case X -> SchematicTools.Mirror.Z;
                case Z -> SchematicTools.Mirror.NONE;
            };
            button.setMessage(Component.literal("Mirror: " + mirror));
        }).bounds(center - 58, top + 52, 116, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Close"), button -> this.onClose())
                .bounds(center + 65, top + 52, 105, 20).build());

        refreshSchematics();
    }

    private void refreshSchematics() {
        try {
            schematics = LitematicReader.scan();
            if (selectedIndex >= schematics.size()) selectedIndex = schematics.isEmpty() ? -1 : schematics.size() - 1;
            if (selectedIndex == -1 && !schematics.isEmpty()) selectedIndex = 0;
            status = schematics.isEmpty()
                    ? "No .litematic files found."
                    : "Found " + schematics.size() + " schematic file(s). Use Previous / Next to select.";
        } catch (IOException exception) {
            schematics = List.of();
            selectedIndex = -1;
            status = "Folder scan failed: " + exception.getMessage();
        }
    }

    private void moveSelection(int direction) {
        if (schematics.isEmpty()) {
            selectedIndex = -1;
            status = "No schematics available. Put a .litematic file in the folder and refresh.";
            return;
        }
        if (selectedIndex < 0) selectedIndex = 0;
        else selectedIndex = Math.floorMod(selectedIndex + direction, schematics.size());
        status = "Selected " + (selectedIndex + 1) + " of " + schematics.size()
                + ": " + schematics.get(selectedIndex).name();
    }

    private void loadSelected() {
        if (selectedIndex < 0 || selectedIndex >= schematics.size()) {
            status = "No schematic selected.";
            return;
        }
        LitematicReader.SchematicInfo selected = schematics.get(selectedIndex);
        try {
            LitematicReader.SchematicData data = LitematicReader.load(selected.path());
            loadedData = data;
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
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        int center = this.width / 2;
        int middle = this.height / 2;

        graphics.drawCenteredString(this.font, this.title, center, middle - 112, 0xFFFFFF);
        graphics.drawCenteredString(this.font, "Folder: BuildToolkit/schematics", center, middle - 98, 0xA0A0A0);

        if (selectedIndex >= 0 && selectedIndex < schematics.size()) {
            LitematicReader.SchematicInfo selected = schematics.get(selectedIndex);
            graphics.drawCenteredString(this.font,
                    "Selected (" + (selectedIndex + 1) + "/" + schematics.size() + "): " + selected.name(),
                    center, middle - 34, 0x55FF55);
            graphics.drawCenteredString(this.font,
                    selected.sizeX() + " x " + selected.sizeY() + " x " + selected.sizeZ()
                            + " | " + selected.regions() + " region(s)",
                    center, middle - 20, 0xFFFFFF);
        } else {
            graphics.drawCenteredString(this.font, "No schematic selected", center, middle - 27, 0xA0A0A0);
        }

        graphics.drawCenteredString(this.font, status, center, middle + 66, 0xD0D0D0);
        graphics.drawCenteredString(this.font, loadedSummary, center, middle + 82, 0x55FFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
