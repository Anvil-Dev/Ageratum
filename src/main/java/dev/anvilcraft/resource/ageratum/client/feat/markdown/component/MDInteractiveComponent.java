package dev.anvilcraft.resource.ageratum.client.feat.markdown.component;

import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;

/**
 * The runtime state for one top-level Markdown component in an open guide.
 * Mouse positions and drag deltas are relative to the component, in guide
 * layout units. Wheel deltas are passed through unchanged.
 */
public interface MDInteractiveComponent extends GuiEventListener, Renderable {
    /** The content may be taller than the viewport. Invalidate layout when its height changes. */
    int getHeight(int availableWidth, int viewportHeight);

    /** Preferred width before measurement, clamped to the available width by the host. */
    default int getPreferredWidth(int availableWidth, int viewportHeight) {
        return availableWidth;
    }

    default void tick() {}

    /** Called when the guide cancels a press before its matching release. */
    default void mouseCaptureLost() {}

    /** Called once when the instance is detached from its page. */
    default void removed() {}
}
