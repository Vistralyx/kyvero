# KYVERO Preset

[Deutsche Anleitung](README.de.md)

This Fabric starter mod registers one example module with KYVERO. Enable it from the Modules page, then open its settings to edit the HUD text, color, vertical offset and test shortcut. In a loaded world the module shows the HUD line and **H** sends a local test notification by default. Turning off the module removes both contributions.

The **Minecraft selectors** group demonstrates item, block and entity pickers, single and multiple choices, filter lists, inventory slots and numeric ranges. These sample choices illustrate profile-backed settings while the module's HUD behavior uses its existing text, color and offset settings.

## Build and install

Extract the template with the bundled `sdk-maven/` directory alongside `gradlew.bat`. Set `JAVA_HOME` to JDK 25 for any supported target or JDK 21 for Minecraft 1.21.11. Build one of `1.21.11`, `26.1`, `26.2` and `26.3` at a time.

```sh
sh gradlew -Pminecraft=1.21.11 build
```

In Windows PowerShell use `.\gradlew.bat '-Pminecraft=1.21.11' build`. Install Fabric for the exact target, its matching Fabric API, and the matching KYVERO Core JAR. Add `build/libs/kyvero-preset-0.1.1-mc1.21.11.jar` to that instance's `mods` folder. Choose the filename with your target version. Open the KYVERO menu with Right Shift by default.

In the Core source repository, publish the local SDK with the Core build and pass `-PkyveroSdk=/absolute/path/to/sdk-maven` when building this subproject. The downloadable template already contains the Maven SDK.

## Customize the template

1. In `gradle.properties`, give `addon_id`, `addon_group`, `addon_archive`, `addon_name` and `addon_author` values specific to your add-on. Change `addon_version` as part of your releases.
2. Move or rename the provider class as needed, update its package declaration, and set `addon_provider` to its fully qualified class name. The build inserts it under `kyvero:module_provider` in the mod metadata.
3. Change the module descriptor. The namespace before the colon in the module ID must match your mod ID. Keep the module path after the colon stable so saved settings continue to match. Update the name, description, author and version.
4. Replace the PNG and store it under `src/main/resources/assets/<mod-id>/icon.png`. Edit the `icon` path in `fabric.mod.json` and use the texture ID `<mod-id>:icon.png` in your descriptor.
5. Keep the SDK on `compileOnly`. Core provides the API definitions in-game. Choose the Minecraft target at build time with `-Pminecraft=...`. When upgrading SDKs, review `kyvero_sdk_version`, `kyvero_core_range` and the matching local Maven package.

Independent add-ons can coexist with unique mod IDs, module IDs and Java packages. Register callbacks through the activation's `ModuleScope`, use `scope.onClose(...)` for temporary state, and post worker results back to the client thread through `scope.execute(...)`.
