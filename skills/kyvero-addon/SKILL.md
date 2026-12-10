---
name: kyvero-addon
description: Build, port, or verify a separate Fabric add-on that registers modules in KYVERO. Use the KYVERO Preset template and exact Minecraft SDK target for integrations with KYVERO Core.
---

# Build a KYVERO add-on

1. Establish the exact Minecraft target and KYVERO Core/API release. Read [Versions and local SDK](references/versions.md). Use the matching SDK Maven artifact bundled with the release.
2. Start from the standalone KYVERO Preset Template. [Installation and source layout](INSTALL.md) identifies the release files and all identity changes. Set a unique Fabric mod ID, Java package, provider class, module ID and assets namespace. Keep the module namespace identical to the Fabric mod ID.
3. Use Fabric's `kyvero:module_provider` entrypoint and `ModuleProvider.registerModules`. `ModuleRegistry.register` receives a `ModuleDescriptor`, typed settings and the `FeatureModule`. Use the declarations and source in [API reference](references/api.md) and [StatusProvider.java](examples/StatusProvider.java).
4. Register feature contributions inside `FeatureModule.activate` with `ModuleScope`. Use the scope for tick, world, HUD and function keys. Reserve the management shortcut for toggling the entire module. Release external subscriptions, held inputs and transient state with `onClose`, and deliver any asynchronous result through that activation's `scope.execute`. Minecraft accesses and scope callbacks run on the client thread. If a Mixin is unavoidable, guard its modifying branch with `ModuleRegistry.isActive(id)` and release any state it owns through the same lifecycle.
5. On API 0.1.1 use [HUD widgets and Minecraft selectors](references/widgets-selectors.md) for movable displays, sample data and stable registry IDs. Profile switches can reopen a scope with different settings, so read values from the new context. Use [module collaboration](references/collaboration.md) for a shared service, a prerequisite or exclusive input/action claims.
6. Run the wrapper in the standalone project and inspect the resulting JAR and metadata. Install it alongside Fabric API and the matching Core, check automatic discovery from the separate JAR, and exercise behavior and cleanup. Use **Developer** in KYVERO to inspect module state and preview a locally copyable diagnostic. Record what you actually tested using the [verification checklist](references/verify.md).

The final handoff includes the installable add-on JAR, exact installation steps and the observed integration results. Report build, static inspection and Minecraft checks individually.

For modules that exchange data or coordinate input, use the [service and claims contracts](references/collaboration.md). Exercise absent, inactive and incompatible providers, then inspect the module's status in the Developer area.

Example request: “Erstelle mit dem KYVERO-Skill ein Modul namens Statuszeile für Minecraft 1.21.11 mit verschiebbarer HUD-Anzeige, Textfarbe, Gegenstandsauswahl und einem Funktionskürzel für eine lokale Testbenachrichtigung.”
