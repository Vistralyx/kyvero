package dev.kyvero.core.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import dev.kyvero.api.Key;
import dev.kyvero.api.NumericRange;
import dev.kyvero.api.RegistryFilter;
import dev.kyvero.api.RegistryKind;
import dev.kyvero.api.Setting;
import dev.kyvero.core.hud.HudLayout;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** Owned by the Minecraft client thread. */
public final class CoreConfig {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final int SCHEMA = 2;
    private static final int MAX_BYTES = 4 * 1024 * 1024;
    private static final int MAX_DEPTH = 10;
    private static final int MAX_PROFILES = 32;
    private static final int MAX_ASSIGNMENTS = 256;
    private static final long SAVE_DELAY_NS = 500_000_000L;
    private static final Set<String> STRING_FIELDS = Set.of("shape", "language");
    private static final Set<String> BOOL_FIELDS = Set.of("animations", "reducedMotion", "compact", "list");
    private static final Set<String> COLOR_FIELDS = Set.of("accent", "background", "surface", "text", "border");
    private static final Set<String> DOUBLE_FIELDS = Set.of("scale", "speed", "dim", "opacity", "shadow");
    private static final Pattern MODULE_ID = Pattern.compile("[a-z][a-z0-9_-]{1,63}:[a-z][a-z0-9_-]{0,63}");
    private static final Pattern SETTING_ID = Pattern.compile("[a-z][a-z0-9_-]{0,47}");
    private static final int MAX_MODULES = 10_000;

    private final Map<String, Profile> profiles = new LinkedHashMap<>();
    private final Map<PlayContext, ProfileAssignment> assignments = new LinkedHashMap<>();
    private final Map<String, Boolean> automaticActivationOwners = new HashMap<>();
    private final Path directory;
    private final Path configFile;
    private final Consumer<String> diagnostic;
    private String active = "Default";
    private ProfileAssignment automatic;
    private Key menuKey = Key.RIGHT_SHIFT;
    private long writeAfter;
    private boolean dirty;
    private boolean corruptUnbacked;
    private String lastSaveFailure = "";

    public CoreConfig(Path directory, Consumer<String> diagnostic) {
        this.directory = directory;
        this.configFile = directory.resolve("config.json");
        this.diagnostic = diagnostic;
        profiles.put(active, new Profile());
        if (Files.notExists(configFile)) {
            return;
        }
        try {
            load(read(configFile));
        } catch (IOException | RuntimeException error) {
            diagnostic.accept("Configuration " + configFile + ": " + error.getMessage());
            try {
                Files.move(configFile, directory.resolve("config.invalid-" + UUID.randomUUID() + ".json"));
            } catch (IOException backupError) {
                corruptUnbacked = true;
                diagnostic.accept("Configuration backup: " + backupError.getMessage());
            }
        }
    }

    public Appearance appearance() {
        return appearanceProfile().appearance;
    }

    public void setAppearance(Appearance appearance) {
        if (!appearance.equals(appearance())) {
            appearanceProfile().appearance = appearance;
            changed();
        }
    }

    public HudLayout hudLayout() {
        return hudProfile().hud;
    }

    public void setHudLayout(HudLayout layout) {
        if (!hudLayout().equals(layout)) {
            hudProfile().hud = Objects.requireNonNull(layout);
            changed();
        }
    }

    public void resetTheme() {
        Appearance current = appearance();
        setAppearance(current.preset("graphite").with("shape", "soft").with("radius", 22));
    }

    public Key menuKey() {
        return menuKey;
    }

    public void setMenuKey(Key key) {
        if (!menuKey.equals(key)) {
            menuKey = key;
            changed();
        }
    }

    public List<String> profiles() {
        return List.copyOf(profiles.keySet());
    }

    public String activeProfile() {
        return active;
    }

    public List<ProfileAssignment> assignments() {
        return List.copyOf(assignments.values());
    }

    public ProfileAssignment assignment(PlayContext target) {
        return assignments.get(target);
    }

    public void saveAssignment(ProfileAssignment assignment) {
        require(profiles.containsKey(assignment.profile()), "Unknown profile");
        PlayContext target = assignment.target();
        require(assignments.containsKey(target) || assignments.size() < MAX_ASSIGNMENTS, "Too many profile assignments");
        if (!assignment.equals(assignments.put(target, assignment))) {
            changed();
        }
    }

    public void removeAssignment(PlayContext target) {
        if (assignments.remove(target) != null) {
            changed();
        }
    }

    public void useAssignment(ProfileAssignment assignment) {
        if (!Objects.equals(automatic, assignment)) {
            automatic = assignment;
            automaticActivationOwners.clear();
        }
    }

    public Path exportsDirectory() {
        return directory.resolve("profiles");
    }

    public void createProfile(String name) {
        insert(name, new Profile());
    }

    public void duplicateProfile(String name) {
        insert(name, current().copy());
    }

    public void renameProfile(String name) {
        checkName(name);
        if (name.equals(active)) {
            return;
        }
        require(!profiles.containsKey(name), "Profile already exists");
        Profile profile = profiles.remove(active);
        profiles.put(name, profile);
        String oldName = active;
        assignments.replaceAll((target, rule) -> rule.profile().equals(oldName) ? rule.withProfile(name) : rule);
        if (automatic != null && automatic.profile().equals(oldName)) {
            automatic = automatic.withProfile(name);
        }
        active = name;
        changed();
    }

    public void selectProfile(String name) {
        require(profiles.containsKey(name), "Unknown profile");
        if (!name.equals(active)) {
            active = name;
            changed();
        }
    }

    public void deleteProfile(String name) {
        require(profiles.containsKey(name), "Unknown profile");
        require(profiles.size() > 1, "The last profile cannot be deleted");
        assignments.values().removeIf(rule -> rule.profile().equals(name));
        if (automatic != null && automatic.profile().equals(name)) {
            useAssignment(null);
        }
        profiles.remove(name);
        if (name.equals(active)) {
            active = profiles.keySet().iterator().next();
        }
        changed();
    }

    public void exportProfile(Path destination) throws IOException {
        JsonObject export = new JsonObject();
        export.addProperty("schema", SCHEMA);
        export.add("profile", current().encode());
        write(destination, export, false);
    }

    public void importProfile(Path source, String name) throws IOException {
        importProfile(source, name, (id, values) -> {});
    }

    public void importProfile(Path source, String name, BiConsumer<String, JsonObject> validate) throws IOException {
        JsonObject export = read(source);
        checkSchema(export);
        Profile imported = decodeProfile(object(export.get("profile"), "profile"));
        imported.modules.forEach((id, data) -> validate.accept(id, data.values));
        insert(name, imported);
    }

    public boolean enabled(String id) { return entry(activationProfile(id), id).enabled; }

    public void requireModuleSpace(String id) {
        requireModuleSpace(activationProfile(id), id);
    }

    public void setEnabled(String id, boolean enabled) {
        if (enabled(id) != enabled) {
            Profile profile = activationProfile(id);
            mutableEntry(profile, id).enabled = enabled;
            touchModule(profile, id);
        }
    }

    public boolean favorite(String id) { return entry(settingsProfile(), id).favorite; }

    public void setFavorite(String id, boolean favorite) {
        if (favorite(id) != favorite) {
            Profile profile = settingsProfile();
            mutableEntry(profile, id).favorite = favorite;
            touchModule(profile, id);
        }
    }

    public Key managementKey(String id) { return entry(settingsProfile(), id).key; }

    public void setManagementKey(String id, Key key) {
        if (!managementKey(id).equals(key)) {
            Profile profile = settingsProfile();
            mutableEntry(profile, id).key = key;
            touchModule(profile, id);
        }
    }

    public JsonElement setting(String id, String setting) {
        return entry(settingsProfile(), id).values.get(setting);
    }

    public void setSetting(String id, String setting, JsonElement value) {
        Profile profile = settingsProfile();
        if (value == null) {
            ModuleData data = profile.modules.get(id);
            if (data != null && data.values.remove(setting) != null) {
                touchModule(profile, id);
            }
        } else if (!value.equals(setting(id, setting))) {
            mutableEntry(profile, id).values.add(setting, value);
            changed();
        }
    }

    public void resetModule(String id) {
        Profile settings = settingsProfile();
        if (settings == activationProfile(id)) {
            if (settings.modules.remove(id) != null) changed();
        } else {
            setEnabled(id, false);
            ModuleData data = settings.modules.get(id);
            if (data != null) {
                data.favorite = false;
                data.key = Key.NONE;
                data.values = new JsonObject();
                touchModule(settings, id);
            }
        }
    }

    public void flushIfDue() {
        if (dirty && System.nanoTime() - writeAfter >= 0) {
            flush();
        }
    }

    public void flush() {
        if (!dirty) {
            return;
        }
        try {
            if (corruptUnbacked) {
                Files.move(configFile, directory.resolve("config.invalid-" + UUID.randomUUID() + ".json"));
                corruptUnbacked = false;
            }
            JsonObject data = new JsonObject();
            data.addProperty("schema", SCHEMA);
            data.addProperty("activeProfile", active);
            data.addProperty("menuKey", menuKey.id());
            JsonObject encodedProfiles = new JsonObject();
            profiles.forEach((name, profile) -> encodedProfiles.add(name, profile.encode()));
            data.add("profiles", encodedProfiles);
            JsonArray encodedAssignments = new JsonArray();
            assignments.values().forEach(rule -> encodedAssignments.add(encodeAssignment(rule)));
            data.add("assignments", encodedAssignments);
            write(configFile, data, true);
            dirty = false;
            lastSaveFailure = "";
        } catch (IOException error) {
            String failure = "Configuration save: " + error.getMessage();
            if (!failure.equals(lastSaveFailure)) {
                diagnostic.accept(failure);
                lastSaveFailure = failure;
            }
            writeAfter = System.nanoTime() + 5_000_000_000L;
        }
    }

    public static JsonElement encodeSetting(Setting<?> setting, Object value) {
        return switch (setting.type()) {
            case BOOLEAN -> new JsonPrimitive((Boolean) value);
            case INTEGER, DECIMAL, COLOR, SLOT -> new JsonPrimitive((Number) value);
            case TEXT, CHOICE, REGISTRY_ID -> new JsonPrimitive((String) value);
            case KEY -> new JsonPrimitive(((Key) value).id());
            case REGISTRY_LIST -> encodeIds((List<?>) value);
            case REGISTRY_FILTER -> {
                var filter = (RegistryFilter) value;
                JsonObject result = new JsonObject();
                result.add("include", encodeIds(filter.include()));
                result.add("exclude", encodeIds(filter.exclude()));
                yield result;
            }
            case RANGE -> {
                var range = (NumericRange) value;
                JsonObject result = new JsonObject();
                result.addProperty("minimum", range.minimum());
                result.addProperty("maximum", range.maximum());
                yield result;
            }
        };
    }

    public static Object decodeSetting(Setting<?> setting, JsonElement value) {
        if (value == null) {
            return setting.defaultValue();
        }
        return switch (setting.type()) {
            case BOOLEAN -> bool(value);
            case INTEGER, COLOR, SLOT -> integer(value);
            case DECIMAL -> number(value);
            case TEXT, CHOICE, REGISTRY_ID -> string(value);
            case KEY -> Key.of(string(value));
            case REGISTRY_LIST -> decodeIds(value);
            case REGISTRY_FILTER -> {
                JsonObject filter = object(value, "registry filter");
                require(filter.keySet().equals(Set.of("include", "exclude")), "Invalid registry filter fields");
                yield new RegistryFilter(decodeIds(filter.get("include")), decodeIds(filter.get("exclude")));
            }
            case RANGE -> {
                JsonObject range = object(value, "numeric range");
                require(range.keySet().equals(Set.of("minimum", "maximum")), "Invalid range fields");
                yield new NumericRange(number(range.get("minimum")), number(range.get("maximum")));
            }
        };
    }

    private static JsonArray encodeIds(List<?> values) {
        JsonArray result = new JsonArray();
        values.forEach(value -> result.add((String) value));
        return result;
    }

    private static List<String> decodeIds(JsonElement value) {
        require(value != null && value.isJsonArray(), "Expected a registry ID list");
        JsonArray array = value.getAsJsonArray();
        require(array.size() <= RegistryKind.MAX_SELECTION, "Too many registry IDs");
        List<String> result = new ArrayList<>(array.size());
        for (JsonElement element : array) {
            String id = string(element);
            require(RegistryKind.isId(id), "Invalid registry ID");
            result.add(id);
        }
        require(new LinkedHashSet<>(result).size() == result.size(), "Duplicate registry ID");
        return List.copyOf(result);
    }

    private static void validateSettingData(JsonElement value) {
        if (value.isJsonPrimitive()) {
            require(value.getAsString().length() <= 4096, "Setting exceeds size limit");
            return;
        }
        if (value.isJsonArray()) {
            decodeIds(value);
            return;
        }
        JsonObject fields = object(value, "setting data");
        if (fields.keySet().equals(Set.of("include", "exclude"))) {
            decodeIds(fields.get("include"));
            decodeIds(fields.get("exclude"));
        } else {
            require(fields.keySet().equals(Set.of("minimum", "maximum")), "Invalid setting data");
            new NumericRange(number(fields.get("minimum")), number(fields.get("maximum")));
        }
    }

    private void changed() {
        dirty = true;
        writeAfter = System.nanoTime() + SAVE_DELAY_NS;
    }

    private void insert(String name, Profile profile) {
        checkName(name);
        require(!profiles.containsKey(name), "Profile already exists");
        require(profiles.size() < MAX_PROFILES, "Too many profiles");
        profiles.put(name, profile);
        changed();
    }

    private Profile current() { return profiles.get(active); }

    private Profile appearanceProfile() {
        return automatic != null && automatic.appearance() ? profiles.get(automatic.profile()) : current();
    }

    private Profile settingsProfile() {
        return automatic != null && automatic.settings() ? profiles.get(automatic.profile()) : current();
    }

    private Profile hudProfile() {
        return automatic != null && automatic.hud() ? profiles.get(automatic.profile()) : current();
    }

    private Profile activationProfile(String id) {
        if (automatic == null) return current();
        Profile assigned = profiles.get(automatic.profile());
        // Keep ownership fixed for the session even if the user later toggles this module.
        boolean usesAssigned = automaticActivationOwners.computeIfAbsent(id,
                module -> automatic.permits(module, entry(assigned, module).enabled));
        return usesAssigned ? assigned : current();
    }

    private static ModuleData entry(Profile profile, String id) {
        return profile.modules.getOrDefault(id, ModuleData.EMPTY);
    }

    private static void requireModuleSpace(Profile profile, String id) {
        require(profile.modules.containsKey(id) || profile.modules.size() < MAX_MODULES, "Too many configured modules");
    }

    private static ModuleData mutableEntry(Profile profile, String id) {
        requireModuleSpace(profile, id);
        return profile.modules.computeIfAbsent(id, unused -> new ModuleData());
    }

    private void touchModule(Profile profile, String id) {
        ModuleData data = entry(profile, id);
        if (!data.enabled && !data.favorite && data.key.equals(Key.NONE) && data.values.isEmpty()) {
            profile.modules.remove(id);
        }
        changed();
    }

    private void load(JsonObject root) {
        int schema = checkSchema(root);
        Map<String, Profile> candidates = new LinkedHashMap<>();
        String name;
        if (schema == 0) {
            name = "Default";
            candidates.put(name, decodeProfile(root));
        } else {
            JsonObject encoded = object(root.get("profiles"), "profiles");
            require(!encoded.isEmpty() && encoded.size() <= MAX_PROFILES, "Invalid profile count");
            encoded.entrySet().forEach(entry -> {
                checkName(entry.getKey());
                candidates.put(entry.getKey(), decodeProfile(object(entry.getValue(), "profile")));
            });
            name = string(root.get("activeProfile"));
            require(candidates.containsKey(name), "Unknown active profile");
        }
        Key key = root.has("menuKey") ? Key.of(string(root.get("menuKey"))) : Key.RIGHT_SHIFT;
        profiles.clear();
        profiles.putAll(candidates);
        active = name;
        menuKey = key;
        loadAssignments(root.get("assignments"));
        if (schema < SCHEMA) {
            changed();
        }
    }

    private void loadAssignments(JsonElement value) {
        if (value == null) return;
        if (!value.isJsonArray() || value.getAsJsonArray().size() > MAX_ASSIGNMENTS) {
            diagnostic.accept("Configuration: invalid automatic profile assignment list");
            return;
        }
        for (JsonElement entry : value.getAsJsonArray()) {
            try {
                ProfileAssignment rule = decodeAssignment(object(entry, "assignment"));
                require(profiles.containsKey(rule.profile()), "Missing profile");
                require(assignments.putIfAbsent(rule.target(), rule) == null, "Duplicate target");
            } catch (IllegalArgumentException error) {
                diagnostic.accept("Configuration: ignored an invalid automatic profile assignment");
            }
        }
    }

    private static ProfileAssignment decodeAssignment(JsonObject json) {
        PlayContext target = new PlayContext(PlayContext.Kind.valueOf(string(json.get("kind"))),
                string(json.get("identity")));
        return new ProfileAssignment(target, string(json.get("profile")), bool(json.get("appearance")),
                bool(json.get("settings")), bool(json.get("hud")), idSet(json.get("enable")), idSet(json.get("disable")));
    }

    private static Set<String> idSet(JsonElement value) {
        require(value != null && value.isJsonArray() && value.getAsJsonArray().size() <= MAX_MODULES,
                "Invalid module permissions");
        Set<String> result = new LinkedHashSet<>();
        value.getAsJsonArray().forEach(item -> result.add(string(item)));
        return result;
    }

    private static JsonObject encodeAssignment(ProfileAssignment rule) {
        JsonObject json = new JsonObject();
        json.addProperty("kind", rule.target().kind().name());
        json.addProperty("identity", rule.target().identity());
        json.addProperty("profile", rule.profile());
        json.addProperty("appearance", rule.appearance());
        json.addProperty("settings", rule.settings());
        json.addProperty("hud", rule.hud());
        json.add("enable", JSON.toJsonTree(rule.enable().stream().sorted().toList()));
        json.add("disable", JSON.toJsonTree(rule.disable().stream().sorted().toList()));
        return json;
    }

    private static Profile decodeProfile(JsonObject object) {
        Profile profile = new Profile();
        if (object.has("hud")) {
            profile.hud = HudLayout.decode(object(object.get("hud"), "hud"));
        }
        if (object.has("appearance")) {
            JsonObject appearance = object(object.get("appearance"), "appearance");
            Map<String, Integer> colors = new HashMap<>();
            for (var field : appearance.entrySet()) {
                String name = field.getKey();
                JsonElement value = field.getValue();
                if (COLOR_FIELDS.contains(name)) {
                    colors.put(name, integer(value));
                } else if (STRING_FIELDS.contains(name)) {
                    profile.appearance = profile.appearance.with(name, string(value));
                } else if (BOOL_FIELDS.contains(name)) {
                    profile.appearance = profile.appearance.with(name, bool(value));
                } else if (name.equals("radius")) {
                    profile.appearance = profile.appearance.with(name, integer(value));
                } else if (DOUBLE_FIELDS.contains(name)) {
                    profile.appearance = profile.appearance.with(name, number(value));
                }
            }
            String savedTheme = appearance.has("theme") ? string(appearance.get("theme")) : null;
            profile.appearance = profile.appearance.restorePalette(savedTheme, colors);
        }
        if (object.has("modules")) {
            JsonObject modules = object(object.get("modules"), "modules");
            require(modules.size() <= MAX_MODULES, "Too many configured modules");
            modules.entrySet().forEach(entry -> {
                require(MODULE_ID.matcher(entry.getKey()).matches(), "Invalid module ID");
                profile.modules.put(entry.getKey(), decodeModule(object(entry.getValue(), "module")));
            });
        }
        return profile;
    }

    private static ModuleData decodeModule(JsonObject object) {
        ModuleData data = new ModuleData();
        data.enabled = object.has("enabled") && bool(object.get("enabled"));
        data.favorite = object.has("favorite") && bool(object.get("favorite"));
        if (object.has("managementKey")) {
            data.key = Key.of(string(object.get("managementKey")));
        }
        if (object.has("values")) {
            JsonObject values = object(object.get("values"), "values");
            require(values.size() <= 128, "Too many module settings");
            values.entrySet().forEach(entry -> {
                require(SETTING_ID.matcher(entry.getKey()).matches(), "Invalid setting ID");
                validateSettingData(entry.getValue());
                data.values.add(entry.getKey(), entry.getValue());
            });
        }
        return data;
    }

    private static int checkSchema(JsonObject root) {
        int schema = integer(root.get("schema"));
        require(schema >= 0 && schema <= SCHEMA, "Unsupported configuration schema " + schema);
        return schema;
    }

    private static void checkName(String name) {
        require(name != null && name.length() <= 48 && !name.isBlank()
                && name.equals(name.strip()) && name.codePoints().noneMatch(Character::isISOControl),
                "Invalid profile name");
    }

    private static void require(boolean value, String message) {
        if (!value) {
            throw new IllegalArgumentException(message);
        }
    }

    private static JsonObject object(JsonElement value, String field) {
        require(value != null && value.isJsonObject(), "Expected an object for " + field);
        return value.getAsJsonObject();
    }

    private static String string(JsonElement value) {
        require(value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString(), "Expected text");
        return value.getAsString();
    }

    private static boolean bool(JsonElement value) {
        require(value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean(), "Expected boolean");
        return value.getAsBoolean();
    }

    private static int integer(JsonElement value) {
        require(value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber(), "Expected integer");
        return value.getAsBigDecimal().intValueExact();
    }

    private static double number(JsonElement value) {
        require(value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber(), "Expected number");
        double result = value.getAsDouble();
        require(Double.isFinite(result), "Expected finite number");
        return result;
    }

    private static JsonObject read(Path file) throws IOException {
        try (var stream = Files.newInputStream(file); var output = new ByteArrayOutputStream()) {
            byte[] chunk = new byte[8192];
            int size;
            while ((size = stream.read(chunk)) != -1) {
                if (output.size() + size > MAX_BYTES) {
                    throw new IOException("JSON file exceeds " + MAX_BYTES + " bytes");
                }
                output.write(chunk, 0, size);
            }
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(output.toByteArray())).toString();
            try (JsonReader reader = new JsonReader(new StringReader(text))) {
                reader.setStrictness(Strictness.STRICT);
                JsonObject result = object(readValue(reader, 0), "document");
                require(reader.peek() == JsonToken.END_DOCUMENT, "Unexpected trailing JSON data");
                return result;
            }
        }
    }

    private static JsonElement readValue(JsonReader reader, int depth) throws IOException {
        require(depth <= MAX_DEPTH, "JSON nesting exceeds " + MAX_DEPTH);
        return switch (reader.peek()) {
            case BEGIN_OBJECT -> {
                JsonObject object = new JsonObject();
                reader.beginObject();
                while (reader.hasNext()) {
                    String name = reader.nextName();
                    require(!object.has(name), "Duplicate JSON property: " + name);
                    object.add(name, readValue(reader, depth + 1));
                }
                reader.endObject();
                yield object;
            }
            case BEGIN_ARRAY -> {
                JsonArray array = new JsonArray();
                reader.beginArray();
                while (reader.hasNext()) {
                    array.add(readValue(reader, depth + 1));
                }
                reader.endArray();
                yield array;
            }
            case STRING -> new JsonPrimitive(reader.nextString());
            case NUMBER -> {
                String number = reader.nextString();
                require(number.length() <= 64, "Numeric literal too long");
                yield new JsonPrimitive(new BigDecimal(number));
            }
            case BOOLEAN -> new JsonPrimitive(reader.nextBoolean());
            case NULL -> {
                reader.nextNull();
                yield JsonNull.INSTANCE;
            }
            default -> throw new IOException("Unexpected JSON token");
        };
    }

    private static void write(Path destination, JsonObject data, boolean replace) throws IOException {
        destination = destination.toAbsolutePath().normalize();
        byte[] bytes = JSON.toJson(data).getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_BYTES) {
            throw new IOException("JSON file exceeds " + MAX_BYTES + " bytes");
        }
        Files.createDirectories(destination.getParent());
        Path temporary = Files.createTempFile(destination.getParent(), ".kyvero-", ".tmp");
        try {
            try (FileChannel output = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                while (buffer.hasRemaining()) {
                    output.write(buffer);
                }
                output.force(true);
            }
            if (!replace) {
                Files.move(temporary, destination);
            } else {
                try {
                    Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static final class Profile {
        private Appearance appearance = Appearance.defaults();
        private HudLayout hud = HudLayout.defaults();
        private final Map<String, ModuleData> modules = new LinkedHashMap<>();

        private Profile copy() {
            Profile copy = new Profile();
            copy.appearance = appearance;
            copy.hud = hud;
            modules.forEach((id, data) -> copy.modules.put(id, data.copy()));
            return copy;
        }

        private JsonObject encode() {
            JsonObject data = new JsonObject();
            data.add("appearance", JSON.toJsonTree(appearance));
            data.add("hud", hud.encode());
            JsonObject moduleValues = new JsonObject();
            modules.forEach((id, value) -> moduleValues.add(id, value.encode()));
            data.add("modules", moduleValues);
            return data;
        }
    }

    private static final class ModuleData {
        private static final ModuleData EMPTY = new ModuleData();
        private boolean enabled;
        private boolean favorite;
        private Key key = Key.NONE;
        private JsonObject values = new JsonObject();

        private ModuleData copy() {
            ModuleData copy = new ModuleData();
            copy.enabled = enabled;
            copy.favorite = favorite;
            copy.key = key;
            copy.values = values.deepCopy();
            return copy;
        }

        private JsonObject encode() {
            JsonObject data = new JsonObject();
            if (enabled) data.addProperty("enabled", true);
            if (favorite) data.addProperty("favorite", true);
            if (!key.equals(Key.NONE)) data.addProperty("managementKey", key.id());
            if (!values.isEmpty()) data.add("values", values);
            return data;
        }
    }
}
