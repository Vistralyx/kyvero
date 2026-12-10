# KYVERO 0.1.2 build and test report

KYVERO Core and Preset run on the Minecraft client with Fabric. This preview includes exact builds for Minecraft 1.21.11, 26.1, 26.2 and 26.3. The provider API remains 0.1.1. The released SDK and Preset use the 0.1.2 artifact version.

## GUI changes

- Menu text uses a Minecraft font raster sized for the framebuffer and aligns to physical pixels. Width checks and drawing use the same style and raster. Focused text fields are clipped to their own bounds.
- The Modules page keeps the heading and search visible in a small window. Module cards use wider columns and wrap their descriptions.
- Built-in palettes use cyan and blue. Older built-in palette values migrate when loaded. User colors, profiles and layout choices are preserved.
- The original 2096 × 2096 KYVERO mod icon appears in the sidebar and remains the Fabric mod icon.

## Automated checks

The release verifier checks the Fabric metadata, per-target class format, icon entries, SDK package contents, and matching Core/Preset dependencies. Core's test suite covers older config and provider loading, runtime and profile behavior, HUD checks, module services, and diagnostics. The standalone Preset build is checked separately against the packaged SDK.

See the [build matrix](build-matrix.md) for Fabric Loader, Fabric API, and Java requirements. Use the `SHA256SUMS.txt` file shipped with the release to verify downloads.

## Results in Minecraft

- **Minecraft 1.21.11, Windows OpenGL, 640 × 420:** Final Core passed with Fabric API alone and with the matching Preset. Checked the menu, focused search, keyboard navigation, theme switching and menu-key remapping. With Preset, the HUD editor, item picker, world HUD, function shortcut and automatic world profile also passed.
- **Minecraft 26.3, Windows SDL/OpenGL, 640 × 420:** Core and Preset opened the menu and the in-game fixture passed search, themes, key rebinding, HUD editing and the item picker. This capture used the same visuals as the release build. A Core-only instrumented start on the test host exited during resource loading, before opening the menu.
- **Minecraft 26.1 and 26.2:** Core, the separate Preset, and SDK passed the release build and archive checks.
