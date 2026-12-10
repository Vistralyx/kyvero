# KYVERO Preset

**Short description** · A standalone KYVERO developer example with a configurable HUD line and test shortcut.

KYVERO Preset demonstrates how a separate Fabric mod registers a module with KYVERO Core. The example module starts disabled. Turn it on in KYVERO to show a small HUD line in a world. The module settings control its text, color, vertical offset and key binding.

## Features

- One module with typed settings stored locally.
- A managed HUD contribution and a function key that fires a local test notification.
- A separate source template for building your own KYVERO add-on.

## Installation and requirements

Install Fabric, Fabric API and KYVERO Core 0.1.2 or newer in the 0.1 series for the same exact Minecraft version. Add the matching Preset JAR to `mods`. Restart the game, open KYVERO with **Right Shift** and enable **Example module**. Enter a world and press **H** to show the local test notification. The binding configured in KYVERO takes precedence.

Project version 0.1.2 is a preview that targets 1.21.11, 26.1, 26.2 and 26.3. Choose an available release file and its matching Core version. Core and Preset run on the client.

## Frequently asked questions

**Why is the test shortcut silent?** It runs while the example module is active. Check the module switch, key binding and conflict indicator in KYVERO.

**Where is the source template?** The development template and local SDK come in a separate download. Give your own add-on unique mod and module IDs.

## Changelog

**0.1.2** · Updated the example artwork for Core's cyan and blue palette. This release requires Core 0.1.2 or newer in the 0.1 series.

**0.1.1** · The demonstration HUD became movable in Core's HUD editor. The module shows the Minecraft selectors and publishes a versioned HUD-offset service.

## Gallery captions

- **Registered example module** · KYVERO displays the module loaded from the separate Preset JAR.
- **HUD and settings** · The active demo shows the configured text with the chosen color and position.
