# KYVERO repository guidance

- Share Minecraft-neutral contracts through `dev.kyvero.api`. Keep version-sensitive Minecraft interaction in the Core adapters.
- Preserve documented dependency pins, Fabric metadata, persisted IDs and the single runtime copy of the API.
- For an add-on task, use the canonical [kyvero-addon skill](skills/kyvero-addon/SKILL.md) and start from the Preset Template. [Install the skill in Codex](skills/kyvero-addon/INSTALL.md).
- Consult the [build matrix](docs/build-matrix.md). Describe compilation, client starts and visual checks with their exact tested versions.
