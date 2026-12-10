# Editable HUD widgets

Open **HUD** in KYVERO. The preview represents the current window's visible game area. It is available on the title screen and shows the samples supplied by installed add-ons. Select a rectangle and drag it to move it. **Next widget** selects a covered or hidden widget. With **Multi-select** enabled, click each widget to select it, then drag any selected widget. Clicking a selected widget without dragging removes it from the selection.

The scale buttons change the selected widgets by ten percentage points. The six alignment buttons anchor horizontally or vertically. **Lock** protects positions and scale. **Hide** removes the widget from the game HUD while keeping its placement accessible in the editor. **Reset** returns the selected widgets to their original positions. **Grid** displays guides. **Snap** snaps to screen edges, centers, nearby widgets, and the grid when it is visible.

Each profile stores widget placement, visibility, lock state, grid, snapping and compact rendering. The compact option reduces the presentation in smaller windows. A widget's stored position and configured scale stay available for a larger window. Removed add-ons' saved placements remain in the profile. Reinstalling an add-on with the same stable IDs restores their use.

## Registering a widget

Use the stable module ID and a short widget ID. Declare display metadata during the provider call and attach the renderer during activation. The `HudWidget` descriptor contains sample text, a local width and height in Minecraft GUI units, and a default placement. Anchor offsets are fractions of the visible screen's width and height. In this example, the default moves the widget right by 2% and down by 3% from the top-left corner.

```java
HudWidget status = new HudWidget(
        "status", Label.of("Status", "Status"), 120, 25,
        new HudPlacement(HudAnchor.TOP_LEFT, 0.02, 0.03, 1, true, false),
        List.of(new HudWidget.PreviewText(4, 6, Label.of("Ready", "Bereit"), 0xFFEDE9FF))
);

registry.register(descriptor, List.of(), (context, scope) -> {
    scope.onHudWidget(status.id(), hud -> {
        String text = context.german() ? "Bereit" : "Ready";
        hud.text(4, 6, text, 0xFFEDE9FF);
    });
});
registry.registerHudWidget(descriptor.id(), status);
```

The editor uses the static `PreviewText` payload. Live renderers execute on the client thread during an open activation with a loaded player, and only while the widget is visible. The `Hud` supplied to a managed widget uses coordinates relative to its top-left corner. Its `width()` and `height()` report the dimensions in the declaration. Minecraft's HUD draw pipeline clips the widget to that box and applies the profile's translation and effective scale.

The activation scope removes the renderer on module shutdown. Existing `scope.onHud(...)` callbacks continue to receive the whole game HUD in its original coordinates. Add-ons can migrate individual overlays to `onHudWidget` when they have fixed bounds and sample content to expose in the editor.
