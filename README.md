<h1 align="center">
  <img src="kyvero-wordmark.png" alt="KYVERO" width="640">
</h1>

<img src="kyvero-mod-icon.png" alt="KYVERO Core Fabric mod icon" width="112" align="right">

**Your mods. Your menu.**

KYVERO is a client-side Fabric menu for Minecraft Java Edition. Core starts with an empty module library. Compatible add-ons get their own cards, settings, and on/off switches. The optional KYVERO Preset is a developer example with a configurable HUD widget.

**[Get KYVERO 0.1.1](https://github.com/Vistralyx/kyvero/releases/tag/v0.1.1)** · **[Download the complete source](https://github.com/Vistralyx/kyvero/releases/download/v0.1.1/kyvero-source-0.1.1.zip)** · [Changelog](CHANGELOG.md)

## What you can do

- Arrange and scale add-on HUD widgets. Optional snapping, locking, visibility, and placement are stored per profile.
- Search Minecraft and modded items, blocks, and entities by name or ID. KYVERO preserves selections when a referenced mod is absent.
- Link profiles to servers or local worlds, with a manual override.
- Inspect module state, services, and recent errors in the developer panel, and preview diagnostics before copying them locally.

## Install

Choose the release files for your exact game version. Install Fabric and the matching Fabric API, then add the Core JAR to your instance's `mods` folder. Add the matching Preset JAR to try the example module. Open KYVERO with **Right Shift** or its button on the title or pause menu.

| Minecraft | Java | Fabric Loader |
|---|---:|---:|
| 1.21.11 | 21 | 0.18.6 |
| 26.1 | 25 | 0.18.6 |
| 26.2 | 25 | 0.19.3 |
| 26.3 | 25 | 0.19.5 |

KYVERO starts in English. Choose **Deutsch** or **Game language** in **Appearance → Language**. [Fabric installer](https://fabricmc.net/use/installer/) · [Fabric API files](https://modrinth.com/mod/fabric-api/versions)

## In-game screenshots

<img src="menu-empty.png" alt="KYVERO Modules page with an empty module library" width="920">

*The module library before installing an add-on.*

| HUD editor | Item selector |
|---|---|
| <img src="hud-editor.png" alt="KYVERO HUD editor with a selected Preset widget" width="440"> | <img src="menu-item-picker.png" alt="KYVERO item selector with Minecraft item icons and registry IDs" width="440"> |
| Position a Preset HUD widget and preview its layout. | Search registry entries, preview item icons, and choose a stable ID. |

## Build or make an add-on

The complete source archive includes the Core, API, Gradle wrappers, Preset example, and developer documentation. After extracting it, see `docs/build-matrix.md` for builds and `docs/development.md` for add-on development. The release page contains the standalone Preset Template, the per-version SDK, and the build and test report. [Complete source](https://github.com/Vistralyx/kyvero/releases/download/v0.1.1/kyvero-source-0.1.1.zip) · [Release files](https://github.com/Vistralyx/kyvero/releases/tag/v0.1.1)

KYVERO was developed with AI assistance. The build and test report describes the checks performed for this preview. The source archive includes third-party notices. [MIT license](LICENSE)
