/**
 * tui4j — Bubble Tea-style terminal user interfaces for Java.
 *
 * <p>The runtime is built around a small model-view-update loop: an immutable
 * model, a pure {@code update(model, msg)} function returning the next model
 * plus a command, and a declarative {@code view(model)}. Side effects are
 * described as data and executed by the runtime.
 *
 * <p>See {@code SPEC.md} in the repository for the full design.
 */
package dev.watashi.tui4j;
