package dev.kyvero.core.ui;

import dev.kyvero.api.Key;
import dev.kyvero.api.ModuleDescriptor;
import dev.kyvero.api.ModuleInfo;
import dev.kyvero.api.ModuleProvider;
import dev.kyvero.api.ModuleState;
import dev.kyvero.api.NumericRange;
import dev.kyvero.api.RegistryFilter;
import dev.kyvero.api.RegistryKind;
import dev.kyvero.api.Setting;
import dev.kyvero.api.SettingsWidget;
import dev.kyvero.core.KyveroRuntime;
import dev.kyvero.core.config.Appearance;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

public final class KyveroMenu {
    public interface Host {
        String keyName(Key key);
        void focusEditor(UiRect bounds, String initial, int limit, Consumer<String> changed);
        void repositionEditor(UiRect bounds);
        void clearEditor();
        void drawEditor();
        void close();
        void openLink(String url);
        void openFolder(Path path);
        String versions();
        default List<RegistryEntry> registryEntries(RegistryKind kind, boolean german) { return List.of(); }
        default String inventoryItem(int index) { return ""; }
        default void copyText(String value) {
            throw new UnsupportedOperationException("Clipboard is unavailable");
        }
    }

    private enum Page { MODULES, APPEARANCE, SHORTCUTS, PROFILES, INFORMATION, HUD_EDITOR, DEVELOPER }
    private enum DialogType { ACTIONS, SETTINGS, DETAILS, KEY, TEXT, COLOR, CONFIRM, SELECTOR }
    private static final Page[] PAGES = Page.values();

    private record Dialog(DialogType type, String title, String detail, Consumer<String> accept,
                          Consumer<Key> bind, Consumer<Integer> color, int maxLength) {}
    private record Field(String value, int limit, Consumer<String> changed) {}
    private record Shortcut(ModuleInfo module, Setting<?> setting) {}
    private record Target(String id, UiRect box, double radius, UiRect clip, String tooltip,
                          Runnable action, DoubleConsumer slide, Field field) {
        boolean hits(double x, double y) {
            return (clip == null || clip.contains(x, y)) && box.contains(x, y, radius);
        }
    }

    private final KyveroRuntime runtime;
    private final Host host;
    private final HudEditor hudEditor;
    private final DeveloperPanel developer;
    private final AutomaticProfilesPanel automaticProfiles;
    private final List<Target> targets = new ArrayList<>();
    private final long opened = System.nanoTime();
    private List<ModuleInfo> indexedModules = List.of();
    private List<Shortcut> shortcutRows = List.of();

    private Page page = Page.MODULES;
    private Dialog dialog;
    private Dialog selectorParent;
    private double selectorParentScroll;
    private SettingPicker picker;
    private String selectedModule;
    private String focus = "";
    private String editor = "";
    private String hint = "";
    private String search = "";
    private String activity = "all";
    private String category = "all";
    private String sort = "name";
    private boolean favorites;
    private String dialogValue = "";
    private String dialogError = "";
    private int dialogColor;
    private String status = "";
    private double scroll;
    private double dialogScroll;
    private double scrollLimit;
    private double dialogScrollLimit;
    private Target dragging;
    private double mouseX;
    private double mouseY;

    private UiCanvas canvas;
    private Viewport viewport;
    private UiRect clip;
    private UiRect scrollArea;
    private Appearance appearance;
    private int text;
    private int mute;
    private int accent;
    private int background;
    private int surface;
    private int card;
    private int border;
    private int danger;
    private double radius;

    public KyveroMenu(KyveroRuntime runtime, Host host) {
        this.runtime = runtime;
        this.host = host;
        hudEditor = new HudEditor(runtime);
        developer = new DeveloperPanel(runtime, host);
        automaticProfiles = new AutomaticProfilesPanel(runtime);
    }

    UiCanvas canvas() { return canvas; }
    double scrollOffset() { return scroll; }
    void resetScroll() { scroll = 0; }

    public void draw(UiCanvas painter, double guiMouseX, double guiMouseY) {
        canvas = painter;
        Viewport view = painter.viewport();
        viewport = view;
        mouseX = view.designX(guiMouseX);
        mouseY = view.designY(guiMouseY);
        targets.clear();
        clip = null;
        hint = "";
        derivePalette();
        canvas.shade(alpha(0xff040a13, appearance.dim()));
        int width = view.width();
        int height = view.height();
        UiRect panel = new UiRect(0, 0, width, height);
        double opening = appearance.animations() && !appearance.reducedMotion()
                ? Math.clamp((System.nanoTime() - opened) / 150_000_000.0 * appearance.speed(), 0, 1) : 1;

        for (int step = 3; step > 0; step--) {
            canvas.rounded(new UiRect(-step * 3, 5 - step * 2, width + step * 6, height + step * 5),
                    radius + step * 3, alpha(0xff000000, .12 * appearance.shadow()));
        }
        boolean narrow = width < 805;
        int side = narrow ? 60 : 204;
        int pad = appearance.compact() ? 16 : 24;
        if (width < 620) pad = 12;
        canvas.rounded(panel, radius, alpha(surface, appearance.opacity()));
        canvas.pushClip(new UiRect(0, 0, side, height));
        canvas.rounded(panel, radius, alpha(blend(surface, background, .60), appearance.opacity()));
        canvas.popClip();
        canvas.stroke(panel, radius, 1, border);

        drawNavigation(side, height, narrow);
        int divider = drawHeader(side, width, pad);
        canvas.rounded(new UiRect(side + pad, divider, (width - side - pad * 2) * (1 - Math.pow(1 - opening, 3)), 1), 0,
                blend(border, accent, .30));

        int contentY = divider + 15;
        UiRect content = new UiRect(side + pad, contentY, width - side - pad * 2, Math.max(0, height - contentY - 25));
        switch (page) {
            case MODULES -> drawModules(content);
            case APPEARANCE -> drawAppearance(content);
            case SHORTCUTS -> drawShortcuts(content);
            case PROFILES -> {
                if (automaticProfiles.visible()) automaticProfiles.draw(this, content);
                else drawProfiles(content);
            }
            case INFORMATION -> drawInformation(content);
            case HUD_EDITOR -> hudEditor.draw(this, content);
            case DEVELOPER -> developer.draw(this, content);
        }
        if (!status.isEmpty() && dialog == null) {
            clippedText(status, side + pad, height - 21, 12, mute, content.width());
        }
        if (dialog != null) drawDialog(view);
        if (!editor.isEmpty()) {
            Target edited = find(editor);
            if (edited == null) clearEditor();
            else {
                host.repositionEditor(edited.box.inset(3));
                if (edited.clip != null) canvas.pushClip(edited.clip);
                host.drawEditor();
                if (edited.clip != null) canvas.popClip();
            }
        }
        if (!hint.isEmpty() && dragging == null) drawTooltip(view);
        canvas = null;
    }

    private void derivePalette() {
        appearance = runtime.config().appearance();
        text = appearance.text();
        accent = appearance.accent();
        background = appearance.background();
        surface = appearance.surface();
        border = appearance.border();
        boolean light = channelAverage(surface) > .6;
        card = blend(surface, text, light ? .045 : .075);
        mute = blend(text, surface, .22);
        danger = light ? 0xff9b243e : 0xffff9aaf;
        radius = switch (appearance.shape()) {
            case "square" -> 0;
            case "subtle" -> appearance.radius() * .52;
            default -> appearance.radius();
        };
    }

    private void drawNavigation(int side, int height, boolean narrow) {
        UiRect logo = new UiRect(narrow ? 12 : 19, 19, 36, 36);
        if (!canvas.texture("kyvero:mod-icon.png", logo)) {
            canvas.rounded(logo, widgetRadius(10), accent);
            center("K", logo, 21, contrastText(accent));
        }
        if (!narrow) {
            if (!canvas.texture("kyvero:wordmark.png", new UiRect(63, 24, 122, 20.5))) {
                canvas.text("KYVERO", 63, 23, 23, text);
            }
            clippedText(tr("Your mods. Your menu.", "Deine Mods. Dein Menü."), 20, 59, 12, mute, side - 39);
        }
        canvas.rounded(new UiRect(side, 19, 1, height - 38), 0, border);
        int spacing = Math.clamp((height - 105) / PAGES.length, 22, 42);
        int buttonHeight = spacing - 5;
        for (int i = 0; i < PAGES.length; i++) {
            Page item = PAGES[i];
            UiRect row = new UiRect(narrow ? 8 : 13, 78 + spacing * i, side - (narrow ? 16 : 26), buttonHeight);
            Runnable navigate = () -> {
                if (page == Page.HUD_EDITOR && item != page) hudEditor.clear();
                if (item == Page.PROFILES && page != item) automaticProfiles.hide();
                page = item;
                scroll = 0;
                status = "";
            };
            Target target = register("nav-" + item, row, widgetRadius(9), narrow ? pageName(item) : "", navigate, null, null);
            boolean selected = page == item;
            int fill = selected ? blend(card, accent, .20) : blend(surface, background, .60);
            drawTarget(target, fill, selected ? blend(border, accent, .57) : 0);
            if (selected) {
                canvas.rounded(new UiRect(row.x() + 2, row.y() + 5, 2, row.height() - 10), 1, accent);
            }
            double iconX = row.x() + (narrow ? 14 : 12);
            drawPageIcon(item, iconX, row.y() + (buttonHeight - 16) / 2d, selected ? accent : mute);
            if (!narrow) clippedText(pageName(item), iconX + 30, row.y() + (buttonHeight - 14) / 2d,
                    14, selected ? text : mute, row.right() - iconX - 36);
        }
        if (!narrow && height > 400) canvas.text("KYVERO CORE  /  " + KyveroRuntime.VERSION, 24, height - 26, 10, mute);
    }

    private int drawHeader(int side, int width, int pad) {
        UiRect close = new UiRect(width - pad - 30, 16, 30, 30);
        button("close", close, "×", tr("Close (Esc)", "Schließen (Esc)"), host::close, false);
        int left = side + pad;
        double available = close.x() - left - 12;
        if (page == Page.MODULES && available < 490) {
            clippedText(pageName(page), left, 16, 25, text, available);
            field("search", new UiRect(left, 52, width - left - pad, 34), search,
                    tr("Search modules", "Module suchen"), 160, this::searchChanged);
            return 98;
        }
        double searchWidth = page == Page.MODULES ? Math.min(290, available * .49) : 0;
        double titleWidth = searchWidth > 0 ? available - searchWidth - 14 : available;
        clippedText(pageName(page), left, 16, 25, text, titleWidth);
        clippedText(pageSubtitle(page), left, 44, 13, mute, titleWidth);
        if (page == Page.MODULES) {
            field("search", new UiRect(close.x() - searchWidth - 12, 16, searchWidth, 36), search,
                    tr("Search name, ID, tags…", "Name, ID, Tags suchen…"), 160, this::searchChanged);
        }
        return 68;
    }

    private void drawModules(UiRect body) {
        boolean stacked = body.width() < 610;
        double groupWidth = stacked ? body.width() : body.width() * .62;
        double unit = groupWidth / 3;
        String categoryLabel = category.equals("all") ? tr("All categories", "Alle Kategorien") : category;
        button("status-filter", new UiRect(body.x(), body.y(), unit - 6, 32), activityLabel(),
                tr("Change activity filter", "Statusfilter wechseln"),
                () -> { activity = next(List.of("all", "active", "inactive"), activity); scroll = 0; }, false);
        button("category-filter", new UiRect(body.x() + unit, body.y(), unit - 6, 32), categoryLabel,
                tr("Change category", "Kategorie wechseln"), this::cycleCategory, false);
        button("sort-filter", new UiRect(body.x() + 2 * unit, body.y(), unit - 6, 32), sortLabel(),
                tr("Change sort order", "Sortierung wechseln"),
                () -> { sort = next(List.of("name", "id", "category"), sort); scroll = 0; }, false);
        double nextX = stacked ? body.x() : body.x() + groupWidth;
        double nextY = body.y() + (stacked ? 36 : 0);
        double remaining = body.right() - nextX;
        button("favorites", new UiRect(nextX, nextY, remaining / 2 - 3, 32),
                favorites ? tr("★ Favorites", "★ Favoriten") : tr("☆ Favorites", "☆ Favoriten"),
                tr("Show only favorites", "Nur Favoriten anzeigen"), () -> { favorites = !favorites; scroll = 0; }, favorites);
        button("view", new UiRect(nextX + remaining / 2 + 3, nextY, remaining / 2 - 3, 32),
                appearance.list() ? tr("List", "Liste") : tr("Cards", "Karten"),
                tr("Switch between cards and list", "Zwischen Karten und Liste wechseln"),
                () -> { update("list", !appearance.list()); scroll = 0; }, false);

        List<ModuleInfo> matches = runtime.catalog().query(search, category, activity, favorites, german(), sort);
        int total = runtime.moduleCount();
        double top = nextY + 36;
        String count = matches.size() == total ? trn(total, "module", "modules", "Modul", "Module")
                : tr(matches.size() + " of " + total + " modules", matches.size() + " von " + total + " Modulen");
        canvas.text(count, body.x(), top + 5, 12, mute);
        UiRect visible = new UiRect(body.x(), top + 24, body.width(), Math.max(0, body.bottom() - top - 24));
        if (matches.isEmpty()) {
            scrollArea = visible;
            scrollLimit = 0;
            drawEmpty(visible, total == 0);
            return;
        }
        int gap = appearance.compact() ? 7 : 12;
        int columns = appearance.list() ? 1 : Math.max(1, (int) ((visible.width() + gap) / 300));
        int rowHeight = appearance.list() ? (appearance.compact() ? 55 : 62) : (appearance.compact() ? 102 : 112);
        int step = rowHeight + gap;
        int rows = (matches.size() + columns - 1) / columns;
        beginScroll(visible, rows * step - gap, false);
        double columnWidth = (visible.width() - 9 - (columns - 1) * gap) / columns;
        int first = Math.max(0, (int) (scroll / step) - 1);
        int last = Math.min(rows, (int) Math.ceil((scroll + visible.height()) / step) + 1);
        for (int row = first; row < last; row++) {
            for (int column = 0; column < columns; column++) {
                int index = row * columns + column;
                if (index >= matches.size()) break;
                drawModule(matches.get(index), new UiRect(visible.x() + column * (columnWidth + gap),
                        visible.y() + row * step - scroll, columnWidth, rowHeight));
            }
        }
        endScroll(visible, false);
    }

    private void drawEmpty(UiRect area, boolean noModules) {
        if (area.height() < 25) return;
        canvas.pushClip(area);
        canvas.rounded(area, widgetRadius(14), blend(card, background, .20));
        canvas.stroke(area, widgetRadius(14), 1, border);
        double centerX = area.x() + area.width() / 2;
        double centerY = area.y() + area.height() / 2;
        if (area.height() >= 115) {
            UiRect symbol = new UiRect(centerX - 25, centerY - 57, 50, 48);
            canvas.rounded(symbol, widgetRadius(12), withOpacity(accent, .17));
            canvas.stroke(symbol, widgetRadius(12), 1, withOpacity(accent, .54));
            drawPageIcon(Page.MODULES, centerX - 8, centerY - 41, accent);
        }
        centerClipped(noModules ? tr("No modules installed yet", "Noch keine Module installiert")
                : tr("No matching modules", "Keine passenden Module"), area, centerY + (area.height() >= 115 ? 2 : -10), 18, text);
        if (area.height() >= 54) {
            centerClipped(noModules ? tr("Add a compatible KYVERO add-on to mods/.", "Lege ein kompatibles KYVERO-Add-on in mods/ ab.")
                    : tr("Try a different search or clear the filters.", "Ändere die Suche oder leere die Filter."),
                    area, centerY + 25, 12, mute);
            if (noModules && area.height() > 99) centerClipped(tr("Restart Minecraft to load it.", "Starte Minecraft neu, um es zu laden."), area, centerY + 41, 12, mute);
        }
        canvas.popClip();
    }

    private void drawModule(ModuleInfo info, UiRect box) {
        ModuleDescriptor descriptor = info.descriptor();
        String id = descriptor.id();
        ModuleState state = runtime.state(id);
        boolean list = appearance.list();
        double corner = widgetRadius(14);
        canvas.rounded(box, corner, card);
        canvas.stroke(box, corner, 1, state == ModuleState.ERROR ? danger : border);
        UiRect icon = new UiRect(box.x() + 11, box.y() + 11, 34, 34);
        canvas.rounded(icon, widgetRadius(8), withOpacity(accent, .15));
        boolean drawn = !descriptor.icon().isBlank() && canvas.texture(descriptor.icon(), icon.inset(4));
        if (!drawn) drawPageIcon(Page.MODULES, icon.x() + 9, icon.y() + 9, accent);
        double titleX = icon.right() + 9;
        double controlsX = box.right() - 105;
        double titleSpace = (list ? controlsX : box.right() - 13) - titleX;
        String name = descriptor.name().get(german());
        String summary = descriptor.description().get(german());
        clippedText(name, titleX, box.y() + 11, 16, text, titleSpace);
        if (list) clippedText(summary, titleX, box.y() + 32, 12, mute, titleSpace);
        else {
            List<String> lines = wrapped(summary, 13, titleSpace);
            for (int line = 0; line < Math.min(2, lines.size()); line++) {
                String label = lines.get(line) + (line == 1 && lines.size() > 2 ? "…" : "");
                clippedText(label, titleX, box.y() + 31 + line * 16, 13, mute, titleSpace);
            }
        }
        if (clip.contains(mouseX, mouseY) && new UiRect(titleX, box.y() + 9, Math.max(0, titleSpace), list ? 38 : 54).contains(mouseX, mouseY)) {
            if (canvas.textWidth(name, 16) > titleSpace || canvas.textWidth(summary, list ? 12 : 13) > titleSpace) hint = name + " · " + summary;
        }
        double controlY = list ? box.y() + (box.height() - 26) / 2 : box.bottom() - 35;
        boolean active = state == ModuleState.ACTIVE;
        boolean requested = runtime.activationRequested(id);
        boolean waiting = requested && !active && state != ModuleState.ERROR;
        String stateLabel = waiting ? tr("Waiting for service", "Wartet auf Dienst") : stateLabel(state);
        if (!list) clippedText(stateLabel, box.x() + 13, controlY + 7, 11,
                state == ModuleState.ERROR ? danger : active ? accent : mute, controlsX - box.x() - 19);
        boolean starred = runtime.favorite(id);
        button(id + "/favorite", new UiRect(controlsX, controlY, 26, 26), starred ? "★" : "☆",
                tr("Toggle favorite", "Favorit umschalten"), () -> runtime.setFavorite(id, !starred), starred);
        toggle(id + "/enable", new UiRect(controlsX + 31, controlY + 3, 37, 20), requested,
                stateLabel, () -> runtime.setEnabled(id, !requested));
        button(id + "/menu", new UiRect(controlsX + 73, controlY, 25, 26), "⋯",
                tr("Module actions", "Modulaktionen"), () -> moduleActions(info), false);
    }

    private void drawAppearance(UiRect body) {
        beginScroll(body, 19 * 42 + 54, false);
        double top = body.y() - scroll;
        UiRect row = new UiRect(body.x(), top, body.width() - 9, 37);
        rowLabel(row, tr("Theme", "Theme"), "", false);
        String themeName = switch (appearance.theme()) {
            case "graphite" -> tr("Ice Blue", "Eisblau");
            case "midnight" -> tr("Deep Blue", "Tiefblau");
            case "light" -> tr("Light Blue", "Hellblau");
            default -> tr("Custom", "Benutzerdefiniert");
        };
        button("appearance-theme", rowAction(row), themeName, tr("Choose a theme", "Ein Theme auswählen"),
                () -> update("theme", next(List.of("graphite", "midnight", "light", "custom"),
                        runtime.config().appearance().theme())), true);
        row = advance(row);
        colorRow(row, "accent", tr("Accent", "Akzent"), appearance.accent()); row = advance(row);
        colorRow(row, "background", tr("Background", "Hintergrund"), appearance.background()); row = advance(row);
        colorRow(row, "surface", tr("Surface", "Fläche"), appearance.surface()); row = advance(row);
        colorRow(row, "text", tr("Text", "Text"), appearance.text()); row = advance(row);
        colorRow(row, "border", tr("Outline", "Rahmen"), appearance.border()); row = advance(row);

        rowLabel(row, tr("Corners", "Formprofil"), "", false);
        String shape = switch (appearance.shape()) {
            case "square" -> tr("Square", "Eckig");
            case "subtle" -> tr("Subtle", "Dezent");
            default -> tr("Soft", "Weich gerundet");
        };
        button("appearance-shape", rowAction(row), shape, tr("Change corner profile", "Formprofil wechseln"),
                () -> update("shape", next(List.of("square", "subtle", "soft"), appearance.shape())), false);
        row = advance(row);
        sliderRow(row, "radius", tr("Corner radius", "Radius"), appearance.radius(), 0, 32, true); row = advance(row);
        sliderRow(row, "scale", tr("UI scale", "UI-Skalierung"), appearance.scale(), .75, 1.6, false); row = advance(row);
        flagRow(row, "compact", tr("Compact spacing", "Kompakte Abstände"), appearance.compact()); row = advance(row);
        flagRow(row, "list", tr("List view", "Listenansicht"), appearance.list()); row = advance(row);
        flagRow(row, "animations", tr("Animations", "Animationen"), appearance.animations()); row = advance(row);
        flagRow(row, "reducedMotion", tr("Reduced motion", "Bewegung reduzieren"), appearance.reducedMotion()); row = advance(row);
        sliderRow(row, "speed", tr("Animation speed", "Animationsgeschwindigkeit"), appearance.speed(), .5, 2, false); row = advance(row);
        sliderRow(row, "dim", tr("Backdrop dimming", "Hintergrundabdunklung"), appearance.dim(), 0, .9, false); row = advance(row);
        sliderRow(row, "opacity", tr("Panel opacity", "Deckkraft des Panels"), appearance.opacity(), .45, 1, false); row = advance(row);
        sliderRow(row, "shadow", tr("Shadow strength", "Schattenstärke"), appearance.shadow(), 0, 1, false); row = advance(row);

        rowLabel(row, tr("Language", "Sprache"), "", false);
        String language = switch (appearance.language()) {
            case "de" -> "Deutsch";
            case "en" -> "English";
            default -> tr("Game language", "Spielsprache");
        };
        button("appearance-language", rowAction(row), language, "", () -> update("language",
                next(List.of("en", "de", "game"), appearance.language())), false);
        row = advance(row);
        button("appearance-reset", row, tr("Reset theme", "Theme zurücksetzen"), "", () -> confirm(
                tr("Reset theme?", "Theme zurücksetzen?"), tr("Restore the Graphite palette.", "Stellt die Graphite-Farben wieder her."),
                runtime.config()::resetTheme), false);
        endScroll(body, false);
    }

    private void colorRow(UiRect row, String id, String label, int value) {
        if (!relevant(row)) return;
        rowLabel(row, label, "", false);
        UiRect action = rowAction(row);
        button("appearance-" + id, action, hex(value), tr("Edit color and alpha", "Farbe und Alpha bearbeiten"),
                () -> colorDialog(label, value, color -> update(id, color)), false);
        if (row.width() > 425) canvas.rounded(new UiRect(action.x() - 26, action.y() + 4, 17, 17), widgetRadius(4), value);
        resetAction(row, id);
    }

    private void sliderRow(UiRect row, String id, String label, double value, double min, double max, boolean integer) {
        if (!relevant(row)) return;
        rowLabel(row, label, "", false);
        slider("appearance-" + id, rowAction(row), value, min, max, integer, next -> {
            if (integer) update(id, (int) Math.round(next));
            else update(id, Math.round(next * 100) / 100d);
        });
        resetAction(row, id);
    }

    private void flagRow(UiRect row, String id, String label, boolean value) {
        if (!relevant(row)) return;
        rowLabel(row, label, "", false);
        toggle("appearance-" + id, new UiRect(row.right() - 54, row.y() + 8, 41, 22), value, label, () -> update(id, !value));
        resetAction(row, id);
    }

    private void resetAction(UiRect row, String id) {
        if (row.width() < 395) return;
        Appearance defaults = Appearance.defaults();
        Object value = switch (id) {
            case "accent" -> defaults.accent();
            case "background" -> defaults.background();
            case "surface" -> defaults.surface();
            case "text" -> defaults.text();
            case "border" -> defaults.border();
            case "radius" -> defaults.radius();
            case "scale" -> defaults.scale();
            case "compact" -> defaults.compact();
            case "list" -> defaults.list();
            case "animations" -> defaults.animations();
            case "reducedMotion" -> defaults.reducedMotion();
            case "speed" -> defaults.speed();
            case "dim" -> defaults.dim();
            case "opacity" -> defaults.opacity();
            case "shadow" -> defaults.shadow();
            default -> throw new IllegalArgumentException(id);
        };
        button("reset-" + id, new UiRect(row.right() - 173, row.y() + 5, 26, 26), "↺",
                tr("Reset value", "Wert zurücksetzen"), () -> update(id, value), false);
    }

    private void drawShortcuts(UiRect body) {
        List<ModuleInfo> modules = runtime.catalog().query("", "all", "all", false, german(), "name");
        if (modules != indexedModules) {
            indexedModules = modules;
            List<Shortcut> entries = new ArrayList<>();
            for (ModuleInfo info : modules) {
                entries.add(new Shortcut(info, null));
                for (Setting<?> setting : info.settings()) {
                    if (setting.type() == Setting.Type.KEY) entries.add(new Shortcut(info, setting));
                }
            }
            shortcutRows = List.copyOf(entries);
        }
        double height = 87 + shortcutRows.size() * 42d;
        beginScroll(body, height, false);
        UiRect row = new UiRect(body.x(), body.y() - scroll, body.width() - 9, 37);
        drawKeyRow(row, "menu-key", tr("Open KYVERO", "KYVERO öffnen"), runtime.menuKey(), runtime::setMenuKey);
        if (body.width() > 400) canvas.text(tr("Activation shortcuts also work when their module is off.", "Aktivierungskürzel funktionieren auch bei ausgeschaltetem Modul."),
                body.x() + 2, row.y() + 58, 12, mute);
        int first = Math.max(0, (int) ((scroll - 84) / 42) - 1);
        int last = Math.min(shortcutRows.size(), (int) ((scroll + body.height() - 84) / 42) + 2);
        for (int i = first; i < last; i++) {
            Shortcut entry = shortcutRows.get(i);
            ModuleDescriptor descriptor = entry.module.descriptor();
            String id = descriptor.id();
            String name = descriptor.name().get(german());
            UiRect item = new UiRect(row.x(), row.y() + 84 + 42 * i, row.width(), 37);
            if (entry.setting == null) {
                drawKeyRow(item, id + "/managed", name + tr(" · Activation", " · Aktivierung"), runtime.managementKey(id),
                        key -> runtime.setManagementKey(id, key));
            } else {
                String label = name + " · " + entry.setting.label().get(german());
                drawKeyRow(item, id + "/shortcuts/" + entry.setting.id(), label, (Key) runtime.get(id, entry.setting),
                        key -> saveSetting(id, entry.setting, key));
            }
        }
        endScroll(body, false);
    }

    private void drawKeyRow(UiRect row, String id, String label, Key key, Consumer<Key> callback) {
        if (!relevant(row)) return;
        List<String> conflicts = key.equals(Key.NONE) ? List.of() : runtime.conflicts(key);
        String conflict = conflicts.size() > 1 ? tr("Conflict: ", "Konflikt: ") + String.join(", ", conflicts) : "";
        rowLabel(row, label, conflict, !conflict.isEmpty());
        button(id, rowAction(row), host.keyName(key), conflict, () -> keyDialog(label, callback), false);
    }

    private void drawProfiles(UiRect body) {
        List<String> profiles = runtime.config().profiles();
        boolean narrow = body.width() < 520;
        double gap = 6;
        double width = (body.width() - gap * (narrow ? 2 : 5)) / (narrow ? 3 : 6);
        double exportY = body.y() + (narrow ? 38 : 0);
        button("profile-new", new UiRect(body.x(), body.y(), width, 32), tr("New", "Neu"), "",
                () -> textDialog(tr("Create profile", "Profil erstellen"), "", "", 40, runtime::createProfile), true);
        button("profile-rename", new UiRect(body.x() + width + gap, body.y(), width, 32), tr("Rename", "Umbenennen"), "",
                () -> textDialog(tr("Rename profile", "Profil umbenennen"), "", runtime.config().activeProfile(), 40, runtime::renameProfile), false);
        button("profile-copy", new UiRect(body.x() + 2 * (width + gap), body.y(), width, 32), tr("Duplicate", "Duplizieren"), "",
                () -> textDialog(tr("Duplicate profile", "Profil duplizieren"), "", runtime.config().activeProfile() + tr(" copy", " Kopie"), 40, runtime::duplicateProfile), false);
        double exportX = narrow ? body.x() : body.x() + 3 * (width + gap);
        button("profile-import", new UiRect(exportX, exportY, width, 32), tr("Import", "Importieren"), "", this::importProfile, false);
        button("profile-export", new UiRect(exportX + width + gap, exportY, width, 32), tr("Export", "Exportieren"), "", this::exportProfile, false);
        button("profile-folder", new UiRect(exportX + 2 * (width + gap), exportY, width, 32), tr("Folder", "Ordner"), "",
                () -> host.openFolder(runtime.config().exportsDirectory()), false);
        double automaticY = exportY + 40;
        var assignment = runtime.automaticProfile();
        String context = assignment == null ? "" : " · " + assignment.profile();
        if (runtime.manualProfileOverride()) context = tr(" · Manual override", " · Manuelle Auswahl");
        button("profiles-automatic", new UiRect(body.x(), automaticY, body.width(), 30),
                tr("Automatic profiles", "Automatische Profile") + context, "", () -> {
                    automaticProfiles.show();
                    resetScroll();
                }, assignment != null);
        double start = automaticY + 38;
        UiRect visible = new UiRect(body.x(), start, body.width(), Math.max(0, body.bottom() - start));
        beginScroll(visible, profiles.size() * 42d, false);
        for (int i = 0; i < profiles.size(); i++) {
            String profile = profiles.get(i);
            UiRect row = new UiRect(visible.x(), visible.y() + i * 42 - scroll, visible.width() - 9, 37);
            if (!relevant(row)) continue;
            boolean active = runtime.config().activeProfile().equals(profile);
            UiRect main = new UiRect(row.x(), row.y(), row.width() - 34, 37);
            String marker = active ? (assignment == null ? tr("  •  Active", "  •  Aktiv") : tr("  •  Base", "  •  Basis")) : "";
            button("profile-" + i, main, profile + marker, "", () -> {
                try { runtime.selectProfile(profile); }
                catch (RuntimeException error) { status = message(error); }
            }, active);
            if (profiles.size() > 1) button("profile-delete-" + i, new UiRect(row.right() - 29, row.y(), 29, 37), "×",
                    tr("Delete profile", "Profil löschen"), () -> confirm(tr("Delete profile?", "Profil löschen?"), profile,
                            () -> runtime.deleteProfile(profile)), false);
        }
        endScroll(visible, false);
    }

    private void importProfile() {
        textDialog(tr("Import profile", "Profil importieren"), tr("Enter the path to a KYVERO JSON file.", "Pfad zu einer KYVERO-JSON-Datei eingeben."), "", 1024,
                file -> {
                    Path path = Path.of(file.strip());
                    if (!path.isAbsolute()) path = runtime.config().exportsDirectory().resolve(path);
                    Path source = path;
                    String name = source.getFileName().toString().replaceFirst("(?i)\\.json$", "");
                    textDialog(tr("Name imported profile", "Importiertes Profil benennen"), "", name, 40, newName -> {
                        try { runtime.importProfile(source, newName); }
                        catch (java.io.IOException error) { throw new IllegalArgumentException(error.getMessage(), error); }
                        status = tr("Profile imported.", "Profil importiert.");
                    });
                });
    }

    private void exportProfile() {
        Path folder = runtime.config().exportsDirectory();
        String stem = runtime.config().activeProfile().replaceAll("[^a-zA-Z0-9._-]", "_");
        Path output = folder.resolve("profile-" + stem + ".json");
        int sequence = 2;
        while (Files.exists(output)) output = folder.resolve("profile-" + stem + "-" + sequence++ + ".json");
        try {
            runtime.config().exportProfile(output);
            status = tr("Exported to ", "Exportiert nach ") + output.toAbsolutePath();
        } catch (java.io.IOException error) {
            status = message(error);
        }
    }

    private void drawInformation(UiRect body) {
        List<String> diagnostics = runtime.diagnostics();
        beginScroll(body, 205 + diagnostics.size() * 37d, false);
        UiRect row = new UiRect(body.x(), body.y() - scroll, body.width() - 9, 37);
        rowLabel(row, "KYVERO Core " + KyveroRuntime.VERSION + " / API " + ModuleProvider.API_VERSION, "", false); row = advance(row);
        rowLabel(row, host.versions(), "", false); row = advance(row);
        double half = (row.width() - 6) / 2;
        button("info-fabric", new UiRect(row.x(), row.y(), half, 33), tr("Fabric website", "Fabric-Website"), "",
                () -> host.openLink("https://fabricmc.net/"), false);
        button("info-config", new UiRect(row.x() + half + 6, row.y(), half, 33), tr("Configuration files", "Konfigurationsdateien"), "",
                () -> host.openFolder(runtime.config().exportsDirectory().getParent()), false);
        row = advance(row);
        rowLabel(row, diagnostics.isEmpty() ? tr("No diagnostics", "Keine Diagnosen") : tr("Diagnostics", "Diagnosen"), "", false);
        for (int i = 0; i < diagnostics.size(); i++) {
            String issue = diagnostics.get(i);
            row = advance(row);
            rowLabel(row, issue, "", true);
            register("diagnostic-" + i, row, widgetRadius(7), issue, null, null, null);
        }
        endScroll(body, false);
    }

    private void moduleActions(ModuleInfo info) {
        selectedModule = info.descriptor().id();
        show(new Dialog(DialogType.ACTIONS, info.descriptor().name().get(german()), "", null, null, null, 0));
    }

    private void moduleDialog(ModuleInfo info, DialogType type) {
        show(new Dialog(type, info.descriptor().name().get(german()), "", null, null, null, 0));
    }

    private void keyDialog(String title, Consumer<Key> callback) {
        show(new Dialog(DialogType.KEY, title, tr("Press a key or click Unbind.", "Drücke eine Taste oder wähle Aufheben."),
                null, callback, null, 0));
    }

    void textDialog(String title, String detail, String initial, int limit, Consumer<String> callback) {
        show(new Dialog(DialogType.TEXT, title, detail, callback, null, null, limit));
        dialogValue = initial;
        focus = "dialog-input";
    }

    private void colorDialog(String title, int value, Consumer<Integer> callback) {
        show(new Dialog(DialogType.COLOR, title, tr("HEX #RRGGBB or #AARRGGBB", "HEX #RRGGBB oder #AARRGGBB"),
                null, null, callback, 9));
        dialogColor = value;
        dialogValue = hex(value);
        focus = "dialog-input";
    }

    void confirm(String title, String detail, Runnable action) {
        show(new Dialog(DialogType.CONFIRM, title, detail, unused -> action.run(), null, null, 0));
    }

    private void show(Dialog value) {
        clearEditor();
        focus = "";
        dialogScroll = 0;
        dialogScrollLimit = 0;
        dialogError = "";
        dialog = value;
    }

    private void dismiss() {
        if (dialog != null && dialog.type == DialogType.SELECTOR) {
            show(selectorParent);
            dialogScroll = selectorParentScroll;
            selectorParent = null;
            picker = null;
        } else {
            show(null);
        }
    }

    private void drawDialog(Viewport view) {
        targets.clear();
        clip = null;
        hint = "";
        canvas.rounded(new UiRect(0, 0, view.width(), view.height()), radius, 0xa5070911);
        double width = Math.min(544, view.width() - 24);
        double wantHeight = switch (dialog.type) {
            case ACTIONS -> 242;
            case DETAILS -> 288;
            case SETTINGS -> 560;
            case COLOR -> 260;
            case SELECTOR -> switch (picker.setting.type()) {
                case RANGE -> 277;
                case SLOT -> 330;
                default -> 560;
            };
            default -> 220;
        };
        double height = Math.min(wantHeight, view.height() - 18);
        UiRect window = new UiRect((view.width() - width) / 2, (view.height() - height) / 2, width, height);
        canvas.rounded(window, widgetRadius(17), surface | 0xff000000);
        canvas.stroke(window, widgetRadius(17), 1, blend(border, accent, .35));
        clippedText(dialog.title, window.x() + 16, window.y() + 14, 21, text, window.width() - 66);
        button("dialog-close", new UiRect(window.right() - 40, window.y() + 9, 29, 27), "×",
                tr("Close (Esc)", "Schließen (Esc)"), this::dismiss, false);
        UiRect body = new UiRect(window.x() + 14, window.y() + 49, window.width() - 28, window.height() - 63);
        scrollArea = body;
        canvas.pushClip(body);
        switch (dialog.type) {
            case ACTIONS, SETTINGS, DETAILS -> runtime.find(selectedModule).ifPresent(info -> {
                if (dialog.type == DialogType.ACTIONS) drawModuleActions(info, body);
                else if (dialog.type == DialogType.SETTINGS) drawModuleSettings(info, body);
                else drawModuleDetails(info, body);
            });
            case KEY -> {
                clippedText(dialog.detail, body.x() + 2, body.y() + 7, 14, mute, body.width() - 4);
                button("unbind", new UiRect(body.x(), body.bottom() - 34, body.width(), 33), tr("Unbind", "Aufheben"), "", () -> bind(Key.NONE), false);
            }
            case TEXT -> {
                clippedText(dialog.detail, body.x() + 2, body.y() + 4, 12, mute, body.width() - 4);
                field("dialog-input", new UiRect(body.x(), body.y() + 26, body.width(), 37), dialogValue,
                        tr("Enter a value", "Wert eingeben"), dialog.maxLength, value -> dialogValue = value);
                drawAccept(body);
            }
            case COLOR -> drawColorEditor(body);
            case SELECTOR -> drawSelector(body);
            case CONFIRM -> {
                clippedText(dialog.detail, body.x() + 2, body.y() + 7, 14, mute, body.width() - 4);
                drawAccept(body);
            }
        }
        canvas.popClip();
        if (focus.equals("dialog-input") && editor.isEmpty()) activate(find(focus));
    }

    private void drawModuleActions(ModuleInfo info, UiRect body) {
        beginScroll(body, 4 * 39, true);
        String id = info.descriptor().id();
        UiRect row = new UiRect(body.x(), body.y() - dialogScroll, body.width() - 8, 33);
        button(id + "/settings", row, tr("Settings", "Einstellungen"), "", () -> moduleDialog(info, DialogType.SETTINGS), true);
        row = new UiRect(row.x(), row.y() + 39, row.width(), row.height());
        button(id + "/shortcuts", row, tr("Activation shortcut", "Kürzel zum Aktivieren"), host.keyName(runtime.managementKey(id)),
                () -> keyDialog(tr("Activation shortcut", "Kürzel zum Aktivieren"), key -> runtime.setManagementKey(id, key)), false);
        row = new UiRect(row.x(), row.y() + 39, row.width(), row.height());
        button(id + "/details", row, tr("Details", "Details"), "", () -> moduleDialog(info, DialogType.DETAILS), false);
        row = new UiRect(row.x(), row.y() + 39, row.width(), row.height());
        button(id + "/reset", row, tr("Reset module", "Modul zurücksetzen"), "", () -> confirm(tr("Reset module?", "Modul zurücksetzen?"),
                tr("Restore default settings and disable this module.", "Setzt die Einstellungen zurück und deaktiviert das Modul."),
                () -> runtime.resetModule(id)), false);
        endScroll(body, true);
    }

    private void drawModuleDetails(ModuleInfo info, UiRect body) {
        ModuleDescriptor descriptor = info.descriptor();
        List<String> summary = wrapped(descriptor.description().get(german()), 13, body.width() - 28);
        double descriptionHeight = 17 + 17 * Math.max(1, summary.size());
        beginScroll(body, descriptionHeight + 5 * 42 + 5, true);
        UiRect row = new UiRect(body.x(), body.y() - dialogScroll, body.width() - 8, 37);
        UiRect description = new UiRect(row.x(), row.y(), row.width(), descriptionHeight);
        canvas.rounded(description, widgetRadius(8), card);
        canvas.stroke(description, widgetRadius(8), 1, border);
        for (int i = 0; i < summary.size(); i++) canvas.text(summary.get(i), row.x() + 10, row.y() + 8 + 17 * i, 13, text);
        row = new UiRect(row.x(), row.y() + descriptionHeight + 5, row.width(), row.height());
        infoRow(row, descriptor.id()); row = advance(row);
        infoRow(row, tr("Author  ", "Autor  ") + descriptor.author()); row = advance(row);
        infoRow(row, tr("Version  ", "Version  ") + descriptor.version()); row = advance(row);
        infoRow(row, tr("Category  ", "Kategorie  ") + descriptor.category()); row = advance(row);
        infoRow(row, tr("Source mod  ", "Quellmod  ") + info.sourceMod());
        endScroll(body, true);
    }

    private void infoRow(UiRect row, String label) {
        if (!relevant(row)) return;
        canvas.rounded(row, widgetRadius(8), card);
        canvas.stroke(row, widgetRadius(8), 1, border);
        clippedText(label, row.x() + 10, row.y() + 10, 13, text, row.width() - 20);
        if (row.contains(mouseX, mouseY) && canvas.textWidth(label, 13) > row.width() - 20) hint = label;
    }

    private void drawModuleSettings(ModuleInfo info, UiRect body) {
        String id = info.descriptor().id();
        List<Setting<?>> visible = info.settings().stream().filter(setting -> runtime.settingVisible(id, setting)).toList();
        List<SettingsWidget> widgets = runtime.settingsWidgets(id);
        int groupCount = 0;
        String last = "";
        for (Setting<?> setting : visible) {
            String group = setting.group().get(german());
            if (!last.equals(group)) groupCount++;
            last = group;
        }
        beginScroll(body, 42 * Math.max(1, visible.size() + widgets.size()) + 26 * groupCount, true);
        UiRect row = new UiRect(body.x(), body.y() - dialogScroll, body.width() - 8, 37);
        if (visible.isEmpty() && widgets.isEmpty()) rowLabel(row, tr("No settings for this module", "Keine Einstellungen für dieses Modul"), "", false);
        last = "";
        for (Setting<?> setting : visible) {
            String group = setting.group().get(german());
            if (!last.equals(group)) {
                canvas.text(group, row.x() + 1, row.y() + 3, 12, mute);
                row = new UiRect(row.x(), row.y() + 26, row.width(), row.height());
            }
            last = group;
            if (relevant(row)) drawSetting(id, setting, row);
            row = advance(row);
        }
        for (SettingsWidget widget : widgets) {
            rowLabel(row, widget.label().get(german()), widget.description().get(german()), false);
            button(id + "/widget/" + widget.id(), rowAction(row), widget.action().get(german()), widget.description().get(german()),
                    () -> runtime.runSettingsWidget(id, widget.id()), false);
            row = advance(row);
        }
        endScroll(body, true);
    }

    private void drawSetting(String id, Setting<?> setting, UiRect row) {
        String label = setting.label().get(german());
        String help = setting.help().get(german());
        String target = id + "/setting/" + setting.id();
        Object value = runtime.get(id, setting);
        rowLabel(row, label, help, false);
        Consumer<Object> updateValue = next -> saveSetting(id, setting, next);
        UiRect action = rowAction(row);
        if (row.width() > 385) button(target + "/reset", new UiRect(row.right() - 173, row.y() + 5, 26, 26), "↺",
                tr("Reset value", "Wert zurücksetzen"), () -> runtime.resetSetting(id, setting), false);
        switch (setting.type()) {
            case BOOLEAN -> toggle(target, new UiRect(action.right() - 41, action.y() + 2, 41, 22), (Boolean) value, help,
                    () -> updateValue.accept(!((Boolean) value)));
            case INTEGER, DECIMAL -> {
                boolean integer = setting.type() == Setting.Type.INTEGER;
                slider(target, action, ((Number) value).doubleValue(), setting.min(), setting.max(), integer, next -> {
                    if (integer) updateValue.accept((int) Math.round(next));
                    else updateValue.accept(next);
                });
            }
            case CHOICE -> button(target, action, (String) value, help,
                    () -> updateValue.accept(next(setting.choices(), (String) value)), false);
            case TEXT -> button(target, action, ((String) value).isEmpty() ? tr("Edit", "Bearbeiten") : (String) value, help,
                    () -> textDialog(label, help, (String) value, setting.maxLength(), updateValue::accept), false);
            case COLOR -> button(target, action, hex((Integer) value), help,
                    () -> colorDialog(label, (Integer) value, updateValue::accept), false);
            case KEY -> {
                Key key = (Key) value;
                List<String> conflicts = key.equals(Key.NONE) ? List.of() : runtime.conflicts(key);
                String tip = conflicts.size() > 1 ? tr("Conflict: ", "Konflikt: ") + String.join(", ", conflicts) : help;
                button(target, action, host.keyName(key), tip, () -> keyDialog(label, updateValue::accept), false);
            }
            case REGISTRY_ID, REGISTRY_LIST, REGISTRY_FILTER, SLOT, RANGE ->
                    button(target, action, selectionSummary(setting, value), help,
                            () -> openSelector(label, setting, value, updateValue), false);
        }
    }

    private String selectionSummary(Setting<?> setting, Object value) {
        return switch (setting.type()) {
            case REGISTRY_ID -> ((String) value).isEmpty() ? tr("Select", "Auswählen") : (String) value;
            case REGISTRY_LIST -> ((List<?>) value).size() + tr(" selected", " ausgewählt");
            case REGISTRY_FILTER -> {
                RegistryFilter filter = (RegistryFilter) value;
                yield "+" + filter.include().size() + "  /  −" + filter.exclude().size();
            }
            case SLOT -> tr("Slot ", "Platz ") + ((int) value + 1);
            case RANGE -> {
                NumericRange range = (NumericRange) value;
                yield SettingPicker.number(range.minimum()) + " – " + SettingPicker.number(range.maximum());
            }
            default -> throw new IllegalArgumentException("Setting has no picker: " + setting.type());
        };
    }

    private void openSelector(String label, Setting<?> setting, Object value, Consumer<Object> update) {
        List<RegistryEntry> entries = setting.registryKind() == null
                ? List.of() : host.registryEntries(setting.registryKind(), german());
        SettingPicker draft = new SettingPicker(setting, value, entries);
        selectorParent = dialog;
        selectorParentScroll = dialogScroll;
        picker = draft;
        show(new Dialog(DialogType.SELECTOR, label, "", ignored -> {
            Object selected;
            try {
                selected = draft.value();
            } catch (IllegalArgumentException invalidRange) {
                throw new IllegalArgumentException(tr("Enter finite values with minimum ≤ maximum.",
                        "Gib endliche Werte mit Minimum ≤ Maximum ein."), invalidRange);
            }
            update.accept(selected);
        }, null, null, 0));
    }

    private void drawSelector(UiRect body) {
        switch (picker.setting.type()) {
            case SLOT -> drawSlots(body);
            case RANGE -> drawRange(body);
            default -> drawRegistryPicker(body);
        }
        drawAccept(body);
    }

    private void drawSlots(UiRect body) {
        boolean hotbar = picker.setting.max() == 8;
        clippedText(hotbar ? tr("Hotbar", "Schnellleiste") : tr("Player inventory and hotbar", "Spielerinventar und Schnellleiste"),
                body.x(), body.y(), 13, mute, body.width());
        int rows = hotbar ? 1 : 4;
        UiRect slots = new UiRect(body.x(), body.y() + 24, body.width(), Math.max(0, body.height() - 82));
        double width = (slots.width() - 8 * 4 - 7) / 9;
        beginScroll(slots, rows * 35, true);
        for (int line = 0; line < rows; line++) {
            for (int column = 0; column < 9; column++) {
                int slot = column + (hotbar || line == 3 ? 0 : (line + 1) * 9);
                UiRect cell = new UiRect(slots.x() + column * (width + 4), slots.y() + line * 35 - dialogScroll,
                        width, 31);
                if (!relevant(cell)) continue;
                String item = host.inventoryItem(slot);
                boolean selected = picker.slot == slot;
                Target target = register("selector-slot-" + slot, cell, widgetRadius(7),
                        tr("Slot ", "Platz ") + (slot + 1) + (item.isEmpty() ? "" : " · " + item),
                        () -> { picker.slot = slot; dialogError = ""; }, null, null);
                drawTarget(target, selected ? blend(card, accent, .22) : card, selected ? accent : border);
                if (!item.isEmpty() && width >= 30 && canvas.registryItem(item,
                        new UiRect(cell.x() + (width - 19) / 2, cell.y() + 2, 19, 19))) {
                    centerClipped(Integer.toString(slot + 1), cell, cell.bottom() - 11, 10, mute);
                } else centerClipped(Integer.toString(slot + 1), cell, cell.y() + 8, 13, text);
            }
        }
        endScroll(slots, true);
    }

    private void drawRange(UiRect body) {
        clippedText(tr("Allowed range: ", "Zulässiger Bereich: ") + SettingPicker.number(picker.setting.min())
                + " – " + SettingPicker.number(picker.setting.max()), body.x(), body.y(), 13, mute, body.width());
        double width = (body.width() - 12) / 2;
        drawRangeEnd(body.x(), body.y() + 31, width, true);
        drawRangeEnd(body.x() + width + 12, body.y() + 31, width, false);
    }

    private void drawRangeEnd(double x, double y, double width, boolean minimum) {
        String id = minimum ? "selector-min" : "selector-max";
        String label = minimum ? tr("Minimum", "Minimum") : tr("Maximum", "Maximum");
        canvas.text(label, x + 2, y, 13, mute);
        UiRect row = new UiRect(x, y + 20, width - 58, 31);
        field(id, row, minimum ? picker.lower : picker.upper, label, 32, input -> {
            if (minimum) picker.lower = input;
            else picker.upper = input;
            dialogError = "";
        });
        button(id + "-minus", new UiRect(row.right() + 3, row.y(), 25, 31), "−", label,
                () -> { picker.adjust(minimum, -1); dialogError = ""; }, false);
        button(id + "-plus", new UiRect(row.right() + 31, row.y(), 25, 31), "+", label,
                () -> { picker.adjust(minimum, 1); dialogError = ""; }, false);
    }

    private void drawRegistryPicker(UiRect body) {
        double y = body.y();
        if (picker.setting.type() == Setting.Type.REGISTRY_FILTER) {
            double width = (body.width() - 6) / 2;
            button("selector-include", new UiRect(body.x(), y, width, 28),
                    tr("Include", "Einschließen") + " (" + picker.includeCount() + ")", "",
                    () -> picker.chooseExclusion(false), !picker.excluding());
            button("selector-exclude", new UiRect(body.x() + width + 6, y, width, 28),
                    tr("Exclude", "Ausschließen") + " (" + picker.excludeCount() + ")",
                    tr("Exclusions take precedence.", "Ausschlüsse haben Vorrang."),
                    () -> picker.chooseExclusion(true), picker.excluding());
            y += 34;
        }
        field("selector-search", new UiRect(body.x(), y, body.width() - 88, 30), picker.query(),
                tr("Search by name or ID", "Nach Name oder ID suchen"), 96, query -> {
                    picker.search(query);
                    dialogScroll = 0;
                    dialogError = "";
                });
        button("selector-clear", new UiRect(body.right() - 82, y, 82, 30), tr("Clear", "Leeren"),
                tr("Clear the current selection.", "Die aktuelle Auswahl leeren."),
                () -> { picker.clear(); dialogScroll = 0; dialogError = ""; }, false);
        y += 36;
        UiRect list = new UiRect(body.x(), y, body.width(), Math.max(0, body.bottom() - 58 - y));
        List<RegistryEntry> results = picker.results();
        int height = 41;
        beginScroll(list, results.size() * (double) height, true);
        if (results.isEmpty()) clippedText(tr("No matching entries", "Keine passenden Einträge"),
                list.x() + 5, list.y() + 9, 13, mute, list.width() - 10);
        int start = (int) (dialogScroll / height);
        int end = Math.min(results.size(), start + (int) Math.ceil(list.height() / height) + 2);
        for (int i = start; i < end; i++) {
            UiRect row = new UiRect(list.x(), list.y() + i * height - dialogScroll, list.width() - 7, height - 4);
            drawRegistryEntry(results.get(i), row);
        }
        endScroll(list, true);
        if (picker.setting.type() != Setting.Type.REGISTRY_FILTER && body.width() > 265) {
            clippedText(picker.includeCount() + tr(" selected", " ausgewählt"), body.x() + 2, body.bottom() - 24, 12,
                    mute, body.width() - 230);
        }
    }

    private void drawRegistryEntry(RegistryEntry entry, UiRect row) {
        if (!relevant(row)) return;
        boolean selected = picker.selected(entry.id());
        Runnable click = entry.missing() && !selected ? null : () -> {
            if (!picker.toggle(entry)) dialogError = tr("Selection limit reached.", "Auswahllimit erreicht.");
            else dialogError = "";
        };
        String label = entry.missing() ? tr("Missing entry", "Fehlender Eintrag") : entry.name();
        Target target = register("selector-entry/" + entry.id(), row, widgetRadius(7),
                label + " · " + entry.id(), click, null, null);
        drawTarget(target, selected ? blend(card, accent, .22) : card, selected ? accent : border);
        UiRect icon = new UiRect(row.x() + 7, row.y() + 6, 25, 25);
        if (!canvas.registryItem(entry.iconItemId(), icon)) {
            canvas.rounded(icon, widgetRadius(5), border);
            center(entry.missing() ? "?" : "◇", icon, 13, entry.missing() ? danger : mute);
        }
        clippedText(label, row.x() + 39, row.y() + 4, 13, entry.missing() ? danger : text, row.width() - 64);
        clippedText(entry.id(), row.x() + 39, row.y() + 21, 10, mute, row.width() - 64);
        if (selected) canvas.text("✓", row.right() - 18, row.y() + 10, 13, accent);
    }

    @SuppressWarnings("unchecked")
    private <T> void saveSetting(String id, Setting<T> setting, Object value) {
        if (!setting.valid(value)) throw new IllegalArgumentException(tr("Value rejected by the module.", "Das Modul lehnt diesen Wert ab."));
        runtime.set(id, setting, (T) value);
    }

    private void drawColorEditor(UiRect body) {
        clippedText(dialog.detail, body.x() + 2, body.y() + 4, 12, mute, body.width() - 4);
        int alpha = dialogColor >>> 24;
        UiRect preview = new UiRect(body.x(), body.y() + 26, 50, 37);
        canvas.rounded(preview, widgetRadius(7), background);
        canvas.rounded(preview.inset(2), widgetRadius(5), dialogColor);
        field("dialog-input", new UiRect(preview.right() + 10, body.y() + 26, body.width() - 60, 37), dialogValue,
                "#AARRGGBB", 9, edit -> {
                    dialogValue = edit;
                    try { dialogColor = parseColor(edit); dialogError = ""; }
                    catch (IllegalArgumentException ignored) { dialogError = tr("Enter six or eight HEX digits.", "Gib sechs oder acht HEX-Ziffern ein."); }
                });
        UiRect transparency = new UiRect(body.x(), body.y() + 70, body.width(), 28);
        canvas.text("Alpha", transparency.x() + 3, transparency.y() + 6, 12, mute);
        slider("dialog-alpha", new UiRect(transparency.x() + 59, transparency.y(), transparency.width() - 59, 27),
                alpha, 0, 255, true, next -> {
                    dialogColor = (dialogColor & 0x00ffffff) | (((int) Math.round(next)) << 24);
                    dialogValue = hex(dialogColor);
                    dialogError = "";
                });
        int sampleSurface = Objects.equals(dialog.title, tr("Surface", "Fläche")) ? dialogColor : surface;
        int sampleText = Objects.equals(dialog.title, tr("Text", "Text")) ? dialogColor : text;
        if (contrast(blend(sampleSurface | 0xff000000, sampleText | 0xff000000, (sampleText >>> 24) / 255d), sampleSurface) < 4.5) {
            clippedText(tr("Low contrast between text and surface.", "Schwacher Kontrast zwischen Text und Fläche."),
                    body.x() + 2, body.y() + 105, 12, danger, body.width() - 4);
        }
        drawAccept(body);
    }

    private void drawAccept(UiRect body) {
        if (!dialogError.isEmpty()) clippedText(dialogError, body.x() + 2, body.bottom() - 52, 11, danger, body.width() - 4);
        UiRect apply = new UiRect(body.right() - 104, body.bottom() - 36, 104, 35);
        button("dialog-accept", apply, tr("Apply", "Anwenden"), "", this::accept, true);
        button("dialog-cancel", new UiRect(apply.x() - 111, apply.y(), 104, 35), tr("Cancel", "Abbrechen"), "", this::dismiss, false);
    }

    private void accept() {
        Dialog current = dialog;
        try {
            if (current.type == DialogType.COLOR) current.color.accept(parseColor(dialogValue));
            else current.accept.accept(dialogValue);
            if (current == dialog) dismiss();
        } catch (RuntimeException error) {
            dialogError = message(error);
        }
    }

    private void bind(Key key) {
        try {
            dialog.bind.accept(key);
            dismiss();
        } catch (RuntimeException error) {
            dialogError = message(error);
        }
    }

    public boolean click(double guiX, double guiY, int button, Key nativeKey) {
        if (viewport == null) return true;
        double x = viewport.designX(guiX);
        double y = viewport.designY(guiY);
        if (button != 0 && dialog != null && dialog.type == DialogType.KEY && !nativeKey.equals(Key.NONE)) {
            bind(nativeKey);
            return true;
        }
        if (button != 0) return true;
        if (dialog == null && page == Page.HUD_EDITOR && hudEditor.click(x, y)) return true;
        for (int i = targets.size() - 1; i >= 0; i--) {
            Target target = targets.get(i);
            if (!target.hits(x, y) || (target.action == null && target.field == null)) continue;
            focus = target.id;
            if (target.slide != null) {
                clearEditor();
                dragging = target;
                slide(target, x);
            } else if (!target.id.equals(editor)) {
                activate(target);
            }
            return true;
        }
        if (capturingKey() && !nativeKey.equals(Key.NONE)) {
            bind(nativeKey);
            return true;
        }
        clearEditor();
        focus = "";
        return true;
    }

    public boolean drag(double guiX) {
        if (dragging != null && viewport != null) {
            Target current = find(dragging.id);
            slide(current == null ? dragging : current, viewport.designX(guiX));
        }
        return true;
    }

    public boolean drag(double guiX, double guiY) {
        if (viewport != null && dialog == null && page == Page.HUD_EDITOR
                && hudEditor.drag(viewport.designX(guiX), viewport.designY(guiY))) {
            return true;
        }
        return drag(guiX);
    }

    public boolean release() {
        if (page == Page.HUD_EDITOR) hudEditor.release();
        dragging = null;
        return true;
    }

    public boolean scroll(double guiX, double guiY, double amount) {
        if (viewport != null && scrollArea != null && scrollArea.contains(viewport.designX(guiX), viewport.designY(guiY))) {
            if (dialog == null) scroll = Math.clamp(scroll - amount * 42, 0, scrollLimit);
            else dialogScroll = Math.clamp(dialogScroll - amount * 42, 0, dialogScrollLimit);
            clearEditor();
        }
        return true;
    }

    public boolean key(Key key, boolean esc, boolean tab, boolean shift, boolean confirm, boolean repeat) {
        if (esc) {
            if (repeat) return true;
            if (dialog != null) dismiss();
            else if (!editor.isEmpty()) { clearEditor(); focus = ""; }
            else if (page == Page.PROFILES && automaticProfiles.escape(this)) return true;
            else host.close();
            return true;
        }
        if (capturingKey() && !tab) {
            if (!repeat && confirm && (focus.equals("unbind") || focus.equals("dialog-close"))) activate(find(focus));
            else if (!repeat && !key.equals(Key.NONE)) bind(key);
            return true;
        }
        if (tab) {
            focusNext(shift);
            return true;
        }
        if (confirm) {
            if (repeat) return true;
            if (dialog != null && dialog.type == DialogType.SELECTOR && editor.equals("selector-search")) {
                clearEditor();
            } else if (!editor.isEmpty() && dialog != null) accept();
            else {
                Target target = find(focus);
                if (target != null && target.field == null) activate(target);
                else if (target == null) focusNext(false);
            }
            return true;
        }
        if (!editor.isEmpty()) return false;
        if (key.id().equals("keyboard:up") || key.id().equals("keyboard:down")) {
            focusNext(key.id().endsWith(":up"));
        } else if (key.id().equals("keyboard:page.up") || key.id().equals("keyboard:page.down")) {
            double step = scrollArea == null ? 160 : scrollArea.height() * .8;
            if (key.id().endsWith(".up")) step = -step;
            if (dialog == null) scroll = Math.clamp(scroll + step, 0, scrollLimit);
            else dialogScroll = Math.clamp(dialogScroll + step, 0, dialogScrollLimit);
        }
        return false;
    }

    public boolean editorFocused() { return !editor.isEmpty(); }
    public boolean capturingKey() { return dialog != null && dialog.type == DialogType.KEY; }
    public void removed() {
        hudEditor.clear();
        clearEditor();
    }

    private void focusNext(boolean reverse) {
        List<Target> choices = targets.stream().filter(target -> target.action != null || target.field != null).toList();
        if (choices.isEmpty()) return;
        int current = choices.indexOf(find(focus));
        if (current < 0 && reverse) current = 0;
        Target next = choices.get(Math.floorMod(current + (reverse ? -1 : 1), choices.size()));
        focus = next.id;
        clearEditor();
        if (next.field != null) activate(next);
    }

    private Target find(String id) {
        for (Target item : targets) if (item.id.equals(id)) return item;
        return null;
    }

    private void activate(Target target) {
        if (target == null) return;
        clearEditor();
        try {
            if (target.field != null) {
                editor = target.id;
                host.focusEditor(target.box.inset(3), target.field.value, target.field.limit, target.field.changed);
            } else if (target.action != null) target.action.run();
        } catch (RuntimeException error) {
            if (dialog == null) status = message(error);
            else dialogError = message(error);
        }
    }

    private void clearEditor() {
        if (editor.isEmpty()) return;
        editor = "";
        host.clearEditor();
    }

    private void slide(Target target, double x) {
        try { target.slide.accept(Math.clamp((x - target.box.x() - 7) / (target.box.width() - 14), 0, 1)); }
        catch (RuntimeException error) {
            if (dialog == null) status = message(error);
            else dialogError = message(error);
        }
    }

    void beginScroll(UiRect region, double fullHeight, boolean modal) {
        scrollArea = region;
        double limit = Math.max(0, fullHeight - region.height());
        if (modal) {
            dialogScrollLimit = limit;
            dialogScroll = Math.min(dialogScroll, limit);
        } else {
            scrollLimit = limit;
            scroll = Math.min(scroll, limit);
        }
        clip = region;
        canvas.pushClip(region);
    }

    void endScroll(UiRect region, boolean modal) {
        canvas.popClip();
        clip = null;
        double limit = modal ? dialogScrollLimit : scrollLimit;
        if (limit == 0 || region.height() < 12) return;
        double visible = region.height();
        double thumb = Math.clamp(visible * visible / (visible + limit), 12, visible);
        double fraction = (modal ? dialogScroll : scroll) / limit;
        canvas.rounded(new UiRect(region.right() - 4, region.y(), 4, visible), 2, blend(border, surface, .35));
        canvas.rounded(new UiRect(region.right() - 4, region.y() + fraction * (visible - thumb), 4, thumb), 2, withOpacity(accent, .66));
    }

    private Target register(String id, UiRect box, double rounded, String tip, Runnable action, DoubleConsumer slide, Field field) {
        Target target = new Target(id, box, rounded, clip, tip, action, slide, field);
        if (relevant(box)) targets.add(target);
        if (!tip.isEmpty() && target.hits(mouseX, mouseY)) hint = tip;
        return target;
    }

    void button(String id, UiRect box, String label, String tip, Runnable action, boolean selected) {
        if (!relevant(box)) return;
        Target target = register(id, box, widgetRadius(8), tip, action, null, null);
        drawTarget(target, selected ? blend(card, accent, .22) : card, selected ? withOpacity(accent, .63) : border);
        centerClipped(label, box, box.y() + (box.height() - 13) / 2, 13, text);
    }

    private void drawTarget(Target target, int fill, int edge) {
        boolean hover = target.hits(mouseX, mouseY);
        canvas.rounded(target.box, target.radius, hover ? blend(fill, accent, .13) : fill);
        if (target.id.equals(focus)) canvas.stroke(target.box, target.radius, 2, accent | 0xff000000);
        else if (edge != 0) canvas.stroke(target.box, target.radius, 1, edge);
    }

    private void toggle(String id, UiRect box, boolean enabled, String tip, Runnable action) {
        if (!relevant(box)) return;
        double switchRadius = radius == 0 ? 2 : box.height() / 2;
        Target target = register(id, box, switchRadius, tip, action, null, null);
        drawTarget(target, enabled ? accent : blend(card, mute, .21), border);
        double size = box.height() - 7;
        double x = enabled ? box.right() - size - 4 : box.x() + 4;
        canvas.rounded(new UiRect(x, box.y() + 3.5, size, size), radius == 0 ? 2 : size / 2,
                enabled ? contrastText(accent) : text);
    }

    void field(String id, UiRect box, String value, String placeholder, int limit, Consumer<String> changed) {
        if (!relevant(box)) return;
        Target target = register(id, box, widgetRadius(10), "", null, null, new Field(value, limit, changed));
        drawTarget(target, background, border);
        if (!id.equals(editor) && !(id.equals(focus) && dialog != null)) {
            clippedText(value.isEmpty() ? placeholder : value, box.x() + 11, box.y() + (box.height() - 14) / 2,
                    14, value.isEmpty() ? mute : text, box.width() - 20);
        }
    }

    private void slider(String id, UiRect box, double value, double min, double max, boolean integer, DoubleConsumer changed) {
        if (!relevant(box)) return;
        double ratio = max > min ? Math.clamp((value - min) / (max - min), 0, 1) : 0;
        DoubleConsumer change = position -> changed.accept(min + position * (max - min));
        Target target = register(id, box, widgetRadius(7), "", () -> change.accept(ratio >= 1 ? 0 : Math.min(1, ratio + .05)), change, null);
        drawTarget(target, blend(card, background, .4), border);
        double x = box.x() + 7;
        double bar = box.width() - 14;
        double y = box.bottom() - 7;
        canvas.rounded(new UiRect(x, y, bar, 2), 1, border);
        canvas.rounded(new UiRect(x, y, ratio * bar, 2), 1, accent);
        canvas.rounded(new UiRect(x + ratio * bar - 3, y - 2, 6, 6), 3, accent);
        String label = integer ? Long.toString(Math.round(value)) : String.format(Locale.ROOT, "%.2f", value);
        centerClipped(label, box, box.y() + 3, 10, text);
    }

    void rowLabel(UiRect row, String name, String detail, boolean error) {
        if (!relevant(row)) return;
        canvas.rounded(row, widgetRadius(8), card);
        canvas.stroke(row, widgetRadius(8), 1, border);
        double reserve = detail.isEmpty() ? (row.width() > 385 ? 140 : row.width() * .41) : row.width() * .49;
        clippedText(name, row.x() + 10, row.y() + (detail.isEmpty() ? 10 : 4), 13, error && detail.isEmpty() ? danger : text,
                row.width() - reserve - 11);
        if (!detail.isEmpty()) clippedText(detail, row.x() + 10, row.y() + 21, 10, error ? danger : mute, row.width() - reserve - 11);
    }

    UiRect rowAction(UiRect row) {
        double width = Math.min(133, row.width() * .39);
        return new UiRect(row.right() - width - 7, row.y() + 5, width, row.height() - 10);
    }

    private static UiRect advance(UiRect row) {
        return new UiRect(row.x(), row.y() + 42, row.width(), row.height());
    }

    boolean relevant(UiRect box) {
        if (box.width() <= 0 || box.height() <= 0) return false;
        return clip == null || clip.intersection(box).height() > 0;
    }

    private void drawTooltip(Viewport view) {
        double width = Math.min(view.width() - 12, canvas.textWidth(hint, 12) + 22);
        double x = Math.clamp(mouseX + 10, 4, view.width() - width - 4);
        double y = Math.clamp(mouseY + 13, 4, view.height() - 29);
        UiRect box = new UiRect(x, y, width, 25);
        canvas.rounded(box, widgetRadius(7), surface | 0xff000000);
        canvas.stroke(box, widgetRadius(7), 1, border | 0xff000000);
        clippedText(hint, x + 10, y + 6, 12, text, width - 19);
    }

    private void drawPageIcon(Page value, double x, double y, int color) {
        switch (value) {
            case MODULES -> {
                for (int i = 0; i < 4; i++) canvas.stroke(new UiRect(x + (i % 2) * 9, y + (i / 2) * 9, 7, 7), 1.5, 1.25, color);
            }
            case APPEARANCE -> {
                canvas.stroke(new UiRect(x, y, 16, 16), 5, 1.25, color);
                canvas.rounded(new UiRect(x + 5, y + 5, 6, 6), 3, color);
            }
            case SHORTCUTS -> {
                canvas.stroke(new UiRect(x, y + 2, 17, 12), 2, 1.25, color);
                for (int i = 0; i < 3; i++) canvas.rounded(new UiRect(x + 4 + i * 4, y + 6, 1.5, 1.5), 1, color);
                canvas.rounded(new UiRect(x + 5, y + 10, 7, 1.2), .6, color);
            }
            case PROFILES -> {
                canvas.stroke(new UiRect(x + 4, y, 9, 9), 4.5, 1.25, color);
                canvas.stroke(new UiRect(x + 1, y + 10, 15, 6), 3, 1.25, color);
            }
            case INFORMATION -> {
                canvas.stroke(new UiRect(x, y, 16, 16), 8, 1.25, color);
                canvas.rounded(new UiRect(x + 7.3, y + 4, 1.4, 1.4), .7, color);
                canvas.rounded(new UiRect(x + 7.3, y + 7, 1.4, 5), .7, color);
            }
            case HUD_EDITOR -> {
                canvas.stroke(new UiRect(x, y + 1, 16, 11), 2, 1.25, color);
                canvas.rounded(new UiRect(x + 4, y + 14, 8, 1.5), .75, color);
                canvas.stroke(new UiRect(x + 9, y + 4, 4, 4), 1, 1, color);
            }
            case DEVELOPER -> {
                canvas.stroke(new UiRect(x, y + 1, 16, 14), 2, 1.25, color);
                canvas.rounded(new UiRect(x + 4, y + 5, 3, 1.3), .5, color);
                canvas.rounded(new UiRect(x + 6, y + 7, 1.3, 3), .5, color);
                canvas.rounded(new UiRect(x + 9, y + 10, 4, 1.3), .5, color);
            }
        }
    }

    private void center(String value, UiRect rect, int size, int color) {
        centerClipped(value, rect, rect.y() + (rect.height() - size) / 2, size, color);
    }

    private void centerClipped(String value, UiRect rect, double y, int size, int color) {
        String cut = ellipsis(value, size, rect.width() - 10);
        canvas.text(cut, rect.x() + (rect.width() - canvas.textWidth(cut, size)) / 2, y, size, color);
    }

    void clippedText(String value, double x, double y, int size, int color, double maxWidth) {
        if (maxWidth > 5) canvas.text(ellipsis(value, size, maxWidth), x, y, size, color);
    }

    private String ellipsis(String value, int size, double maxWidth) {
        if (canvas.textWidth(value, size) <= maxWidth) return value;
        if (canvas.textWidth("…", size) > maxWidth) return "";
        int points = value.codePointCount(0, value.length());
        int low = 0;
        int high = points;
        while (low < high) {
            int middle = (low + high + 1) / 2;
            String prefix = value.substring(0, value.offsetByCodePoints(0, middle));
            if (canvas.textWidth(prefix + "…", size) <= maxWidth) low = middle;
            else high = middle - 1;
        }
        return value.substring(0, value.offsetByCodePoints(0, low)) + "…";
    }

    List<String> wrapped(String value, int size, double maxWidth) {
        List<String> lines = new ArrayList<>();
        String pending = value.strip().replaceAll("\\s+", " ");
        while (!pending.isEmpty()) {
            if (canvas.textWidth(pending, size) <= maxWidth) {
                lines.add(pending);
                break;
            }
            String fitting = ellipsis(pending, size, maxWidth);
            if (fitting.length() < 2) break;
            int space = fitting.lastIndexOf(' ');
            int end = space > 0 ? space : fitting.length() - 1;
            lines.add(pending.substring(0, end));
            pending = pending.substring(end).stripLeading();
        }
        return lines;
    }

    private void searchChanged(String value) { search = value; scroll = 0; }
    private void cycleCategory() {
        List<String> categories = runtime.catalog().categories();
        int nextIndex = categories.indexOf(category) + 1;
        category = nextIndex < categories.size() ? categories.get(nextIndex) : "all";
        scroll = 0;
    }
    private void update(String field, Object value) {
        runtime.config().setAppearance(runtime.config().appearance().with(field, value));
    }

    private String pageName(Page value) {
        return switch (value) {
            case MODULES -> tr("Modules", "Module");
            case APPEARANCE -> tr("Appearance", "Darstellung");
            case SHORTCUTS -> tr("Shortcuts", "Tastenkürzel");
            case PROFILES -> tr("Profiles", "Profile");
            case INFORMATION -> tr("Information", "Informationen");
            case HUD_EDITOR -> tr("HUD editor", "HUD-Editor");
            case DEVELOPER -> tr("Developer", "Entwickler");
        };
    }

    private String pageSubtitle(Page value) {
        return switch (value) {
            case MODULES -> tr("Manage your KYVERO add-ons", "Deine KYVERO-Add-ons verwalten");
            case APPEARANCE -> tr("Customize the menu", "Das Menü anpassen");
            case SHORTCUTS -> tr("Manage bindings and see conflicts", "Belegungen verwalten und Konflikte sehen");
            case PROFILES -> tr("Save and switch configurations", "Konfigurationen speichern und wechseln");
            case INFORMATION -> tr("Versions and diagnostics", "Versionen und Diagnosen");
            case HUD_EDITOR -> tr("Arrange your HUD displays", "HUD-Anzeigen anordnen");
            case DEVELOPER -> tr("Inspect modules and services", "Module und Dienste prüfen");
        };
    }

    private String activityLabel() {
        return switch (activity) {
            case "active" -> tr("Active", "Aktiv");
            case "inactive" -> tr("Inactive", "Inaktiv");
            default -> tr("Any status", "Alle Status");
        };
    }

    private String sortLabel() {
        return switch (sort) {
            case "id" -> "ID";
            case "category" -> tr("Category", "Kategorie");
            default -> tr("Name", "Name");
        };
    }

    private String stateLabel(ModuleState state) {
        return switch (state) {
            case ACTIVE -> tr("Active", "Aktiv");
            case ACTIVATING -> tr("Activating", "Wird aktiviert");
            case DEACTIVATING -> tr("Stopping", "Wird deaktiviert");
            case ERROR -> tr("Error", "Fehler");
            default -> tr("Off", "Aus");
        };
    }

    private boolean german() { return runtime.german(); }
    String tr(String english, String german) { return german() ? german : english; }
    private String trn(int n, String one, String many, String germanOne, String germanMany) {
        return n + " " + (n == 1 ? tr(one, germanOne) : tr(many, germanMany));
    }

    double widgetRadius(double nominal) { return radius * nominal / 22; }

    private static String next(List<String> values, String current) {
        return values.get((values.indexOf(current) + 1) % values.size());
    }

    private static int parseColor(String input) {
        String hex = input.strip().replaceFirst("^#", "");
        if (!hex.matches("[a-fA-F0-9]{6}|[a-fA-F0-9]{8}")) throw new IllegalArgumentException("HEX #RRGGBB / #AARRGGBB");
        return (int) Long.parseLong(hex, 16) | (hex.length() == 6 ? 0xff000000 : 0);
    }

    private static String hex(int color) { return String.format(Locale.ROOT, "#%08X", color); }
    private static String message(Exception error) { return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage(); }

    private static int alpha(int color, double amount) {
        return (int) Math.round(Math.clamp(amount, 0, 1) * (color >>> 24)) << 24 | (color & 0x00ffffff);
    }

    private static int withOpacity(int color, double opacity) { return alpha(color | 0xff000000, opacity); }

    private static int blend(int base, int top, double factor) {
        int mixed = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int first = base >>> shift & 255;
            int second = top >>> shift & 255;
            mixed |= (int) Math.round(first + (second - first) * factor) << shift;
        }
        return mixed;
    }

    private static double channelAverage(int color) { return ((color >>> 16 & 255) + (color >>> 8 & 255) + (color & 255)) / 765d; }
    private static int contrastText(int color) { return luminance(color) > .18 ? 0xff06101b : 0xfff4fbff; }
    private static double contrast(int a, int b) {
        double first = luminance(a);
        double second = luminance(b);
        return (Math.max(first, second) + .05) / (Math.min(first, second) + .05);
    }

    private static double luminance(int color) {
        return .2126 * linear(color >>> 16 & 255) + .7152 * linear(color >>> 8 & 255) + .0722 * linear(color & 255);
    }

    private static double linear(int component) {
        double value = component / 255d;
        return value <= .04045 ? value / 12.92 : Math.pow((value + .055) / 1.055, 2.4);
    }
}
