<h1 align="center">
  <img src="core/src/main/resources/assets/kyvero/wordmark.png" alt="KYVERO" width="640">
</h1>

<p align="center">
  <a href="https://github.com/Vistralyx/kyvero/blob/main/branding/gallery/kyvero-hud-gameplay.mp4"><img src="branding/link-hud-demo.png" alt="Watch the HUD demo" height="21"></a> &emsp;&emsp; <a href="https://github.com/Vistralyx/kyvero/blob/main/docs/first-addon.md"><img src="branding/link-addon-guide.png" alt="Read the addon guide" height="21"></a>
</p>

<p align="center">
  <a href="https://github.com/Vistralyx/kyvero/issues/new?template=bug_report.yml"><img src="branding/link-report-a-bug.png" alt="Report a KYVERO bug" height="21"></a> &emsp;&emsp; <a href="https://modrinth.com/mod/kyvero"><img src="branding/link-modrinth-page.png" alt="KYVERO on Modrinth" height="21"></a>
</p>

<img src="core/src/main/resources/assets/kyvero/mod-icon.png" alt="KYVERO Core mod icon" width="106" align="right">

**Your mods. Your menu.** · [Deutsch](README.de.md) · [Get KYVERO 0.1.2](https://github.com/Vistralyx/kyvero/releases/tag/v0.1.2) · [Build your first add-on](docs/first-addon.md)

KYVERO is a client-side Fabric menu for Minecraft Java Edition. **Core** gives compatible add-ons their own module entries, settings and on/off switches. **Preset** is the optional example module with a configurable HUD and test shortcut. The **Preset Template** is the starter project for building your own add-on.

Open **HUD editor** to arrange an add-on's declared widgets and **Profiles → Automatic profiles** to link a server or world. **Developer** shows runtime state, service requirements and a copyable diagnostic preview. The updated Preset demonstrates Minecraft selectors, a movable HUD and a versioned service.

**New in 0.1.2** · Cleaner menu text at different GUI scales, a more compact sidebar and refreshed module cards. The built-in themes now use cyan and blue. Existing profiles, layout preferences and custom colors are preserved.

| Download | What it does |
| --- | --- |
| **Core** | The menu, profiles and HUD editor for compatible Fabric add-ons. |
| **Preset** | An optional example module with settings and a movable HUD. Install it alongside Core. |
| **Preset Template** | The Java starter project and SDK for creating a separate add-on. |

## Install

1. Install Fabric for the exact Minecraft version of your instance. Use the Loader and Java versions recorded in the release build matrix. [Fabric installer](https://fabricmc.net/use/installer/)
2. Place the matching Fabric API and `kyvero-core-0.1.2-mc<version>.jar` in that instance's `mods` directory. [Fabric API files](https://modrinth.com/mod/fabric-api/versions)
3. Optionally add the matching `kyvero-preset-0.1.2-mc<version>.jar`. This Preset requires Core 0.1.2 or newer in the 0.1 series. Restart Minecraft after adding or removing add-ons.
4. Open KYVERO from the title or pause menu. The default keyboard shortcut is **Right Shift**. In the module list, activate **Example module** to try the Preset with a world open.

KYVERO starts in English. In **Appearance → Language**, choose **Deutsch** or **Game language**. Game language uses German when Minecraft is set to German and English otherwise. Profiles with the previous automatic language setting start in English after the update.

The 0.1.2 preview targets 1.21.11, 26.1, 26.2 and 26.3. Core and Preset run on the client. [Build matrix](docs/build-matrix.md)

![Empty KYVERO module library in Minecraft](branding/gallery/menu-empty.png)

[More screenshots](branding/README.md#runtime-gallery) · [Build and test report](docs/build-test.md)

## HUD editor walkthrough

[![In Minecraft, the player opens KYVERO, moves the Preset HUD widget, and returns to the world to show its new position](branding/gallery/kyvero-hud-gameplay.gif)](branding/gallery/kyvero-hud-gameplay.mp4)

[Watch the 14-second clip as an MP4](branding/gallery/kyvero-hud-gameplay.mp4).

## Make an add-on

1. Start with the [Preset source](preset-template/) or extract the standalone Preset Template from the local distribution.
2. Choose the exact Minecraft target. The SDK is `dev.kyvero:kyvero-api:0.1.2-mc<version>` in the supplied Maven directory. The `ModuleProvider` contract stays at API 0.1.1.
3. Assign a unique Fabric mod ID and module ID. Register through `kyvero:module_provider` and place hooks inside a managed activation scope.
4. Test with the matching Core, including enable, disable and a restart. [First add-on tutorial](docs/first-addon.md) · [Developer guide](docs/development.md) · [Add-on skill](skills/kyvero-addon/)

## FAQ

**Why is my module list empty?** Core loads modules from compatible add-ons. Install Preset if you want to try an example. Its **Example module** starts disabled.

**What does Preset do?** Enable **Example module** to see a configurable HUD in a world. Its **Test notification** shortcut defaults to **H**. Open the module's three-dot menu and choose **Settings** to change the HUD and binding.

**Where do my settings go?** KYVERO stores profiles and HUD layouts locally. **Profiles → Automatic profiles** lets you choose which parts of a profile to load when joining a server or world.

## Project resources

- [Changes](CHANGELOG.md) and [contributing](CONTRIBUTING.md)
- [Brand assets and gallery captions](branding/README.md)
- [Local release materials](release/README.md)
- [MIT license](LICENSE) and [third-party notices](docs/licenses.md)
