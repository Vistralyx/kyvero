package dev.kyvero.core;

import dev.kyvero.api.ModuleDescriptor;
import dev.kyvero.api.ModuleInfo;
import dev.kyvero.api.ModuleState;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class ModuleCatalog {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private final KyveroRuntime runtime;
    private final List<Indexed> entries = new ArrayList<>();
    private final Set<String> categories = new HashSet<>();
    private final Map<Order, List<Indexed>> orders = new HashMap<>();
    private List<String> sortedCategories = List.of();
    private Query previous;
    private List<ModuleInfo> result = List.of();

    ModuleCatalog(KyveroRuntime runtime) {
        this.runtime = runtime;
    }

    void add(ModuleInfo info) {
        ModuleDescriptor data = info.descriptor();
        String common = data.id() + " " + data.author() + " " + data.category() + " " + String.join(" ", data.tags());
        entries.add(new Indexed(info, normalize(data.name().english()), normalize(data.name().german()),
                normalize(data.name().english() + " " + data.description().english() + " " + common),
                normalize(data.name().german() + " " + data.description().german() + " " + common)));
        if (categories.add(data.category())) {
            sortedCategories = categories.stream().sorted().toList();
        }
        orders.clear();
        invalidate();
    }

    void invalidate() {
        previous = null;
    }

    public List<String> categories() {
        return sortedCategories;
    }

    public List<ModuleInfo> query(String search, String category, String activity, boolean favorites,
                                  boolean german, String sort) {
        Query query = new Query(search, category, activity, favorites, new Order(sort, german));
        if (query.equals(previous)) {
            return result;
        }
        String normalized = normalize(search.strip());
        String[] words = normalized.isEmpty() ? new String[0] : SPACES.split(normalized);
        List<Indexed> ordered = orders.computeIfAbsent(query.order, this::sort);
        List<ModuleInfo> hits = new ArrayList<>();
        for (Indexed entry : ordered) {
            ModuleDescriptor descriptor = entry.info.descriptor();
            if (category != null && !category.isEmpty() && !category.equals("all") && !category.equals(descriptor.category())) {
                continue;
            }
            if (favorites && !runtime.favorite(descriptor.id())) {
                continue;
            }
            if (!matchesActivity(descriptor.id(), activity)) {
                continue;
            }
            if (containsWords(german ? entry.searchDe : entry.searchEn, words)) {
                hits.add(entry.info);
            }
        }
        result = List.copyOf(hits);
        previous = query;
        return result;
    }

    private boolean matchesActivity(String id, String activity) {
        if (activity.equals("active")) {
            return runtime.state(id) == ModuleState.ACTIVE;
        }
        if (activity.equals("inactive")) {
            return runtime.state(id) != ModuleState.ACTIVE;
        }
        return true;
    }

    private List<Indexed> sort(Order order) {
        Comparator<Indexed> name = Comparator.comparing(entry -> order.german ? entry.nameDe : entry.nameEn);
        Comparator<Indexed> id = Comparator.comparing(entry -> entry.info.descriptor().id());
        Comparator<Indexed> comparator = switch (order.sort) {
            case "id" -> id;
            case "category" -> Comparator.<Indexed, String>comparing(entry -> entry.info.descriptor().category())
                    .thenComparing(name).thenComparing(id);
            default -> name.thenComparing(id);
        };
        return entries.stream().sorted(comparator).toList();
    }

    private static boolean containsWords(String value, String[] words) {
        for (String word : words) {
            if (!value.contains(word)) {
                return false;
            }
        }
        return true;
    }

    private static String normalize(String value) {
        return MARKS.matcher(Normalizer.normalize(value, Normalizer.Form.NFKD).toLowerCase(Locale.ROOT)).replaceAll("");
    }

    private record Order(String sort, boolean german) {
    }

    private record Query(String search, String category, String activity, boolean favorites, Order order) {
    }

    private record Indexed(ModuleInfo info, String nameEn, String nameDe, String searchEn, String searchDe) {
    }
}
