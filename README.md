# BuildToolkit

A Minecraft Java 1.21.11 Fabric schematic toolkit with separate client and common/server entrypoints.

## Current implementation

- Press **B** in-game to open the client BuildToolkit screen.
- Creates `BuildToolkit/schematics` inside the active Minecraft game directory.
- Migrates legacy `.litematic` files from `config/buildtoolkit/Build schematic` and `config/buildtoolkit/schematics` when possible.
- Lists discovered schematic files and their dimensions.
- Decodes schematic region palettes and packed block-state indices.
- Provides rotation and X/Z mirror transform calculations, with GUI controls to select them.
- Calculates a per-block material count and shows a short material summary for the loaded schematic.
- Loads as a dual-environment Fabric mod with a common/server initializer and a client initializer.
- Dedicated servers create `config/buildtoolkit-server.properties`.
- Operators (permission level 2) can run `/buildtoolkit status` and `/buildtoolkit reload`.
- Server policy defaults to `allowNoMaterial=false` and `allowSurvivalAssist=true`.

## Server configuration

Edit `config/buildtoolkit-server.properties` on the server:

```properties
allowNoMaterial=false
allowSurvivalAssist=true
requireOperatorForBuildCommands=true
```

Run `/buildtoolkit reload` as an operator after changing the file.

The server is authoritative. A client setting cannot grant build permissions, bypass server protection plugins, or make a server place blocks without authorization.

## Not implemented yet

These are planned and must not be treated as working features yet:

- In-world hologram rendering and placement controls.
- Applying rotation, mirroring, and offsets to actual world placement (the current controls calculate transformed dimensions only).
- Survival placement assistance with inventory matching.
- Full material-list screen and missing-material comparison against the player's inventory.
- Server-authorized schematic placement and client/server placement synchronization.
- Functional no-material placement. The current client UI switch is a preview-only placeholder; the server config is currently a policy setting, not a placement implementation.

## Build

GitHub Actions builds the remapped Fabric JAR with Java 21. Download the `BuildToolkit-JAR` artifact from a successful workflow run.
