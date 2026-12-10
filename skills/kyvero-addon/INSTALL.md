# Install the KYVERO add-on skill

Use the entire `kyvero-addon` folder from `kyvero-addon-skill-0.1.1.zip`. Keep `SKILL.md`, `examples/` and `references/` together. Put a copy in the project scope of your add-on, or use the user scope for all local projects.

| Tool | Project directory | User directory | Invoke |
| --- | --- | --- | --- |
| OpenAI Codex | `.agents/skills/kyvero-addon/` | `~/.agents/skills/kyvero-addon/` | `$kyvero-addon` |
| Claude Code | `.claude/skills/kyvero-addon/` | `~/.claude/skills/kyvero-addon/` | `/kyvero-addon` |

Open the add-on working directory in the tool. A new session picks up the folder. The `~` paths are relative to the user directory on your system. [OpenAI skill directories and invocation](https://learn.chatgpt.com/docs/build-skills#where-codex-loads-local-skills) · [Claude Code skill directories and invocation](https://code.claude.com/docs/en/skills#choose-where-skills-load)

## Set up the add-on project

Extract `kyvero-preset-template-0.1.1.zip` from the same 0.1.1 distribution into a new directory. Inside, keep `sdk-maven/` next to the Gradle wrapper or set `-PkyveroSdk=/absolute/path/to/sdk-maven` when building. The separate `kyvero-sdk-0.1.1.zip` uses the Maven hierarchy directly. Select the game version with `-Pminecraft=<exact-version>`.

For a concrete example, use the following IDs and copy `examples/StatusProvider.java` into `src/main/java/example/status/StatusProvider.java`. Replace the original sample provider source and adjust these entries in `gradle.properties`.

```properties
addon_group=example.status
addon_archive=example-status
addon_version=0.1.1
addon_id=example_status
addon_name=Example Status
addon_author=Example author
addon_provider=example.status.StatusProvider
kyvero_sdk_version=0.1.1
kyvero_core_range=>=0.1.1 <0.2.0
```

Change `rootProject.name` in `settings.gradle`. Move the icon from `src/main/resources/assets/kyvero_preset/icon.png` into `src/main/resources/assets/example_status/icon.png`, keeping the old asset path out of the new add-on. In the template `fabric.mod.json`, update the `icon` and `description` fields. The wrapper expands `id`, `name`, `authors`, `entrypoints` and dependency versions from the selected build and `gradle.properties`. The module icon uses the `example_status:icon.png` resource ID. Adapt the English and German labels and module description in the Java source. Use `examples/fabric.mod.example.json` as an example of the resolved metadata, with 1.21.11 pins.

For a second distinct add-on, pick a different mod ID, namespace, package, module ID and archive name. Make both installer JARs available to the same Fabric game version. Compile with the JDK shown in [Versions and local SDK](references/versions.md).

```sh
./gradlew -Pminecraft=1.21.11 build
```

```powershell
.\gradlew.bat '-Pminecraft=1.21.11' build
```

The installable add-on JAR is in `build/libs/`. Install it in the chosen Minecraft instance's `mods` folder with the matching KYVERO Core and Fabric API. The SDK and sources are used for development. Restart Minecraft to load your JAR, open KYVERO and enable the module you registered.
