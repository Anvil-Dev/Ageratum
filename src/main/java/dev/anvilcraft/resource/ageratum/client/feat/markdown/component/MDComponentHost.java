package dev.anvilcraft.resource.ageratum.client.feat.markdown.component;

import dev.anvilcraft.resource.ageratum.client.feat.markdown.MDRenderContext;

/** Services for a single occurrence of a component in an open guide. */
public interface MDComponentHost {
    int getContentWidth();

    int getContentHeight();

    /** Returns the current context only during this instance's render callback. */
    MDRenderContext renderContext();

    /** Converts a local position to Minecraft GUI coordinates after layout, even outside the viewport. */
    ScreenPoint toScreen(double localX, double localY);

    /** Tests whether the local position is within the guide's content clip. */
    boolean isInsideViewport(double localX, double localY);

    /** Schedules measurement of this instance at the next layout. */
    void invalidateLayout();

    void requestFocus();

    void clearFocus();

    record ScreenPoint(double x, double y) {}
}
