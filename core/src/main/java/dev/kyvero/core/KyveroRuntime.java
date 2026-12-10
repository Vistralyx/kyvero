package dev.kyvero.core;

import dev.kyvero.api.EventKey;
import dev.kyvero.api.FeatureModule;
import dev.kyvero.api.Hud;
import dev.kyvero.api.HudWidget;
import dev.kyvero.api.Key;
import dev.kyvero.api.Label;
import dev.kyvero.api.ModuleContext;
import dev.kyvero.api.ModuleDescriptor;
import dev.kyvero.api.ModuleInfo;
import dev.kyvero.api.ModuleProvider;
import dev.kyvero.api.ModuleRegistry;
import dev.kyvero.api.ModuleScope;
import dev.kyvero.api.ModuleState;
import dev.kyvero.api.ServiceKey;
import dev.kyvero.api.ServiceRequirement;
import dev.kyvero.api.Setting;
import dev.kyvero.api.SettingsWidget;
import dev.kyvero.api.Subscription;
import dev.kyvero.api.ThemeTokens;
import dev.kyvero.core.config.CoreConfig;
import dev.kyvero.core.config.PlayContext;
import dev.kyvero.core.config.ProfileAssignment;
import dev.kyvero.core.hud.HudWidgets;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.VersionParsingException;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Pattern;

public final class KyveroRuntime {
    public static final String ENTRYPOINT = "kyvero:module_provider";
    public static final String VERSION = "0.1.2";
    private static final System.Logger LOG = System.getLogger("KYVERO");
    private static final Pattern MODULE_NAME = Pattern.compile("[a-z][a-z0-9_-]{0,63}");
    private static final Pattern MOD_ID = Pattern.compile("[a-z][a-z0-9_-]{1,63}");
    private static final Pattern TEXTURE = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern CATEGORY = Pattern.compile("[a-z][a-z0-9_-]{0,47}");
    private static final int CAPACITY = 10_000;

    private final Platform platform;
    private final CoreConfig config;
    private PlayContext playContext;
    private ProfileAssignment automaticProfile;
    private boolean manualOverride;
    private final HudWidgets hudWidgets;
    private final ModuleCatalog catalog = new ModuleCatalog(this);
    private final Map<String, Module> modules = new LinkedHashMap<>();
    private final Set<Activation> tickOwners = new LinkedHashSet<>();
    private final Set<Activation> hudOwners = new LinkedHashSet<>();
    private final Set<Activation> worldOwners = new LinkedHashSet<>();
    private final Map<Key, List<ManagedBinding>> managementKeys = new HashMap<>();
    private final Map<Key, List<DeclaredBinding>> declaredKeys = new HashMap<>();
    private final Map<Key, List<FunctionBinding>> functionKeys = new HashMap<>();
    private final Map<EventKey<?>, List<EventBinding<?>>> eventBindings = new HashMap<>();
    private final Map<Class<?>, Service> services = new HashMap<>();
    private final ModuleCollaboration collaboration = new ModuleCollaboration();
    private final Deque<DeveloperDiagnostics.Fault> registrationFaults = new ArrayDeque<>();
    private final Set<Module> serviceConsumers = new LinkedHashSet<>();
    private boolean measureCallbacks;
    private final PriorityQueue<Scheduled> scheduled = new PriorityQueue<>(Comparator.comparingLong(task -> task.when));
    private final List<String> diagnostics = new ArrayList<>();
    private final Registry readOnly = new Registry(null);
    private List<ModuleInfo> moduleSnapshot;
    private boolean discovered;
    private boolean started;
    private long lastNotification;

    public KyveroRuntime(Path configDir, Platform platform) {
        this.platform = Objects.requireNonNull(platform);
        config = new CoreConfig(configDir, message -> diagnose(message, null));
        hudWidgets = new HudWidgets(config);
    }

    public void discover() {
        checkThread();
        if (discovered || started) {
            return;
        }
        discovered = true;
        List<EntrypointContainer<ModuleProvider>> providers =
                FabricLoader.getInstance().getEntrypointContainers(ENTRYPOINT, ModuleProvider.class);
        providers.stream().sorted(Comparator.comparing(provider -> provider.getProvider().getMetadata().getId()))
                .forEach(provider -> loadProvider(provider.getProvider().getMetadata().getId(), provider::getEntrypoint));
        LOG.log(System.Logger.Level.INFO, "KYVERO registered {0} feature module(s)", modules.size());
    }

    // Package-private to exercise discovery with fixtures without a running game.
    void loadProvider(String sourceMod, Supplier<ModuleProvider> source) {
        checkThread();
        if (started) {
            throw new IllegalStateException("Registration has closed");
        }
        Registry registration = new Registry(sourceMod);
        String phase = "load provider";
        try {
            ModuleProvider provider = source.get();
            phase = "validate API compatibility";
            registration.apiVersion = provider.apiVersion();
            validateApi(registration.apiVersion);
            phase = "register modules";
            provider.registerModules(registration);
            for (Module module : registration.staged.values()) {
                modules.put(module.id(), module);
                moduleSnapshot = null;
                catalog.add(module.info);
                hudWidgets.add(module.id(), module.hudWidgets.values());
                module.state = ModuleState.DISABLED;
                if (!module.requirements.isEmpty()) serviceConsumers.add(module);
            }
        } catch (Exception | LinkageError | AssertionError error) {
            addFault(registrationFaults, MOD_ID.matcher(sourceMod).matches() ? sourceMod : "unknown-provider", phase, error);
            diagnose("Provider " + sourceMod + ": " + error.getMessage(), error);
        } finally {
            registration.closed = true;
            registration.staged.clear();
        }
    }

    private static void validateApi(String version) throws VersionParsingException {
        if (!version.matches("[0-9]+\\.[0-9]+\\.[0-9]+")) {
            throw new IllegalArgumentException("Expected a stable major.minor.patch API version");
        }
        SemanticVersion expected = SemanticVersion.parse(ModuleProvider.API_VERSION);
        SemanticVersion requested = SemanticVersion.parse(version);
        if (requested.getVersionComponent(0) != expected.getVersionComponent(0)
                || requested.getVersionComponent(1) != expected.getVersionComponent(1)
                || requested.getVersionComponent(2) > expected.getVersionComponent(2)
                || requested.getPrereleaseKey().isPresent()) {
            throw new IllegalArgumentException("API " + version + " is incompatible with " + ModuleProvider.API_VERSION);
        }
    }

    public void start() {
        checkThread();
        if (started) return;
        started = true;
        platform.setMenuKey(config.menuKey());
        applyProfile();
    }

    public void stop() {
        checkThread();
        if (!started) return;
        modules.values().forEach(module -> deactivate(module, false));
        started = false;
        config.flush();
    }

    public void tick() {
        checkThread();
        if (!started) return;
        reconcileRequirements();
        long now = System.nanoTime();
        // Tasks submitted by a task itself are deferred to a later tick.
        List<Scheduled> due = new ArrayList<>();
        while (!scheduled.isEmpty() && now - scheduled.peek().when >= 0) {
            due.add(scheduled.remove());
        }
        for (Scheduled task : due) {
            task.owner.tasks.remove(task);
            if (!task.cancelled) task.owner.guard(task.callback);
        }
        for (Activation activation : List.copyOf(tickOwners)) {
            activation.guardList(activation.ticks, Runnable::run);
        }
        config.flushIfDue();
    }

    public void worldChanged(boolean present) {
        checkThread();
        if (!started) return;
        for (Activation activation : List.copyOf(worldOwners)) {
            activation.guardList(activation.worlds, handler -> handler.accept(present));
        }
    }

    public void renderHud(Hud hud) {
        checkThread();
        if (!started || !platform.hasWorld()) return;
        for (Activation activation : List.copyOf(hudOwners)) {
            activation.guardList(activation.huds, handler -> handler.accept(hud));
        }
    }

    public void keyPressed(Key key) {
        checkThread();
        if (!started || key.equals(Key.NONE) || key.equals(menuKey())) return;
        // A management press takes precedence for that module in this event.
        Set<String> toggled = new HashSet<>();
        List<FunctionBinding> functions = functionKeys.getOrDefault(key, List.of());
        for (ManagedBinding binding : managementKeys.getOrDefault(key, List.of())) {
            Module module = binding.module;
            toggled.add(module.id());
            setEnabled(module.id(), !module.wantsEnabled);
        }
        for (FunctionBinding binding : functions) {
            if (!toggled.contains(binding.owner.module.id())) {
                binding.owner.guard(binding.callback);
            }
        }
    }

    public CoreConfig config() { return config; }
    public HudWidgets hudWidgets() { return hudWidgets; }

    public ModuleCatalog catalog() { return catalog; }

    public ModuleRegistry registry() { return readOnly; }

    public List<ModuleInfo> modules() {
        if (moduleSnapshot == null) {
            moduleSnapshot = modules.values().stream().map(module -> module.info).toList();
        }
        return moduleSnapshot;
    }

    public int moduleCount() { return modules.size(); }

    public Optional<ModuleInfo> find(String id) { return readOnly.find(id); }

    public ModuleState state(String id) { return readOnly.state(id); }

    public boolean activationRequested(String id) {
        Module module = modules.get(id);
        return module != null && module.wantsEnabled;
    }

    public boolean german() {
        return switch (config.appearance().language()) {
            case "de" -> true;
            case "game" -> platform.german();
            default -> false;
        };
    }

    public String keyName(Key key) { return platform.keyName(key); }

    public List<String> diagnostics() { return List.copyOf(diagnostics); }

    public List<DeveloperDiagnostics.Fault> registrationFaults() { return List.copyOf(registrationFaults); }

    public boolean measuringCallbacks() { return measureCallbacks; }

    public void measureCallbacks(boolean enabled) {
        checkThread();
        measureCallbacks = enabled;
    }

    public DeveloperDiagnostics.Snapshot developerSnapshot(String id) {
        checkThread();
        Module module = required(id);
        Activation scope = module.activation;
        var active = scope == null ? new DeveloperDiagnostics.Active(0, 0, 0, 0, 0, 0, 0)
                : new DeveloperDiagnostics.Active(scope.tasks.size(), scope.events.size(), scope.huds.size(),
                scope.ticks.size(), scope.worlds.size(), scope.keys.size(), scope.published.size());
        var offered = scope == null ? List.<DeveloperDiagnostics.Service>of()
                : scope.collaborationLease.publications().stream().map(KyveroRuntime::serviceDisplay).toList();
        var legacyOffered = scope == null ? List.<String>of()
                : scope.published.stream().map(Class::getName).sorted().toList();
        var conflicts = scope == null ? List.<DeveloperDiagnostics.Conflict>of()
                : scope.collaborationLease.conflicts().stream()
                .map(conflict -> new DeveloperDiagnostics.Conflict(conflict.resource(), conflict.owner())).toList();
        var required = module.requirements.values().stream().map(collaboration::dependency)
                .map(item -> new DeveloperDiagnostics.Requirement(serviceDisplay(item.requirement().key()),
                        item.requirement().required(), item.availability().name(),
                        item.offered() == null ? null : serviceDisplay(item.offered()), item.provider())).toList();
        return new DeveloperDiagnostics.Snapshot(id, module.info.descriptor().version(), module.info.sourceMod(),
                module.apiVersion, module.state, module.wantsEnabled, module.hudWidgets.size(), active, offered, legacyOffered,
                required, conflicts, List.copyOf(module.faults), new DeveloperDiagnostics.Timing(
                        module.callbackSamples, module.callbackNanos, module.maxCallbackNanos));
    }

    private static DeveloperDiagnostics.Service serviceDisplay(ServiceKey<?> key) {
        return new DeveloperDiagnostics.Service(key.id(), key.major(), key.minor());
    }

    private static void addFault(Deque<DeveloperDiagnostics.Fault> target, String owner, String operation, Throwable error) {
        if (target.size() == 8) target.removeLast();
        target.addFirst(DeveloperDiagnostics.fault(owner, operation, error));
    }

    private static void measure(Module module, long nanos) {
        module.callbackSamples++;
        module.callbackNanos += nanos;
        module.maxCallbackNanos = Math.max(module.maxCallbackNanos, nanos);
    }

    private void requestActivation(Module module, boolean enabled) {
        module.wantsEnabled = enabled;
        if (enabled) activate(module);
        else deactivate(module, false);
    }

    private boolean requirementsMet(Module module) {
        return module.requirements.values().stream()
                .filter(ServiceRequirement::required).allMatch(requirement -> collaboration.satisfies(requirement.key()));
    }

    private void reconcileRequirements() {
        while (collaboration.takeChanged()) {
            for (Module module : serviceConsumers) {
                if (module.state == ModuleState.ACTIVE && !requirementsMet(module)) deactivate(module, false);
            }
            for (Module module : serviceConsumers) {
                if (module.wantsEnabled && module.state == ModuleState.DISABLED && requirementsMet(module)) activate(module);
            }
        }
    }

    public boolean setEnabled(String id, boolean enabled) {
        checkThread();
        Module module = required(id);
        if (!started) return false;
        if (enabled) {
            config.requireModuleSpace(id);
        }
        requestActivation(module, enabled);
        reconcileRequirements();
        boolean active = module.state == ModuleState.ACTIVE;
        config.setEnabled(id, module.wantsEnabled);
        return active == enabled && module.state != ModuleState.ERROR;
    }

    private void activate(Module module) {
        if (module.state == ModuleState.ACTIVE || module.state == ModuleState.ACTIVATING
                || module.state == ModuleState.DEACTIVATING) return;
        if (!requirementsMet(module)) {
            module.state = ModuleState.DISABLED;
            catalog.invalidate();
            return;
        }
        Activation scope = new Activation(module);
        module.activation = scope;
        module.state = ModuleState.ACTIVATING;
        try {
            module.feature.activate(module.context, scope);
            module.state = ModuleState.ACTIVE;
            if (!scope.ticks.isEmpty()) tickOwners.add(scope);
            if (!scope.huds.isEmpty()) hudOwners.add(scope);
            if (!scope.worlds.isEmpty()) worldOwners.add(scope);
            scope.refreshKeys();
        } catch (Exception | LinkageError | AssertionError error) {
            fail(module, "activation", error);
        }
        catalog.invalidate();
    }

    private void deactivate(Module module, boolean failed) {
        if (module.state == ModuleState.DEACTIVATING) return;
        if (module.activation == null) {
            module.state = failed ? ModuleState.ERROR : ModuleState.DISABLED;
            catalog.invalidate();
            return;
        }
        module.state = ModuleState.DEACTIVATING;
        Activation scope = module.activation;
        module.activation = null;
        scope.close();
        try {
            module.feature.deactivate(module.context);
        } catch (Exception | LinkageError | AssertionError error) {
            addFault(module.faults, module.id(), "deactivation", error);
            diagnose("Module " + module.id() + " during deactivation", error);
            failed = true;
        }
        module.state = failed || scope.cleanupFailed ? ModuleState.ERROR : ModuleState.DISABLED;
        catalog.invalidate();
    }

    private void fail(Module module, String operation, Throwable error) {
        addFault(module.faults, module.id(), operation, error);
        diagnose("Module " + module.id() + " during " + operation, error);
        deactivate(module, true);
        module.wantsEnabled = false;
        config.setEnabled(module.id(), false);
        maybeNotify(Label.of("Module error: " + module.id(), "Modulfehler: " + module.id()));
    }

    public <T> T get(String id, Setting<T> setting) {
        return readSetting(required(id), setting);
    }

    @SuppressWarnings("unchecked")
    private <T> T readSetting(Module module, Setting<T> setting) {
        checkSetting(module, setting);
        var stored = config.setting(module.id(), setting.id());
        if (stored == null) return setting.defaultValue();
        try {
            Object value = CoreConfig.decodeSetting(setting, stored);
            if (setting.valid(value)) return (T) value;
            throw new IllegalArgumentException("Value outside allowed range");
        } catch (RuntimeException | LinkageError | AssertionError error) {
            if (module.badSettings.add(setting.id())) {
                addFault(module.faults, module.id(), "validate saved setting", error);
                diagnose("Setting " + module.id() + "/" + setting.id() + ": " + error.getMessage(), null);
            }
            return setting.defaultValue();
        }
    }

    public <T> void set(String id, Setting<T> setting, T value) {
        checkThread();
        Module module = required(id);
        checkSetting(module, setting);
        if (!setting.valid(value)) throw new IllegalArgumentException("Invalid value for " + setting.id());
        config.setSetting(id, setting.id(), CoreConfig.encodeSetting(setting, value));
        module.badSettings.remove(setting.id());
        refreshKey(module, setting);
    }

    public void resetSetting(String id, Setting<?> setting) {
        checkThread();
        Module module = required(id);
        checkSetting(module, setting);
        config.setSetting(id, setting.id(), null);
        module.badSettings.remove(setting.id());
        refreshKey(module, setting);
    }

    public boolean settingVisible(String id, Setting<?> setting) {
        Module module = required(id);
        checkSetting(module, setting);
        try {
            return setting.visible(module.context);
        } catch (RuntimeException | LinkageError | AssertionError error) {
            if (module.badVisibility.add(setting.id())) {
                addFault(module.faults, module.id(), "evaluate setting visibility", error);
                diagnose("Visibility " + id + "/" + setting.id(), error);
            }
            return false;
        }
    }

    public List<SettingsWidget> settingsWidgets(String moduleId) {
        return List.copyOf(required(moduleId).widgets.values());
    }

    public void runSettingsWidget(String moduleId, String widgetId) {
        checkThread();
        Module module = required(moduleId);
        SettingsWidget widget = module.widgets.get(widgetId);
        if (widget == null) throw new IllegalArgumentException("Unknown settings widget " + widgetId);
        if (module.activation != null) module.activation.guard(() -> widget.onAction().accept(module.context));
    }

    public void resetModule(String id) {
        checkThread();
        Module module = required(id);
        requestActivation(module, false);
        config.resetModule(id);
        module.badSettings.clear();
        module.badVisibility.clear();
        rebuildManagementKeys();
        refreshDeclaredKeys(module);
        catalog.invalidate();
    }

    private void refreshKey(Module module, Setting<?> setting) {
        if (setting.type() == Setting.Type.KEY) {
            refreshDeclaredKeys(module);
            if (module.activation != null) module.activation.refreshKeys();
        }
    }

    private void refreshDeclaredKeys(Module module) {
        for (Key key : module.declaredKeys) {
            List<DeclaredBinding> owners = declaredKeys.get(key);
            if (owners == null) continue;
            owners.removeIf(owner -> owner.module == module);
            if (owners.isEmpty()) declaredKeys.remove(key);
        }
        module.declaredKeys.clear();
        for (Setting<Key> setting : module.keySettings) {
            Key key = readSetting(module, setting);
            if (key.equals(Key.NONE)) continue;
            declaredKeys.computeIfAbsent(key, absent -> new ArrayList<>()).add(new DeclaredBinding(module, setting));
            module.declaredKeys.add(key);
        }
    }

    private static void checkSetting(Module module, Setting<?> setting) {
        if (module.settings.get(setting.id()) != setting) {
            throw new IllegalArgumentException("Undeclared setting " + module.id() + "/" + setting.id());
        }
    }

    public Key menuKey() { return config.menuKey(); }

    public void setMenuKey(Key key) {
        checkThread();
        config.setMenuKey(key);
        platform.setMenuKey(key);
    }

    public void menuKeyChanged(Key key) {
        checkThread();
        config.setMenuKey(key);
    }

    public Key managementKey(String id) { return config.managementKey(id); }

    public void setManagementKey(String id, Key key) {
        checkThread();
        required(id);
        config.setManagementKey(id, key);
        rebuildManagementKeys();
    }

    public boolean favorite(String id) { return config.favorite(id); }

    public void setFavorite(String id, boolean favorite) {
        checkThread();
        required(id);
        config.setFavorite(id, favorite);
        catalog.invalidate();
    }

    public List<String> conflicts(Key key) {
        if (key.equals(Key.NONE)) return List.of();
        List<String> users = new ArrayList<>();
        if (key.equals(menuKey())) users.add("KYVERO");
        platform.externalBindings().forEach((label, binding) -> {
            if (binding.equals(key)) users.add(label);
        });
        for (ManagedBinding binding : managementKeys.getOrDefault(key, List.of())) {
            users.add(binding.module.id() + " (" + (german() ? "Verwaltung" : "toggle") + ")");
        }
        for (DeclaredBinding binding : declaredKeys.getOrDefault(key, List.of())) {
            users.add(binding.module.id() + " / " + binding.setting.label().get(german()));
        }
        collaboration.inputOwner(key).ifPresent(owner -> {
            boolean alreadyListed = managementKeys.getOrDefault(key, List.of()).stream()
                    .anyMatch(binding -> binding.module.id().equals(owner))
                    || declaredKeys.getOrDefault(key, List.of()).stream().anyMatch(binding -> binding.module.id().equals(owner));
            if (!alreadyListed) users.add(owner + (german() ? " (beansprucht)" : " (claimed)"));
        });
        return users.size() > 1 ? List.copyOf(users) : List.of();
    }

    public void createProfile(String name) {
        checkThread();
        config.createProfile(name);
        selectProfile(name);
    }

    public void duplicateProfile(String name) {
        checkThread();
        config.duplicateProfile(name);
        selectProfile(name);
    }

    public void renameProfile(String name) {
        checkThread();
        config.renameProfile(name);
        if (automaticProfile != null) {
            automaticProfile = wantedAssignment();
        }
    }

    public void selectProfile(String name) {
        checkThread();
        if (!config.profiles().contains(name)) throw new IllegalArgumentException("Unknown profile");
        if (playContext != null && config.assignment(playContext) != null) manualOverride = true;
        if (name.equals(config.activeProfile()) && automaticProfile == null) return;
        modules.values().forEach(module -> deactivate(module, false));
        automaticProfile = null;
        config.useAssignment(null);
        config.selectProfile(name);
        applyProfile();
    }

    public void deleteProfile(String name) {
        checkThread();
        if (config.profiles().size() > 1 && (name.equals(config.activeProfile())
                || automaticProfile != null && name.equals(automaticProfile.profile()))) {
            modules.values().forEach(module -> deactivate(module, false));
            config.deleteProfile(name);
            automaticProfile = wantedAssignment();
            config.useAssignment(automaticProfile);
            applyProfile();
        } else {
            config.deleteProfile(name);
        }
    }

    public void importProfile(Path source, String name) throws IOException {
        checkThread();
        config.importProfile(source, name, (id, values) -> {
            Module module = modules.get(id);
            if (module == null) return;
            for (Setting<?> setting : module.settings.values()) {
                var stored = values.get(setting.id());
                if (stored != null && !setting.valid(CoreConfig.decodeSetting(setting, stored))) {
                    throw new IllegalArgumentException("Invalid imported value for " + id + "/" + setting.id());
                }
            }
        });
        selectProfile(name);
    }

    public PlayContext playContext() { return playContext; }

    public ProfileAssignment automaticProfile() { return automaticProfile; }

    public boolean manualProfileOverride() { return manualOverride; }

    public void setPlayContext(PlayContext target) {
        checkThread();
        if (!Objects.equals(playContext, target)) {
            playContext = target;
            manualOverride = false;
            refreshAutomaticProfile();
        }
    }

    public void saveProfileAssignment(ProfileAssignment assignment) {
        checkThread();
        config.saveAssignment(assignment);
        refreshAutomaticProfile();
    }

    public void removeProfileAssignment(PlayContext target) {
        checkThread();
        config.removeAssignment(target);
        if (Objects.equals(playContext, target)) manualOverride = false;
        refreshAutomaticProfile();
    }

    public void resumeAutomaticProfile() {
        checkThread();
        manualOverride = false;
        refreshAutomaticProfile();
    }

    private ProfileAssignment wantedAssignment() {
        return playContext == null || manualOverride ? null : config.assignment(playContext);
    }

    private String settingsOwner(ProfileAssignment rule) {
        return rule != null && rule.settings() ? rule.profile() : config.activeProfile();
    }

    private void refreshAutomaticProfile() {
        ProfileAssignment next = wantedAssignment();
        if (Objects.equals(automaticProfile, next)) return;
        if (!settingsOwner(automaticProfile).equals(settingsOwner(next))) {
            modules.values().forEach(module -> deactivate(module, false));
        }
        automaticProfile = next;
        config.useAssignment(next);
        applyProfile();
        if (next != null && started && platform.hasWorld()) {
            String profile = next.profile();
            maybeNotify(Label.of("Automatic profile: " + profile, "Automatisches Profil: " + profile));
        }
    }

    private void applyProfile() {
        rebuildManagementKeys();
        declaredKeys.clear();
        for (Module module : modules.values()) {
            module.badSettings.clear();
            module.badVisibility.clear();
            module.declaredKeys.clear();
            refreshDeclaredKeys(module);
        }
        if (started) {
            for (Module module : modules.values()) {
                if (!config.enabled(module.id())) requestActivation(module, false);
            }
            for (Module module : modules.values()) {
                if (config.enabled(module.id())) requestActivation(module, true);
            }
            reconcileRequirements();
        }
        catalog.invalidate();
    }

    private void rebuildManagementKeys() {
        managementKeys.clear();
        for (Module module : modules.values()) {
            Key key = config.managementKey(module.id());
            if (!key.equals(Key.NONE)) {
                managementKeys.computeIfAbsent(key, absent -> new ArrayList<>()).add(new ManagedBinding(module));
            }
        }
    }

    private Module required(String id) {
        Module module = modules.get(id);
        if (module == null) throw new IllegalArgumentException("Unknown module " + id);
        return module;
    }

    private void checkThread() {
        if (!platform.onClientThread()) {
            throw new IllegalStateException("KYVERO expects the Minecraft client thread");
        }
    }

    private void maybeNotify(Label message) {
        long now = System.nanoTime();
        if (lastNotification == 0 || now - lastNotification > 750_000_000L) {
            lastNotification = now;
            platform.notify(message);
        }
    }

    private void diagnose(String message, Throwable error) {
        if (diagnostics.size() == 128) diagnostics.removeFirst();
        diagnostics.add(message);
        if (error == null) LOG.log(System.Logger.Level.WARNING, message);
        else LOG.log(System.Logger.Level.WARNING, message, error);
    }

    private static void validateDescriptor(String namespace, ModuleDescriptor data) {
        if (!MOD_ID.matcher(namespace).matches()) throw new IllegalArgumentException("Invalid provider namespace");
        String prefix = namespace + ":";
        if (!data.id().startsWith(prefix) || !MODULE_NAME.matcher(data.id().substring(prefix.length())).matches()) {
            throw new IllegalArgumentException("Invalid module ID " + data.id() + " for namespace " + namespace);
        }
        validateText(data.name().english(), 120, "name");
        validateText(data.name().german(), 120, "name");
        validateText(data.description().english(), 500, "description");
        validateText(data.description().german(), 500, "description");
        validateText(data.author(), 100, "author");
        validateText(data.version(), 50, "version");
        if (!data.icon().isEmpty() && (!TEXTURE.matcher(data.icon()).matches()
                || data.icon().contains("..") || data.icon().length() > 200)) {
            throw new IllegalArgumentException("Invalid icon " + data.icon());
        }
        if (!CATEGORY.matcher(data.category()).matches() || data.tags().size() > 24) {
            throw new IllegalArgumentException("Invalid category or tags");
        }
        data.tags().forEach(tag -> validateText(tag, 60, "tag"));
    }

    private static void validateText(String value, int maxLength, String field) {
        if (value.isBlank() || value.length() > maxLength || value.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Invalid module " + field);
        }
    }

    private final class Registry implements ModuleRegistry {
        private final String sourceMod;
        private final Map<String, Module> staged = new LinkedHashMap<>();
        private String apiVersion;
        private boolean closed;

        private Registry(String sourceMod) {
            this.sourceMod = sourceMod;
        }

        @Override
        public void register(ModuleDescriptor data, List<Setting<?>> settings, FeatureModule feature) {
            checkThread();
            if (closed || sourceMod == null) {
                throw new IllegalStateException("Registration is only available in registerModules");
            }
            validateDescriptor(sourceMod, data);
            if (modules.size() + staged.size() >= CAPACITY || settings.size() > 128) {
                throw new IllegalArgumentException("Registry limit reached");
            }
            if (modules.containsKey(data.id()) || staged.containsKey(data.id())) {
                throw new IllegalArgumentException("Duplicate module ID " + data.id());
            }
            Module module = new Module(new ModuleInfo(data, settings, sourceMod), Objects.requireNonNull(feature), apiVersion);
            staged.put(module.id(), module);
        }

        @Override
        public void addServiceRequirement(String moduleId, ServiceRequirement requirement) {
            checkThread();
            Module module = staged.get(moduleId);
            if (closed || module == null) {
                throw new IllegalStateException("Declare the service requirement after registering its consumer");
            }
            Objects.requireNonNull(requirement, "Service requirement");
            String id = requirement.key().id();
            if (module.requirements.size() >= 32 || module.requirements.putIfAbsent(id, requirement) != null) {
                throw new IllegalArgumentException("Too many requirements or duplicate service ID " + id);
            }
        }

        @Override
        public void addSettingsWidget(String moduleId, SettingsWidget widget) {
            checkThread();
            Module module = staged.get(moduleId);
            if (closed || module == null) {
                throw new IllegalStateException("Register the widget during the provider call after its owning module");
            }
            if (module.widgets.size() >= 24 || module.widgets.putIfAbsent(widget.id(), widget) != null) {
                throw new IllegalArgumentException("Too many widgets or duplicate widget ID " + widget.id());
            }
        }

        @Override
        public void registerHudWidget(String moduleId, HudWidget widget) {
            checkThread();
            Module module = staged.get(moduleId);
            if (closed || module == null) {
                throw new IllegalStateException("Declare the HUD widget during the provider call after its owning module");
            }
            if (module.hudWidgets.size() >= 24 || module.hudWidgets.putIfAbsent(widget.id(), widget) != null) {
                throw new IllegalArgumentException("Too many HUD widgets or duplicate HUD widget ID " + widget.id());
            }
        }

        @Override
        public Optional<ModuleInfo> find(String id) {
            Module module = staged.get(id);
            if (module == null) module = modules.get(id);
            return module == null ? Optional.empty() : Optional.of(module.info);
        }

        @Override
        public List<ModuleInfo> modules() {
            return KyveroRuntime.this.modules();
        }

        @Override
        public ModuleState state(String id) {
            Module module = staged.get(id);
            if (module == null) module = modules.get(id);
            return module == null ? ModuleState.DISABLED : module.state;
        }
    }

    private final class Module {
        private final ModuleInfo info;
        private final String apiVersion;
        private final Map<String, ServiceRequirement> requirements = new LinkedHashMap<>();
        private final Deque<DeveloperDiagnostics.Fault> faults = new ArrayDeque<>();
        private boolean wantsEnabled;
        private long callbackSamples;
        private long callbackNanos;
        private long maxCallbackNanos;
        private final Map<String, Setting<?>> settings = new LinkedHashMap<>();
        private final Map<String, SettingsWidget> widgets = new LinkedHashMap<>();
        private final Map<String, HudWidget> hudWidgets = new LinkedHashMap<>();
        private final List<Setting<Key>> keySettings = new ArrayList<>();
        private final Set<Key> declaredKeys = new HashSet<>();
        private final Set<String> badSettings = new HashSet<>();
        private final Set<String> badVisibility = new HashSet<>();
        private final FeatureModule feature;
        private final ModuleContext context;
        private ModuleState state = ModuleState.REGISTERED;
        private Activation activation;

        @SuppressWarnings("unchecked")
        private Module(ModuleInfo info, FeatureModule feature, String apiVersion) {
            this.info = info;
            this.feature = feature;
            this.apiVersion = apiVersion;
            for (Setting<?> setting : info.settings()) {
                if (settings.putIfAbsent(setting.id(), setting) != null) {
                    throw new IllegalArgumentException("Duplicate setting " + setting.id());
                }
                if (setting.type() == Setting.Type.KEY) keySettings.add((Setting<Key>) setting);
            }
            context = new Context(this);
        }

        private String id() { return info.descriptor().id(); }
    }

    private final class Context implements ModuleContext {
        private final Module module;

        private Context(Module module) { this.module = module; }

        @Override
        public String moduleId() { return module.id(); }

        @Override
        public <T> T get(Setting<T> setting) { return readSetting(module, setting); }

        @Override
        public boolean hasWorld() { return platform.hasWorld(); }

        @Override
        public boolean german() { return KyveroRuntime.this.german(); }

        @Override
        public ThemeTokens theme() { return config.appearance().palette(); }

        @Override
        public ModuleRegistry registry() { return readOnly; }

        @Override
        public void notify(Label message) {
            checkThread();
            if (module.state == ModuleState.ACTIVE) maybeNotify(message);
        }

        @Override
        public void log(String message) { LOG.log(System.Logger.Level.INFO, "[" + module.id() + "] " + message); }

        @Override
        public <T> void emit(EventKey<T> event, T value) {
            checkThread();
            if (module.state != ModuleState.ACTIVE) return;
            Object payload = event.payloadType().cast(Objects.requireNonNull(value));
            for (EventBinding<?> binding : List.copyOf(eventBindings.getOrDefault(event, List.of()))) {
                binding.dispatch(payload);
            }
        }

        @Override
        public <T> Optional<T> service(Class<T> type) {
            checkThread();
            Service service = services.get(type);
            return service == null || service.owner.module.state != ModuleState.ACTIVE
                    ? Optional.empty() : Optional.of(type.cast(service.value));
        }

        @Override
        public <T> Optional<T> service(ServiceKey<T> key) {
            checkThread();
            return collaboration.service(key);
        }
    }

    private final class Activation implements ModuleScope {
        private final Module module;
        private final ModuleCollaboration.Lease collaborationLease;
        private final List<Runnable> ticks = new ArrayList<>();
        private final List<Consumer<Hud>> huds = new ArrayList<>();
        private final Set<String> hudWidgetIds = new HashSet<>();
        private final List<Consumer<Boolean>> worlds = new ArrayList<>();
        private final List<FunctionBinding> keys = new ArrayList<>();
        private final Set<Key> indexedKeys = new HashSet<>();
        private final Set<Scheduled> tasks = new HashSet<>();
        private final List<EventBinding<?>> events = new ArrayList<>();
        private final Set<Class<?>> published = new HashSet<>();
        private final Deque<Runnable> cleanup = new ArrayDeque<>();
        private volatile boolean open = true;
        private boolean cleanupFailed;

        private Activation(Module module) {
            this.module = module;
            collaborationLease = collaboration.bind(module.id(), module.info.sourceMod(),
                    () -> module.state == ModuleState.ACTIVE && open);
        }

        @Override
        public void onTick(Runnable callback) {
            checkOpen();
            ticks.add(Objects.requireNonNull(callback));
            if (module.state == ModuleState.ACTIVE) tickOwners.add(this);
        }

        @Override
        public void onHud(Consumer<Hud> callback) {
            checkOpen();
            huds.add(Objects.requireNonNull(callback));
            if (module.state == ModuleState.ACTIVE) hudOwners.add(this);
        }

        @Override
        public void onHudWidget(String widgetId, Consumer<Hud> callback) {
            checkOpen();
            HudWidget widget = module.hudWidgets.get(widgetId);
            if (widget == null) throw new IllegalArgumentException("HUD widget was not declared by this module: " + widgetId);
            Consumer<Hud> managed = hudWidgets.managed(module.id(), widget, callback);
            if (!hudWidgetIds.add(widgetId)) throw new IllegalArgumentException("HUD widget already attached: " + widgetId);
            onHud(managed);
        }

        @Override
        public void onWorldChange(Consumer<Boolean> callback) {
            checkOpen();
            worlds.add(Objects.requireNonNull(callback));
            if (module.state == ModuleState.ACTIVE) worldOwners.add(this);
        }

        @Override
        public void onFunctionKey(Setting<Key> key, Runnable callback) {
            checkOpen();
            checkSetting(module, key);
            keys.add(new FunctionBinding(this, key, Objects.requireNonNull(callback)));
            if (module.state == ModuleState.ACTIVE) refreshKeys();
        }

        @Override
        public <T> void onEvent(EventKey<T> event, Consumer<T> callback) {
            checkOpen();
            EventBinding<T> binding = new EventBinding<>(this, Objects.requireNonNull(event), Objects.requireNonNull(callback));
            events.add(binding);
            eventBindings.computeIfAbsent(event, ignored -> new ArrayList<>()).add(binding);
        }

        @Override
        public <T> void publishService(Class<T> type, T service) {
            checkOpen();
            if (services.putIfAbsent(type, new Service(this, type.cast(Objects.requireNonNull(service)))) != null) {
                throw new IllegalArgumentException("Service already published: " + type.getName());
            }
            published.add(type);
        }

        @Override
        public <T> void publishService(ServiceKey<T> key, T service) {
            checkOpen();
            collaborationLease.publish(key, service);
        }

        @Override
        public boolean claimInput(Key key) {
            checkOpen();
            return collaborationLease.claimInput(key);
        }

        @Override
        public boolean claimAction(String actionId) {
            checkOpen();
            return collaborationLease.claimAction(actionId);
        }

        @Override
        public void onClose(Runnable callback) {
            checkOpen();
            cleanup.push(Objects.requireNonNull(callback));
        }

        @Override
        public Subscription schedule(Duration delay, Runnable task) {
            checkOpen();
            if (delay.isNegative() || delay.compareTo(Duration.ofDays(30)) > 0) {
                throw new IllegalArgumentException("Invalid schedule delay");
            }
            Scheduled job = new Scheduled(this, System.nanoTime() + delay.toNanos(), Objects.requireNonNull(task));
            tasks.add(job);
            scheduled.add(job);
            return () -> {
                checkThread();
                job.cancelled = true;
                tasks.remove(job);
                scheduled.remove(job);
            };
        }

        @Override
        public void execute(Runnable callback) {
            Objects.requireNonNull(callback);
            if (open) platform.execute(() -> {
                if (open && module.state == ModuleState.ACTIVATING) {
                    schedule(Duration.ZERO, callback);
                } else {
                    guard(callback);
                }
            });
        }

        @Override
        public boolean active() { return open; }

        private void checkOpen() {
            checkThread();
            if (!open) throw new IllegalStateException("Module scope is closed");
        }

        private void guard(Runnable callback) {
            if (!open || module.state != ModuleState.ACTIVE) return;
            if (!module.requirements.isEmpty() && !requirementsMet(module)) {
                deactivate(module, false);
                return;
            }
            boolean measured = measureCallbacks;
            long start = measured ? System.nanoTime() : 0;
            try {
                try {
                    callback.run();
                } finally {
                    if (measured) measure(module, System.nanoTime() - start);
                }
            } catch (RuntimeException | LinkageError | AssertionError error) {
                fail(module, "callback", error);
            }
        }

        private <T> void guardList(List<T> callbacks, Consumer<T> invoke) {
            guard(() -> {
                for (T callback : List.copyOf(callbacks)) {
                    if (!open) break;
                    invoke.accept(callback);
                }
            });
        }

        private void refreshKeys() {
            removeKeys();
            for (FunctionBinding binding : keys) {
                Key key = readSetting(module, binding.setting);
                if (key.equals(Key.NONE)) continue;
                List<FunctionBinding> current = functionKeys.getOrDefault(key, List.of());
                List<FunctionBinding> next = new ArrayList<>(current);
                next.add(binding);
                functionKeys.put(key, List.copyOf(next));
                indexedKeys.add(key);
            }
        }

        private void removeKeys() {
            for (Key key : indexedKeys) {
                List<FunctionBinding> remaining = functionKeys.getOrDefault(key, List.of()).stream()
                        .filter(binding -> binding.owner != this).toList();
                if (remaining.isEmpty()) functionKeys.remove(key);
                else functionKeys.put(key, remaining);
            }
            indexedKeys.clear();
        }

        private void close() {
            open = false;
            collaborationLease.close();
            removeKeys();
            for (EventBinding<?> binding : events) {
                List<EventBinding<?>> listeners = eventBindings.get(binding.event);
                listeners.remove(binding);
                if (listeners.isEmpty()) eventBindings.remove(binding.event);
            }
            events.clear();
            published.forEach(services::remove);
            published.clear();
            tickOwners.remove(this);
            hudOwners.remove(this);
            worldOwners.remove(this);
            tasks.forEach(task -> {
                task.cancelled = true;
                scheduled.remove(task);
            });
            tasks.clear();
            keys.clear();
            ticks.clear();
            huds.clear();
            worlds.clear();
            while (!cleanup.isEmpty()) {
                try {
                    cleanup.pop().run();
                } catch (RuntimeException | LinkageError | AssertionError error) {
                    cleanupFailed = true;
                    addFault(module.faults, module.id(), "activation cleanup", error);
                    diagnose("Module " + module.id() + " during cleanup", error);
                }
            }
        }
    }

    private record ManagedBinding(Module module) {
    }

    private record DeclaredBinding(Module module, Setting<Key> setting) {
    }

    private record FunctionBinding(Activation owner, Setting<Key> setting, Runnable callback) {
    }

    private record EventBinding<T>(Activation owner, EventKey<T> event, Consumer<T> callback) {
        private void dispatch(Object payload) {
            owner.guard(() -> callback.accept(event.payloadType().cast(payload)));
        }
    }

    private record Service(Activation owner, Object value) {
    }

    private static final class Scheduled {
        private final Activation owner;
        private final long when;
        private final Runnable callback;
        private boolean cancelled;

        private Scheduled(Activation owner, long when, Runnable callback) {
            this.owner = owner;
            this.when = when;
            this.callback = callback;
        }
    }
}
