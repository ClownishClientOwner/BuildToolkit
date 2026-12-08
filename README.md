# BuildToolkit

A Minecraft Java 1.21.11 Fabric building mod project.

## Current milestone

- Press **B** in-game to open the BuildToolkit screen.
- The screen contains the first-pass schematic and material-mode controls.
- The current Load Schematic action is a placeholder; `.litematic` parsing, hologram preview, placement, rotation, and a persistent settings file are not implemented yet.

## Build

The GitHub Actions workflow builds the remapped Fabric JAR with Java 21. Download the `BuildToolkit-JAR` artifact from the workflow run after it succeeds.

## Important behavior note

A client-side mod cannot force block placement or bypass server permissions on multiplayer servers. Any automated placement must respect the server's rules and the player's available permissions.
