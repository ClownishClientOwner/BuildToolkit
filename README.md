# BuildToolkit

A Minecraft Java 1.21.11 Fabric building mod project.

## Current milestone

- Press **B** in-game to open the BuildToolkit screen.
- The mod creates `config/buildtoolkit/schematics` automatically.
- The screen scans that folder for `.litematic` files.
- It reads basic schematic metadata: name, region count, and overall region dimensions.
- A refresh button rescans the folder.

## Not implemented yet

- Decoding block palettes and packed block-state data.
- Hologram/world preview, positioning, and rotation.
- Block placement.
- Persistent settings for the no-material option.

## Build

GitHub Actions builds the remapped Fabric JAR with Java 21. Download the `BuildToolkit-JAR` artifact from a successful workflow run.

## Important behavior note

A client-side mod cannot force block placement or bypass server permissions on multiplayer servers. Any automated placement must respect the server's rules and the player's available permissions.
