# KYVERO Core

**Short description** · A customizable menu for compatible Fabric add-ons, with local profiles and a public API.

**Your mods. Your menu.** KYVERO Core is a client-side module menu for Minecraft Java Edition. The module list starts empty. Installing a compatible add-on gives its module a switch and the settings it declares.

**New in 0.1.2** · Cleaner menu text at different GUI scales, a more compact sidebar and refreshed module cards with cyan and blue themes. Existing profiles, layout preferences and custom colors are preserved.

## Features

- Search modules and browse card or list layouts.
- Customize themes, colors, shapes and scale.
- Use English by default, or select **Deutsch** or **Game language** under **Appearance → Language**.
- Arrange registered HUD widgets with preview, anchors, snapping and per-profile layouts.
- Assign profiles to servers and worlds and choose which sections and module states they can apply.
- Inspect scoped services, tasks and sanitized diagnostics from the Developer panel.
- Develop separate add-ons with the public API and the Preset example.

## Installation and requirements

Install Fabric and Fabric API for your exact Minecraft version. Place the matching Core JAR in the instance's `mods` directory. Add a compatible KYVERO add-on if desired and restart the game. Open KYVERO from the title or pause menu. The default shortcut is Right Shift.

Project version 0.1.2 is a preview. It targets 1.21.11, 26.1, 26.2 and 26.3. Check the available files for the exact game, Java, Fabric Loader and Fabric API requirements.

## Frequently asked questions

**Why is my module list empty?** Core starts with an empty list. Install an add-on written for KYVERO, such as the separate KYVERO Preset developer example.

**What does a module switch do?** It starts or stops the add-on's managed features. Installed mod files stay on disk.

**Do I need a KYVERO account or a server mod?** The menu and its local profiles run on the client without a KYVERO account.

## Changelog

**0.1.2** · Improved text rendering and clipping, retained the heading and search field in smaller windows, and refreshed the sidebar, module cards and built-in themes. The provider API stays at 0.1.1.

**0.1.1** · Added a HUD editor, registry and range selectors, automatic profiles, the Developer panel and versioned module services. Existing API 0.1.0 providers are supported.

## Gallery captions

- **Empty module list** · After installing Core by itself, the module list is ready for compatible add-ons.
- **Appearance** · The theme editor shows the selected palette and shape.
- **With KYVERO Preset** · The example module appears after the Preset is installed.
