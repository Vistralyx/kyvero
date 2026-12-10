# Rendering and input

## Coordinates and layout

`Viewport.fit` defines the conversion between KYVERO design units and Minecraft GUI coordinates. The reference panel is 1040 × 720 design units at 1920 × 1080. The framebuffer dimensions determine the target physical size. Minecraft's GUI scale converts that target into GUI units. Both pointer events and rendered elements use the same `Viewport`. The input path uses the inverse conversion. Layout narrows and becomes scrollable as the available area shrinks. The panel occupies up to approximately 90% of the framebuffer along each axis.

`KyveroMenu` builds the focus order and hit targets from the same shapes that it draws. Rounded targets reject clicks outside their visible corners. Scroll regions share their viewport rectangle with hit testing, and the native canvas rounds scissor boundaries outward to cover fractional GUI pixels. The rounded panel contains its rectangular scroll region in the interior, leaving padding between the content and the outer corners. The result list extracts only visible module rows plus one row of overscan on either side.

## Render paths

| Minecraft | Menu adapter | Input adapter |
| --- | --- | --- |
| 1.21.11 | `GuiGraphics` with a `GuiRenderState` accessor | Vanilla InputConstants and GLFW-backed events |
| 26.1 | `GuiGraphicsExtractor` with the relocated GUI state types | Vanilla InputConstants, GLFW-backed events and native text focus |
| 26.2 | `GuiGraphicsExtractor` through Minecraft's Blaze3D GUI pipeline | Vanilla InputConstants and GLFW-backed events |
| 26.3 | The same UI extraction with RenderPearl's pipeline type | SDL-backed InputConstants, native EditBox focus and SDL text input |

`RoundedMesh` submits position-and-color quads through Minecraft's GUI pipeline. It clamps radii and gives each rounded edge an interpolated alpha fringe one framebuffer pixel wide. Border and focus geometry follow the same shape. The menu darkens the title panorama or world. Minecraft loads pre-baked Source Sans 3 Semibold glyphs for each supported menu font size and supplies its default glyphs for other characters. Each label is anchored to the framebuffer pixel grid and uses a nominal text size of at least 12 framebuffer pixels. The canvas uses the same glyph advances and scale for drawing and measuring text. To regenerate the checked-in bitmap resources after updating the font, run `python scripts/bake_menu_fonts.py` with Pillow installed.

`NativeCanvas` pairs each pose or scissor push with a pop. An exception during extraction unwinds the scissor stack through `AutoCloseable`. Menu geometry is emitted per frame and owns no persistent framebuffer or shader handles. An add-on icon resolves on demand against the current resource manager. The per-menu cache keeps up to 96 entries, including missing icons. It releases its owned textures on eviction, when the resource manager changes and when the screen closes.

Use the [build and test report](build-test.md) for renderer combinations and viewport sizes verified in a running client.

## Input and focus

The central binding service persists portable keyboard or mouse names. Each target converts between those names and its GLFW or SDL events through Minecraft's InputConstants. The menu binding is registered in the player's Minecraft Controls. It is also editable in the KYVERO shortcuts page alongside activation shortcuts and module key settings. Conflict labels come from both KYVERO bindings and Minecraft Controls bindings. Activation shortcuts can turn a module on. Core dispatches function shortcuts for active registrations during gameplay when the player has closed open screens.

Tab and Shift+Tab traverse visible targets. Enter activates a target, Escape dismisses the active dialog or editor, and the mouse wheel scrolls the current content region. Page Up and Page Down also scroll the region when the keyboard focus is outside an editor. The vanilla EditBox owns selection, paste and text input. Presses and repeats go to the focused text editor or binding capture before Minecraft can handle global shortcuts. The platform's text-input lifecycle still receives native focus changes.

- [Fabric for Minecraft 1.21.11](https://fabricmc.net/2025/12/05/12111.html)
- [Fabric for Minecraft 26.1](https://fabricmc.net/2026/03/14/261.html)
- [Fabric for Minecraft 26.2](https://fabricmc.net/2026/06/15/262.html)
- [Fabric for Minecraft 26.3](https://fabricmc.net/2026/09/15/263.html)
