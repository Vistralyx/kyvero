package dev.kyvero.core.ui;

import dev.kyvero.api.ModuleDescriptor;
import dev.kyvero.core.KyveroRuntime;
import dev.kyvero.core.config.PlayContext;
import dev.kyvero.core.config.ProfileAssignment;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class AutomaticProfilesPanel {
    private static final int ROW_HEIGHT = 42;
    private static final int GAP = 6;
    private final KyveroRuntime runtime;
    private boolean visible;
    private ProfileAssignment draft;
    private Permission permission;
    private String search = "";

    private enum Permission { ENABLE, DISABLE }

    AutomaticProfilesPanel(KyveroRuntime runtime) {
        this.runtime = runtime;
    }

    boolean visible() { return visible; }

    void show() { visible = true; }

    void hide() {
        visible = false;
        draft = null;
        permission = null;
        search = "";
    }

    boolean escape(KyveroMenu menu) {
        if (!visible) return false;
        if (permission != null) {
            permission = null;
        } else if (draft != null) {
            draft = null;
        } else {
            hide();
        }
        menu.resetScroll();
        return true;
    }

    void draw(KyveroMenu menu, UiRect body) {
        if (permission != null) {
            drawPermissions(menu, body);
        } else if (draft != null) {
            drawDraft(menu, body);
        } else {
            drawAssignments(menu, body);
        }
    }

    private void drawAssignments(KyveroMenu menu, UiRect body) {
        menu.button("auto-back", column(body, 0, 3), menu.tr("Profiles", "Profile"), "",
                () -> escape(menu), false);
        menu.button("auto-server", column(body, 1, 3), menu.tr("Add server", "Server hinzufügen"), "",
                () -> enterTarget(menu, PlayContext.Kind.SERVER), false);
        menu.button("auto-world", column(body, 2, 3), menu.tr("Add world", "Welt hinzufügen"), "",
                () -> enterTarget(menu, PlayContext.Kind.WORLD), false);

        PlayContext current = runtime.playContext();
        double top = body.y() + 38;
        if (current != null) {
            UiRect tools = new UiRect(body.x(), top, body.width(), 32);
            int columns = runtime.manualProfileOverride() ? 2 : 1;
            menu.button("auto-current", column(tools, 0, columns), menu.tr("Use current connection", "Aktuelle Verbindung"),
                    current.identity(), () -> edit(menu, current), false);
            if (runtime.manualProfileOverride()) {
                menu.button("auto-resume", column(tools, 1, columns), menu.tr("Resume automation", "Automatik fortsetzen"),
                        "", runtime::resumeAutomaticProfile, true);
            }
            top += 38;
        }
        List<ProfileAssignment> assignments = runtime.config().assignments();
        UiRect list = list(body, top);
        menu.beginScroll(list, Math.max(1, assignments.size()) * ROW_HEIGHT, false);
        if (assignments.isEmpty()) {
            menu.rowLabel(entry(list, 0, 0), menu.tr("No assignments yet", "Noch keine Zuordnungen"),
                    menu.tr("Add a server or a singleplayer world.", "Füge einen Server oder eine Einzelspielerwelt hinzu."), false);
        }
        for (int i = first(menu); i < last(menu, list, assignments.size()); i++) {
            ProfileAssignment assignment = assignments.get(i);
            UiRect row = entry(list, i, menu.scrollOffset());
            menu.rowLabel(row, targetName(menu, assignment.target()), assignment.target().identity(), false);
            menu.button("auto-assignment-" + i, menu.rowAction(row), assignment.profile(), assignment.target().identity(),
                    () -> edit(menu, assignment.target()), assignment.equals(runtime.automaticProfile()));
        }
        menu.endScroll(list, false);
    }

    private void enterTarget(KyveroMenu menu, PlayContext.Kind kind) {
        boolean server = kind == PlayContext.Kind.SERVER;
        String title = server ? menu.tr("Server address", "Serveradresse") : menu.tr("World folder", "Weltordner");
        String detail = server ? menu.tr("Example: play.example.net:25566", "Beispiel: play.example.net:25566")
                : menu.tr("Enter the save-folder name shown under saves.", "Gib den Ordnernamen unter saves ein.");
        menu.textDialog(title, detail, "", 255, id -> edit(menu, new PlayContext(kind, id)));
    }

    private void edit(KyveroMenu menu, PlayContext target) {
        ProfileAssignment existing = runtime.config().assignment(target);
        draft = existing == null ? ProfileAssignment.defaults(target, runtime.config().activeProfile()) : existing;
        menu.resetScroll();
    }

    private void drawDraft(KyveroMenu menu, UiRect body) {
        ProfileAssignment snapshot = draft;
        menu.button("auto-draft-back", column(body, 0, 3), menu.tr("Cancel", "Abbrechen"), "", () -> escape(menu), false);
        menu.button("auto-draft-save", column(body, 1, 3), menu.tr("Save", "Speichern"), "", () -> {
            runtime.saveProfileAssignment(draft);
            escape(menu);
        }, true);
        if (runtime.config().assignment(snapshot.target()) != null) {
            menu.button("auto-draft-delete", column(body, 2, 3), menu.tr("Remove", "Entfernen"), "", () ->
                    menu.confirm(menu.tr("Remove assignment?", "Zuordnung entfernen?"), snapshot.target().identity(), () -> {
                        runtime.removeProfileAssignment(snapshot.target());
                        escape(menu);
                    }), false);
        }
        UiRect list = list(body, body.y() + 39);
        menu.beginScroll(list, 8 * ROW_HEIGHT, false);
        double scroll = menu.scrollOffset();
        menu.rowLabel(entry(list, 0, scroll), targetName(menu, snapshot.target()), snapshot.target().identity(), false);
        option(menu, entry(list, 1, scroll), "profile", menu.tr("Profile to apply", "Zu übernehmendes Profil"),
                snapshot.profile(), () -> {
                    List<String> profiles = runtime.config().profiles();
                    int next = (profiles.indexOf(draft.profile()) + 1) % profiles.size();
                    draft = draft.withProfile(profiles.get(next));
                }, true);
        option(menu, entry(list, 2, scroll), "appearance", menu.tr("Appearance", "Darstellung"),
                use(menu, snapshot.appearance()), () -> draft = draft.withSections(!draft.appearance(), draft.settings(), draft.hud()),
                snapshot.appearance());
        option(menu, entry(list, 3, scroll), "settings", menu.tr("Module settings and bindings", "Moduleinstellungen und Tasten"),
                use(menu, snapshot.settings()), () -> draft = draft.withSections(draft.appearance(), !draft.settings(), draft.hud()),
                snapshot.settings());
        option(menu, entry(list, 4, scroll), "hud", menu.tr("HUD layout", "HUD-Layout"),
                use(menu, snapshot.hud()), () -> draft = draft.withSections(draft.appearance(), draft.settings(), !draft.hud()), snapshot.hud());
        option(menu, entry(list, 5, scroll), "enable", menu.tr("Allow automatic activation", "Automatisches Einschalten"),
                count(menu, snapshot.enable()), () -> editPermissions(menu, Permission.ENABLE), !snapshot.enable().isEmpty());
        option(menu, entry(list, 6, scroll), "disable", menu.tr("Allow automatic deactivation", "Automatisches Ausschalten"),
                count(menu, snapshot.disable()), () -> editPermissions(menu, Permission.DISABLE), !snapshot.disable().isEmpty());
        menu.rowLabel(entry(list, 7, scroll), menu.tr("Manual selection overrides this session", "Manuelle Auswahl übersteuert diese Sitzung"),
                menu.tr("The profile is eligible again when you reconnect.", "Beim erneuten Verbinden kann das Profil wieder greifen."), false);
        menu.endScroll(list, false);
    }

    private void editPermissions(KyveroMenu menu, Permission value) {
        permission = value;
        search = "";
        menu.resetScroll();
    }

    private void drawPermissions(KyveroMenu menu, UiRect body) {
        boolean enabling = permission == Permission.ENABLE;
        Set<String> selected = enabling ? draft.enable() : draft.disable();
        boolean all = selected.contains("*");
        menu.button("auto-rights-back", column(body, 0, 3), menu.tr("Done", "Fertig"), "", () -> escape(menu), false);
        menu.button("auto-rights-all", column(body, 1, 3), menu.tr("Allow all", "Alle erlauben"), "",
                () -> draft = draft.withPermissions(enabling, Set.of("*")), all);
        menu.button("auto-rights-clear", column(body, 2, 3), menu.tr("Clear", "Leeren"), "",
                () -> draft = draft.withPermissions(enabling, Set.of()), false);
        menu.field("auto-rights-search", new UiRect(body.x(), body.y() + 38, body.width(), 33), search,
                enabling ? menu.tr("Search modules to allow activation", "Module zum Einschalten suchen")
                        : menu.tr("Search modules to allow deactivation", "Module zum Ausschalten suchen"), 160, value -> {
                    search = value;
                    menu.resetScroll();
                });
        var modules = runtime.catalog().query(search, "all", "all", false, runtime.german(), "name");
        UiRect list = list(body, body.y() + 78);
        menu.beginScroll(list, Math.max(1, modules.size()) * ROW_HEIGHT, false);
        if (modules.isEmpty()) menu.rowLabel(entry(list, 0, 0), menu.tr("No matching modules", "Keine passenden Module"), "", false);
        for (int i = first(menu); i < last(menu, list, modules.size()); i++) {
            ModuleDescriptor module = modules.get(i).descriptor();
            String id = module.id();
            UiRect row = entry(list, i, menu.scrollOffset());
            boolean allowed = all || selected.contains(id);
            menu.rowLabel(row, module.name().get(runtime.german()), id, false);
            menu.button("auto-rights-" + id, menu.rowAction(row), allowed ? menu.tr("Allowed", "Erlaubt") : menu.tr("Blocked", "Gesperrt"),
                    all ? menu.tr("Clear the all-modules permission before selecting individual modules.",
                            "Leere die Freigabe für alle Module vor der Einzelauswahl.") : id, () -> {
                        if (all) return;
                        Set<String> ids = new HashSet<>(selected);
                        if (!ids.remove(id)) ids.add(id);
                        draft = draft.withPermissions(enabling, ids);
                    }, allowed);
        }
        menu.endScroll(list, false);
    }

    private static void option(KyveroMenu menu, UiRect row, String id, String label, String value, Runnable action, boolean active) {
        menu.rowLabel(row, label, "", false);
        menu.button("auto-draft-" + id, menu.rowAction(row), value, label, action, active);
    }

    private static String use(KyveroMenu menu, boolean flag) {
        return flag ? menu.tr("Apply", "Übernehmen") : menu.tr("Keep base", "Basis behalten");
    }

    private static String count(KyveroMenu menu, Set<String> permissions) {
        if (permissions.contains("*")) return menu.tr("All", "Alle");
        if (permissions.isEmpty()) return menu.tr("None", "Keine");
        return permissions.size() + menu.tr(" allowed", " erlaubt");
    }

    private static String targetName(KyveroMenu menu, PlayContext target) {
        return target.kind() == PlayContext.Kind.SERVER ? menu.tr("Server", "Server") : menu.tr("Singleplayer world", "Einzelspielerwelt");
    }

    private static UiRect column(UiRect region, int index, int columns) {
        double width = (region.width() - (columns - 1) * GAP) / columns;
        return new UiRect(region.x() + index * (width + GAP), region.y(), width, 32);
    }

    private static UiRect list(UiRect body, double y) {
        return new UiRect(body.x(), y, body.width(), Math.max(0, body.bottom() - y));
    }

    private static UiRect entry(UiRect list, int index, double scroll) {
        return new UiRect(list.x(), list.y() + index * ROW_HEIGHT - scroll, list.width() - 9, 37);
    }

    private static int first(KyveroMenu menu) {
        return Math.max(0, (int) (menu.scrollOffset() / ROW_HEIGHT) - 1);
    }

    private static int last(KyveroMenu menu, UiRect list, int count) {
        return Math.min(count, (int) Math.ceil((menu.scrollOffset() + list.height()) / ROW_HEIGHT) + 1);
    }
}
