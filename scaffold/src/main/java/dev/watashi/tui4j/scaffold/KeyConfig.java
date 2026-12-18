package dev.watashi.tui4j.scaffold;

import dev.watashi.tui4j.widget.KeyMap;
import dev.watashi.tui4j.widget.Tabs;
import dev.watashi.tui4j.widget.Viewport;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Aggregates all customizable key bindings used in the scaffold.
 *
 * <p>Each sub-map corresponds to a widget's {@code DEFAULT_KEYS}.
 * Bindings can be replaced with {@link #rebind(String, String, String...)}
 * and the affected {@link KeyMap} is retrieved via
 * {@link #listKeys()}, {@link #viewportKeys()} or {@link #tabsKeys()}.
 */
public final class KeyConfig {

    private final KeyMap listKeys;
    private final KeyMap viewportKeys;
    private final KeyMap tabsKeys;

    private KeyConfig(final KeyMap listKeys,
                      final KeyMap viewportKeys,
                      final KeyMap tabsKeys) {
        this.listKeys = Objects.requireNonNull(listKeys);
        this.viewportKeys = Objects.requireNonNull(viewportKeys);
        this.tabsKeys = Objects.requireNonNull(tabsKeys);
    }

    /**
     * Returns a config with all default bindings (vim-style: {@code h/j/k/l},
     * {@code pgup/pgdn}, etc.).
     *
     * @return default key config
     */
    public static KeyConfig defaults() {
        return new KeyConfig(
                dev.watashi.tui4j.widget.List.DEFAULT_KEYS,
                Viewport.DEFAULT_KEYS,
                Tabs.DEFAULT_KEYS);
    }

    /**
     * Returns a config with Emacs-style bindings for list navigation.
     *
     * @return Emacs key config
     */
    public static KeyConfig emacs() {
        return new KeyConfig(
                KeyMap.empty()
                        .bind("up", "ctrl+p")
                        .bind("down", "ctrl+n")
                        .bind("page-up", "ctrl+v")
                        .bind("page-down", "alt+v")
                        .bind("home", "alt+<")
                        .bind("end", "alt+>")
                        .bind("select", "enter"),
                KeyMap.empty()
                        .bind("up", "ctrl+p")
                        .bind("down", "ctrl+n")
                        .bind("page-up", "ctrl+v")
                        .bind("page-down", "alt+v")
                        .bind("home", "alt+<")
                        .bind("end", "alt+>"),
                Tabs.DEFAULT_KEYS);
    }

    /**
     * Rebinds a single action for a specific widget.
     *
     * @param target binding target in {@code "widget:action"} form,
     *               for example {@code "list:up"} or {@code "tabs:next"}
     * @param keys   new canonical key names (replaces all previous)
     * @return a new config with the binding updated
     */
    public KeyConfig rebind(final String target, final String... keys) {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(keys, "keys");
        final String[] parts = target.split(":", 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException(
                    "target must be \"widget:action\", got: " + target);
        }
        final String widget = parts[0];
        final String action = parts[1];

        if ("list".equals(widget)) {
            return new KeyConfig(listKeys.rebind(action, keys), viewportKeys, tabsKeys);
        }
        if ("viewport".equals(widget) || "log".equals(widget)) {
            return new KeyConfig(listKeys, viewportKeys.rebind(action, keys), tabsKeys);
        }
        if ("tabs".equals(widget)) {
            return new KeyConfig(listKeys, viewportKeys, tabsKeys.rebind(action, keys));
        }
        throw new IllegalArgumentException("unknown widget: " + widget);
    }

    /** Returns the key map used for the List widget. */
    public KeyMap listKeys() {
        return listKeys;
    }

    /** Returns the key map used for the Viewport widget. */
    public KeyMap viewportKeys() {
        return viewportKeys;
    }

    /** Returns the key map used for the Tabs widget. */
    public KeyMap tabsKeys() {
        return tabsKeys;
    }

    /**
     * Returns a human-readable table of all bindings, grouped by widget.
     * Suitable for rendering in the Keys tab.
     *
     * @return map of widget \u2192 (action \u2192 key string)
     */
    public Map<String, Map<String, String>> allBindings() {
        final Map<String, Map<String, String>> out = new LinkedHashMap<>();

        out.put("list", bindingMap(listKeys, dev.watashi.tui4j.widget.List.DEFAULT_KEYS));
        out.put("viewport", bindingMap(viewportKeys, Viewport.DEFAULT_KEYS));
        out.put("tabs", bindingMap(tabsKeys, Tabs.DEFAULT_KEYS));

        return out;
    }

    private static Map<String, String> bindingMap(final KeyMap current, final KeyMap defaults) {
        final Map<String, String> map = new LinkedHashMap<>();
        for (final String name : current.names()) {
            final List<String> keys = current.keys(name);
            final List<String> def = defaults.keys(name);
            final String value = keys.isEmpty()
                    ? "(disabled)"
                    : String.join(", ", keys);
            final String suffix = !keys.equals(def) ? " \u2192 default: " + String.join(", ", def) : "";
            map.put(name, value + suffix);
        }
        return map;
    }
}