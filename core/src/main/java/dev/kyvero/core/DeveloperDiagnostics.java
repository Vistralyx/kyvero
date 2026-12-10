package dev.kyvero.core;

import dev.kyvero.api.ModuleState;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Local, structured developer data. The export accepts no raw messages or stack traces. */
public final class DeveloperDiagnostics {
    private static final Pattern VERSION = Pattern.compile("[0-9]{1,4}(?:\\.[0-9]{1,5}){0,4}"
            + "(?:-(?:alpha|beta|rc)(?:[.-]?[0-9]{1,5})?)?(?:\\+[0-9]{1,5}(?:\\.[0-9]{1,5}){0,3})?");
    private static final Pattern HOST_VERSIONS = Pattern.compile(
            "Minecraft (\\S+) · Fabric Loader (\\S+) · Fabric API (\\S+)");

    private DeveloperDiagnostics() {}

    public record Active(int tasks, int events, int huds, int ticks, int worldCallbacks, int functionKeys, int legacyServices) {}
    public record Timing(long samples, long totalNanos, long maxNanos) {
        public String summary() {
            return summary(false);
        }

        public String summary(boolean german) {
            return samples == 0 ? (german ? "0 Messwerte" : "0 samples") : String.format(Locale.ROOT,
                    german ? "%d Messwerte · %.3f ms Mittel · %.3f ms Maximum" : "%d samples · %.3f ms mean · %.3f ms max",
                    samples, (double) totalNanos / samples / 1_000_000, maxNanos / 1_000_000.0);
        }
    }
    public record Service(String id, int major, int minor) {
        @Override public String toString() { return id + " " + major + "." + minor; }
    }
    public record Requirement(Service requested, boolean required, String status, Service offered, String provider) {}
    public record Conflict(String resource, String owner) {}
    public record Fault(String owner, String operation, String kind) {}
    public record Snapshot(String id, String version, String provider, String apiVersion, ModuleState state,
                           boolean wanted, int editableHuds, Active active, List<Service> published, List<String> legacyPublished,
                           List<Requirement> requirements, List<Conflict> conflicts, List<Fault> faults, Timing timings) {}

    static Fault fault(String owner, String operation, Throwable error) {
        String kind;
        if (error instanceof LinkageError) kind = "LinkageError";
        else if (error instanceof AssertionError) kind = "AssertionError";
        else if (error instanceof IllegalArgumentException) kind = "IllegalArgumentException";
        else if (error instanceof IllegalStateException) kind = "IllegalStateException";
        else if (error instanceof java.io.IOException) kind = "IOException";
        else if (error instanceof SecurityException) kind = "SecurityException";
        else if (error instanceof RuntimeException) kind = "RuntimeException";
        else kind = "Exception";
        return new Fault(owner, operation, kind);
    }

    public static String export(String coreVersion, String apiVersion, String hostVersions,
                                Snapshot snapshot, List<Fault> registrationFaults) {
        var text = new StringBuilder("KYVERO local diagnostic\n")
                .append("Core: ").append(version(coreVersion)).append(" | API: ").append(version(apiVersion)).append('\n');
        var versions = HOST_VERSIONS.matcher(hostVersions);
        if (versions.matches()) {
            text.append("Minecraft: ").append(version(versions.group(1)))
                    .append(" | Fabric Loader: ").append(version(versions.group(2)))
                    .append(" | Fabric API: ").append(version(versions.group(3))).append('\n');
        }
        if (snapshot != null) {
            text.append("Module: ").append(snapshot.id()).append(" | version: ").append(version(snapshot.version()))
                    .append(" | provider: ").append(snapshot.provider()).append('\n')
                    .append("Registered: yes | requested API: ").append(version(snapshot.apiVersion()))
                    .append(" | activation: ").append(snapshot.state()).append(" | enabled intent: ").append(snapshot.wanted()).append('\n');
            Active active = snapshot.active();
            text.append("Scheduled: ").append(active.tasks()).append(" | event subscriptions: ").append(active.events())
                    .append(" | HUD callbacks: ").append(active.huds()).append(" | editable HUDs: ").append(snapshot.editableHuds()).append('\n')
                    .append("Tick callbacks: ").append(active.ticks()).append(" | world callbacks: ").append(active.worldCallbacks())
                    .append(" | function keys: ").append(active.functionKeys()).append(" | legacy services: ").append(active.legacyServices()).append('\n');
            snapshot.published().forEach(service -> text.append("Published: ").append(service).append('\n'));
            snapshot.requirements().forEach(requirement -> {
                text.append(requirement.required() ? "Required: " : "Optional: ").append(requirement.requested())
                        .append(" — ").append(requirement.status());
                if (requirement.offered() != null) {
                    text.append(" (offered ").append(requirement.offered().major()).append('.')
                            .append(requirement.offered().minor()).append(" by ").append(requirement.provider()).append(')');
                }
                text.append('\n');
            });
            snapshot.conflicts().forEach(conflict -> text.append("Conflict: ").append(conflict.resource())
                    .append(" is claimed by ").append(conflict.owner()).append('\n'));
            snapshot.faults().forEach(fault -> addFault(text, fault));
            if (snapshot.timings().samples() > 0) text.append("Measured callbacks: ").append(snapshot.timings().summary()).append('\n');
        }
        registrationFaults.forEach(fault -> addFault(text, fault));
        return text.toString();
    }

    private static void addFault(StringBuilder text, Fault fault) {
        text.append("Error: ").append(fault.owner()).append(" | ").append(fault.operation())
                .append(" | ").append(fault.kind()).append('\n');
    }

    private static String version(String value) {
        return value != null && VERSION.matcher(value).matches() ? value : "unavailable";
    }
}
