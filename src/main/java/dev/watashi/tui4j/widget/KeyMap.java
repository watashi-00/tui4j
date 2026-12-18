package dev.watashi.tui4j.widget;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable mapping from binding names to the key names that trigger them.
 */
public final class KeyMap {

    private static final KeyMap EMPTY = new KeyMap(Map.of());

    private final Map<String, List<String>> bindings;

    private KeyMap(final Map<String, List<String>> bindings) {
        this.bindings = bindings;
    }

    /**
     * Returns an empty key map.
     *
     * @return empty key map
     */
    public static KeyMap empty() {
        return EMPTY;
    }

    /**
     * Returns a copy with additional keys bound to a binding name.
     *
     * @param name binding name
     * @param keys canonical key names
     * @return new key map
     */
    public KeyMap bind(final String name, final String... keys) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(keys, "keys");
        final Map<String, List<String>> next = new LinkedHashMap<>(bindings);
        final List<String> merged = new ArrayList<>(next.getOrDefault(name, List.of()));
        for (final String key : keys) {
            Objects.requireNonNull(key, "key");
            if (!merged.contains(key)) {
                merged.add(key);
            }
        }
        next.put(name, List.copyOf(merged));
        return new KeyMap(Collections.unmodifiableMap(next));
    }

    /**
     * Returns a copy with the keys for one binding name replaced.
     *
     * <p>Passing no {@code keys} leaves the name bound to an empty list, which
     * effectively disables that binding. Other bindings are kept as they are.
     *
     * @param name binding name
     * @param keys replacement canonical key names
     * @return new key map
     */
    public KeyMap rebind(final String name, final String... keys) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(keys, "keys");
        final Map<String, List<String>> next = new LinkedHashMap<>(bindings);
        next.put(name, List.of(keys));
        return new KeyMap(Collections.unmodifiableMap(next));
    }

    /**
     * Returns whether a key triggers a binding.
     *
     * @param name binding name
     * @param key  canonical key name
     * @return true when the key is bound to the name
     */
    public boolean matches(final String name, final String key) {
        final List<String> keys = bindings.get(name);
        return keys != null && keys.contains(key);
    }

    /**
     * Returns whether an alternate key map matches a binding.
     *
     * @param name binding name
     * @param key  canonical key name
     * @return true when bound
     */
    public boolean matches(final String name, final dev.watashi.tui4j.msg.KeyMsg key) {
        Objects.requireNonNull(key, "key");
        return matches(name, key.key());
    }

    /**
     * Returns the keys bound to a name.
     *
     * @param name binding name
     * @return immutable key list, possibly empty
     */
    public List<String> keys(final String name) {
        return bindings.getOrDefault(name, List.of());
    }

    /**
     * Returns all binding names in insertion order.
     *
     * @return binding names
     */
    public java.util.Set<String> names() {
        return bindings.keySet();
    }
}
