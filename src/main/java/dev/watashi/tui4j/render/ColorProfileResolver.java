package dev.watashi.tui4j.render;

import dev.watashi.tui4j.style.ColorProfile;

import java.util.Map;
import java.util.Objects;

/**
 * Resolves the color capability of a terminal from environment variables and
 * the terminal type.
 *
 * <p>Rules, in order:
 * <ol>
 *   <li>Non-empty {@code NO_COLOR} disables color.</li>
 *   <li>{@code TERM=dumb} (or a dumb terminal type) disables color.</li>
 *   <li>{@code COLORTERM} equal to {@code truecolor} or {@code 24bit} enables
 *       truecolor.</li>
 *   <li>The effective terminal type containing {@code 256color} enables the
 *       256-color palette.</li>
 *   <li>Otherwise 16-color ANSI is assumed.</li>
 * </ol>
 */
public final class ColorProfileResolver {

    private ColorProfileResolver() {
    }

    /**
     * Resolves the profile from the current process environment and the
     * {@code TERM} variable.
     *
     * @return resolved color profile
     */
    public static ColorProfile resolve() {
        return resolve(System.getenv());
    }

    /**
     * Resolves the profile from an environment map.
     *
     * @param env environment variables
     * @return resolved color profile
     */
    public static ColorProfile resolve(final Map<String, String> env) {
        Objects.requireNonNull(env, "env");
        return resolve(env, env.get("TERM"));
    }

    /**
     * Resolves the profile from an environment map and a detected terminal
     * type.
     *
     * @param env          environment variables
     * @param terminalType terminal type reported by the backend, or {@code null}
     * @return resolved color profile
     */
    public static ColorProfile resolve(final Map<String, String> env, final String terminalType) {
        Objects.requireNonNull(env, "env");
        final String noColor = env.get("NO_COLOR");
        if (noColor != null && !noColor.isEmpty()) {
            return ColorProfile.NO_COLOR;
        }
        final String envTerm = env.getOrDefault("TERM", "");
        if (isDumb(envTerm) || isDumb(terminalType)) {
            return ColorProfile.NO_COLOR;
        }
        final String colorTerm = env.get("COLORTERM");
        if ("truecolor".equalsIgnoreCase(colorTerm) || "24bit".equalsIgnoreCase(colorTerm)) {
            return ColorProfile.TRUECOLOR;
        }
        final String effectiveType = terminalType != null && !terminalType.isBlank() ? terminalType : envTerm;
        if (effectiveType.contains("256color")) {
            return ColorProfile.ANSI256;
        }
        return ColorProfile.ANSI16;
    }

    private static boolean isDumb(final String type) {
        return type != null && type.equalsIgnoreCase("dumb");
    }
}
