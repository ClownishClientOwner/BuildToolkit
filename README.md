# BuildToolkit

A Minecraft Java 1.21.11 Fabric client mod for loading and inspecting Litematica schematics.

## Current features

- Press **B** in-game to open the BuildToolkit screen.
- Automatically creates `BuildToolkit/schematics` inside the active Minecraft game directory.
- Migrates `.litematic` files from the older `config/buildtoolkit/Build schematic` and `config/buildtoolkit/schematics` folders when possible.
- Lists discovered schematic files and their dimensions.
- Loads a selected schematic and decodes region palettes and packed block-state indices.
- Reports decoded block-position and palette counts.

## Not implemented yet

- In-world hologram rendering and placement controls.
- Rotation, mirroring, and offset transforms.
- Automated block placement and inventory/material matching.
- A functional no-material placement mode. The current UI switch is explicitly a preview-only placeholder.

## Important multiplayer behavior

A client-side mod cannot force a server to place blocks or bypass server permissions, survival inventory, or anti-cheat rules. Any placement feature must use normal permitted interactions or be limited to a local world where the player has the required permissions.

## Build

GitHub Actions builds the remapped Fabric JAR with Java 21. Download the `BuildToolkit-JAR` artifact from a successful workflow run.
