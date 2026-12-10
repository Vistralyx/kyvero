# Contributing to KYVERO

Both English and German reports are welcome. For bugs, include the exact versions of Minecraft, Fabric Loader, Fabric API and KYVERO, plus the active render backend and GUI scale when relevant. Share reproducible steps and the relevant log excerpt with personal details removed.

Use the Gradle wrapper and the JDK from the build matrix. A Core change should build for every affected target. For a renderer or input change, test in Minecraft as well and record the renderer, window size and scaling. For a lifecycle change, check repeated toggles, an exception during activation, and a return to the title screen. For an SDK change, check the fresh standalone Preset build using the published local artifacts.

Keep public API changes documented. Settings keys and module IDs are persisted, so account for migration when changing them. Place Minecraft-specific calls in adapters, keep translation keys consistent across German and English, and keep gameplay examples in separate add-ons.

Use original assets or record the licenses of included assets. The repository uses the MIT license. Releases require a versioned binary, a test record and checksums. Publication is a separate maintainer action.
