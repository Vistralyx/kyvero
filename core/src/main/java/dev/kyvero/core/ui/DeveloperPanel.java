package dev.kyvero.core.ui;

import dev.kyvero.api.ModuleInfo;
import dev.kyvero.api.ModuleProvider;
import dev.kyvero.core.DeveloperDiagnostics;
import dev.kyvero.core.KyveroRuntime;

import java.util.ArrayList;
import java.util.List;

/** Module inspection and a frozen, locally copied support preview. */
final class DeveloperPanel {
    private record Row(String label, String detail, boolean warning) {}

    private final KyveroRuntime runtime;
    private final KyveroMenu.Host host;
    private String search = "";
    private int selected;
    private String preview;
    private boolean copied;
    private List<Row> previewRows = List.of();
    private double previewWidth;
    private boolean previewGerman;

    DeveloperPanel(KyveroRuntime runtime, KyveroMenu.Host host) {
        this.runtime = runtime;
        this.host = host;
    }

    void draw(KyveroMenu menu, UiRect body) {
        if (preview != null) {
            drawPreview(menu, body);
            return;
        }
        List<ModuleInfo> matches = runtime.catalog().query(search, "all", "all", false, runtime.german(), "name");
        selected = matches.isEmpty() ? 0 : Math.clamp(selected, 0, matches.size() - 1);
        ModuleInfo module = matches.isEmpty() ? null : matches.get(selected);
        var snapshot = module == null ? null : runtime.developerSnapshot(module.descriptor().id());
        List<DeveloperDiagnostics.Fault> registration = runtime.registrationFaults();
        double half = (body.width() - 6) / 2;
        menu.field("dev-module-search", new UiRect(body.x(), body.y(), body.width(), 33), search,
                menu.tr("Find a module by name or ID", "Modul nach Name oder ID suchen"), 120, value -> {
                    search = value;
                    selected = 0;
                    menu.resetScroll();
                });
        menu.button("dev-previous", new UiRect(body.x(), body.y() + 41, half, 33), menu.tr("Previous module", "Vorheriges Modul"),
                "", () -> select(menu, -1, matches.size()), false);
        menu.button("dev-next", new UiRect(body.x() + half + 6, body.y() + 41, half, 33), menu.tr("Next module", "Nächstes Modul"),
                "", () -> select(menu, 1, matches.size()), false);
        menu.button("dev-measure", new UiRect(body.x(), body.y() + 82, half, 33),
                runtime.measuringCallbacks() ? menu.tr("Stop timings", "Messung stoppen") : menu.tr("Measure callbacks", "Callbacks messen"),
                menu.tr("Collect timings for this game session", "Laufzeiten für diese Spielsitzung erfassen"),
                () -> runtime.measureCallbacks(!runtime.measuringCallbacks()), runtime.measuringCallbacks());
        menu.button("dev-preview", new UiRect(body.x() + half + 6, body.y() + 82, half, 33),
                menu.tr("Copy diagnostics for coding AI", "Diagnose für Coding-KI kopieren"),
                menu.tr("Review the local report before copying", "Lokalen Bericht vor dem Kopieren prüfen"), () -> {
                    preview = DeveloperDiagnostics.export(KyveroRuntime.VERSION, ModuleProvider.API_VERSION,
                            host.versions(), snapshot, registration);
                    previewRows = List.of();
                    copied = false;
                    menu.resetScroll();
                }, false);

        List<Row> rows = new ArrayList<>();
        if (module == null) {
            rows.add(new Row(menu.tr("No matching modules", "Keine passenden Module"), "", false));
        } else {
            rows.add(new Row(module.descriptor().name().get(runtime.german()),
                    (selected + 1) + " / " + matches.size(), false));
            rows.add(new Row(module.descriptor().id(), menu.tr("Mod version ", "Mod-Version ") + snapshot.version(), false));
            rows.add(new Row(menu.tr("Registered · API compatible", "Registriert · API-kompatibel"),
                    snapshot.provider() + " · " + snapshot.apiVersion() + " → " + ModuleProvider.API_VERSION, false));
            boolean blocked = snapshot.wanted() && snapshot.requirements().stream()
                    .anyMatch(item -> item.required() && !item.status().equals("AVAILABLE"));
            rows.add(new Row(menu.tr("Activation", "Aktivierung") + " · " + state(menu, snapshot.state()),
                    blocked ? menu.tr("Waiting for a required service", "Wartet auf einen Pflichtdienst") : "", blocked));
            var active = snapshot.active();
            rows.add(new Row(menu.tr("Active scheduled tasks and event subscriptions", "Aktive Aufgaben und Ereignis-Abos"),
                    active.tasks() + " / " + active.events(), false));
            rows.add(new Row(menu.tr("Active and editable HUD displays", "Aktive und bearbeitbare HUD-Anzeigen"),
                    active.huds() + " / " + snapshot.editableHuds(), false));
            rows.add(new Row(menu.tr("Tick / world / key callbacks", "Tick- / Welt- / Tasten-Callbacks"),
                    active.ticks() + " / " + active.worldCallbacks() + " / " + active.functionKeys(), false));
            rows.add(new Row(menu.tr("Published services", "Veröffentlichte Dienste"),
                    snapshot.published().size() + " · " + active.legacyServices() + menu.tr(" legacy", " bisherige"), false));
            snapshot.published().forEach(service -> rows.add(new Row(service.toString(), "", false)));
            snapshot.legacyPublished().forEach(service -> rows.add(new Row(service, menu.tr("Legacy service", "Bisheriger Dienst"), false)));
            for (var item : snapshot.requirements()) {
                String type = item.required() ? menu.tr("Required · ", "Erforderlich · ") : menu.tr("Optional · ", "Optional · ");
                String detail = switch (item.status()) {
                    case "AVAILABLE" -> menu.tr("Available from ", "Verfügbar von ") + item.provider();
                    case "INCOMPATIBLE" -> menu.tr("Incompatible offer · ", "Inkompatibles Angebot · ") + item.offered();
                    default -> menu.tr("No active provider", "Kein aktiver Anbieter");
                };
                rows.add(new Row(type + item.requested(), detail, !item.status().equals("AVAILABLE")));
            }
            for (var conflict : snapshot.conflicts()) {
                rows.add(new Row(menu.tr("Conflict · ", "Konflikt · ") + conflict.resource(),
                        menu.tr("Claimed by ", "Beansprucht von ") + conflict.owner(), true));
            }
            appendFaults(menu, rows, snapshot.faults());
            if (snapshot.timings().samples() > 0) {
                rows.add(new Row(menu.tr("Measured callbacks", "Gemessene Callbacks"), snapshot.timings().summary(runtime.german()), false));
            }
        }
        if (!registration.isEmpty()) {
            rows.add(new Row(menu.tr("Provider registration errors", "Fehler bei der Provider-Registrierung"), "", true));
            appendFaults(menu, rows, registration);
        }
        drawRows(menu, below(body, 124), rows);
    }

    private void drawPreview(KyveroMenu menu, UiRect body) {
        double half = (body.width() - 6) / 2;
        menu.button("dev-back", new UiRect(body.x(), body.y(), half, 33), menu.tr("Back", "Zurück"), "", () -> {
            preview = null;
            menu.resetScroll();
        }, false);
        menu.button("dev-copy", new UiRect(body.x() + half + 6, body.y(), half, 33),
                copied ? menu.tr("Copied locally", "Lokal kopiert") : menu.tr("Copy preview", "Vorschau kopieren"),
                "", () -> {
                    host.copyText(preview);
                    copied = true;
                }, copied);
        if (previewRows.isEmpty() || body.width() != previewWidth || previewGerman != runtime.german()) {
            var lines = new ArrayList<Row>();
            lines.add(new Row(menu.tr("Local preview", "Lokale Vorschau"),
                    menu.tr("Only the text below is copied.", "Nur der folgende Text wird kopiert."), false));
            for (String line : preview.split("\n")) {
                for (String part : menu.wrapped(line, 13, Math.max(1, (body.width() - 9) * .55 - 11))) {
                    lines.add(new Row(part, "", false));
                }
            }
            previewRows = List.copyOf(lines);
            previewWidth = body.width();
            previewGerman = runtime.german();
        }
        drawRows(menu, below(body, 41), previewRows);
    }

    private void select(KyveroMenu menu, int offset, int size) {
        if (size == 0) return;
        selected = Math.floorMod(selected + offset, size);
        menu.resetScroll();
    }

    private static void drawRows(KyveroMenu menu, UiRect region, List<Row> rows) {
        menu.beginScroll(region, rows.size() * 42.0, false);
        double scroll = menu.scrollOffset();
        int first = Math.max(0, (int) (scroll / 42) - 1);
        int last = Math.min(rows.size(), (int) Math.ceil((scroll + region.height()) / 42) + 1);
        for (int i = first; i < last; i++) {
            var row = rows.get(i);
            menu.rowLabel(new UiRect(region.x(), region.y() + i * 42 - scroll, region.width() - 9, 37),
                    row.label(), row.detail(), row.warning());
        }
        menu.endScroll(region, false);
    }

    private static UiRect below(UiRect region, int y) {
        return new UiRect(region.x(), region.y() + y, region.width(), Math.max(1, region.height() - y));
    }

    private static void appendFaults(KyveroMenu menu, List<Row> rows, List<DeveloperDiagnostics.Fault> faults) {
        for (var fault : faults) {
            rows.add(new Row(menu.tr("Error · ", "Fehler · ") + fault.owner(), fault.operation() + " / " + fault.kind(), true));
        }
    }

    private static String state(KyveroMenu menu, dev.kyvero.api.ModuleState state) {
        return switch (state) {
            case REGISTERED -> menu.tr("Registered", "Registriert");
            case DISABLED -> menu.tr("Disabled", "Deaktiviert");
            case ACTIVATING -> menu.tr("Activating", "Wird aktiviert");
            case ACTIVE -> menu.tr("Active", "Aktiv");
            case DEACTIVATING -> menu.tr("Deactivating", "Wird deaktiviert");
            case ERROR -> menu.tr("Error", "Fehler");
        };
    }
}
