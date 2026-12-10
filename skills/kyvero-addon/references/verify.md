# Verify the add-on

1. Build outside the Core checkout with the wrapper, exact Minecraft target and supplied SDK directory. Inspect `fabric.mod.json`, the provider class, the icon path and the Java class major. Check that the installer JAR contains the add-on only and has no `dev/kyvero/api` classes or bundled Core JAR.
2. Start Fabric with the matching Minecraft, Fabric API and Core. Open the menu and verify discovery of the expected module IDs and initial disabled state. The Add-on and Core must remain separate JARs.
3. Enable the add-on, apply typed settings and exercise its feature in a world. Open a focused text editor in KYVERO and check that typing a bound key doesn't fire the feature.
4. Disable the add-on and exercise the same keys and events. Check the absence of HUD contributions, function callbacks, stale scheduled results and held inputs. Repeated enable/disable, leaving a world, and restarting Minecraft should preserve the documented behavior.
5. Confirm that a second add-on with distinct IDs appears alongside the first and that the management shortcut can re-enable a disabled module. If appropriate, inject a controlled callback failure and check the module's status and logs in your test instance.

Record exact versions, JAR name and checksum, what ran in Minecraft, and what was only compiled or inspected. Include installation steps for the verified target. State any unreproduced requirement.
