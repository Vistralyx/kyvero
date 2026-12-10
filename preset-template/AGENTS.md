# KYVERO add-on guidance

- Pick an exact `-Pminecraft` target from `versions.properties` and use the SDK for that target.
- Keep `dev.kyvero:kyvero-api` as `compileOnly`. Assign unique and stable mod and module IDs and update the `kyvero:module_provider` class name in `gradle.properties`.
- Register function callbacks in the activation's `ModuleScope`. Test that turning the module off stops its HUD, keys and other managed work.
- For a new module, install the matching `kyvero-addon-skill-0.1.0.zip` and invoke `$kyvero-addon` in Codex. The skill package includes the installation and verification instructions.
