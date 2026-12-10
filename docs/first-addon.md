# Build your first KYVERO add-on

Start with KYVERO’s Java example and add a switch that hides its HUD message. You’ll get an independent Fabric mod with one KYVERO module, a per-profile setting and a movable HUD display. [Download `kyvero-preset-template-0.1.2.zip`](https://github.com/Vistralyx/kyvero/releases)

## 1. Choose a target

Extract the ZIP. Keep `sdk-maven/` next to `gradlew` and `gradlew.bat`. The first build needs internet access to obtain Gradle, Minecraft and Fabric dependencies.

| Minecraft | JDK | Fabric Loader minimum | Fabric API minimum |
| --- | --- | --- | --- |
| `1.21.11` | 21 | `0.18.6` | `0.141.7+1.21.11` |
| `26.1` | 25 | `0.18.6` | `0.145.1+26.1` |
| `26.2` | 25 | `0.19.3` | `0.161.1+26.2` |
| `26.3` | 25 | `0.19.5` | `0.169.0+26.3` |

JDK 25 can build all four targets. The wrapper uses `-Pminecraft` to select the matching dependencies from `versions.properties`. Keep `kyvero_sdk_version=0.1.2` and `kyvero_core_range=>=0.1.2 <0.2.0` for this example. `ModuleProvider.apiVersion()` still declares API 0.1.1. The release-specific SDK is `compileOnly` and Core supplies the runtime API. [SDK coordinates](sdk.md)

## 2. Give the add-on its own identity

Replace the matching properties in `gradle.properties`. Leave the SDK and Core range properties in place.

```properties
addon_id=example_hud
addon_group=example.hud
addon_archive=example-hud
addon_name=Example HUD
addon_author=Your Name
addon_provider=example.hud.PresetProvider
addon_version=0.1.0
```

1. Move `src/main/java/dev/kyvero/preset/PresetProvider.java` to `src/main/java/example/hud/PresetProvider.java` and change the package declaration to `package example.hud;`. The build uses `addon_provider` to fill the `kyvero:module_provider` entrypoint.
2. Change `rootProject.name` in `settings.gradle` to `example-hud`.
3. In `PresetProvider.java`, change `kyvero_preset:example`, `kyvero_preset:icon.png` and `kyvero_preset:hud_offset` to `example_hud:example`, `example_hud:icon.png` and `example_hud:hud_offset`. The service ID must use the publishing mod’s namespace. Set the descriptor label to `Label.of("Example HUD", "Beispiel-HUD")`, the author to your name and its version string to `0.1.0`.
4. Move the sample icon to `src/main/resources/assets/example_hud/icon.png` and change the `icon` entry in `src/main/resources/fabric.mod.json` to `assets/example_hud/icon.png`. Use your own artwork if you distribute the add-on. Keep the metadata placeholders for the build to fill.

Once you distribute an add-on, keep existing module and setting IDs stable so profiles can find stored values.

## 3. Add a live HUD setting

In `PresetProvider.java`, add this field alongside `HUD_TEXT`, `HUD_COLOR` and `HUD_OFFSET`.

```java
private static final Setting<Boolean> SHOW_HUD = Setting.bool(
        "show_hud", Label.of("Show HUD text", "HUD-Text anzeigen"), true);
```

Add `SHOW_HUD` to the front of the existing `List.of(...)` in `registry.register(...)`, leaving the existing settings in the list. Replace only the `scope.onHudWidget(...)` call inside the activation lambda with the following code.

```java
scope.onHudWidget(HUD_WIDGET.id(), hud -> {
    if (context.get(SHOW_HUD)) {
        hud.text(0, context.get(HUD_OFFSET), context.get(HUD_TEXT), context.get(HUD_COLOR));
    }
});
```

The menu renders the Boolean declaration as a switch and stores it in the active profile. The callback reads the value each time it draws. Keep `registry.registerHudWidget(descriptor.id(), HUD_WIDGET)` after `registry.register(...)`. It declares the movable widget and its independent sample preview. The editor can display that sample even when the live callback draws nothing.

## 4. Build and try it

From the extracted template directory, select your Minecraft target. For example, on macOS or Linux:

```sh
sh gradlew -Pminecraft=1.21.11 build
```

In Windows PowerShell:

```powershell
.\gradlew.bat '-Pminecraft=1.21.11' build
```

The installable file for that target is `build/libs/example-hud-0.1.0-mc1.21.11.jar`. Place it in the client’s `mods` directory with Fabric API and the matching **KYVERO Core 0.1.2**, then restart Minecraft. [KYVERO release files](https://github.com/Vistralyx/kyvero/releases) · [Fabric API versions](https://modrinth.com/mod/fabric-api/versions)

1. Open KYVERO with **Right Shift** and enable **Example HUD** under **Modules**. Enter a world to see the HUD line.
2. Open the module’s three-dot menu → **Settings**. Change **HUD text** and toggle **Show HUD text**. The module stays enabled while the new setting controls the live line.
3. Under **HUD editor**, select **Preset HUD** and move it. **Preset HUD** is the unchanged widget label from the template. The placement is stored in the profile.
4. Close the menu and press **H** in the world to check the example’s **Test notification** binding. Disable **Example HUD** and confirm that the line and test shortcut both stop. If you also installed the original Preset, either rebind one copy’s **Test notification** setting or disable that copy while testing.

Use the **Developer** page to look for registration errors and inspect active module contributions. If your add-on fails to appear, check that the declared entrypoint class matches `addon_provider`, that the module ID begins with your `addon_id` plus `:`, and that Core and your add-on target the same Minecraft version.
