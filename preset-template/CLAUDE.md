# KYVERO add-on guidance

For new add-ons, install `kyvero-addon-skill-0.1.0.zip` following the included `INSTALL.md` and invoke `/kyvero-addon`. Build for one exact Minecraft version with the matching SDK. Keep gameplay callbacks in `ModuleScope` and verify discovery and cleanup with the add-on in its own Fabric JAR.
