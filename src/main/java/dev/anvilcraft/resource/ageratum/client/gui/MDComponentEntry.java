package dev.anvilcraft.resource.ageratum.client.gui;

import com.mojang.logging.LogUtils;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.MDRenderContext;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.MDComponent;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.MDComponentHost;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.MDInteractiveComponent;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** A document occurrence and its layout, owned by one guide screen. */
final class MDComponentEntry implements MDComponentHost {
    private static final Logger LOGGER = LogUtils.getLogger();

    private final GuideScreen screen;
    private final int index;
    MDComponent component;
    @Nullable MDInteractiveComponent interactive;
    boolean attached = true;
    int top;
    int width;
    int height;
    private int measuredWidth = -1;
    private int measuredViewportHeight = -1;
    private boolean needsMeasurement = true;
    private @Nullable MDRenderContext renderContext;

    MDComponentEntry(GuideScreen screen, MDComponent component, int index) {
        this.screen = screen;
        this.component = component;
        this.index = index;
    }

    void mount() {
        try {
            MDInteractiveComponent instance = this.component.createInteractiveComponent(this);
            if (this.attached) {
                this.interactive = instance;
            } else if (instance != null) {
                this.cleanup(instance::removed);
            }
        } catch (Exception | LinkageError | AssertionError exception) {
            LOGGER.warn("Failed to mount guide component {} ({}) in {}", this.index + 1,
                this.component.getClass().getName(), this.screen.documentLocation, exception);
        }
    }

    void remove() {
        MDInteractiveComponent instance = this.interactive;
        this.interactive = null;
        if (instance != null) {
            this.cleanup(instance::removed);
        }
    }

    void cleanup(Runnable callback) {
        try {
            callback.run();
        } catch (Exception | LinkageError | AssertionError exception) {
            LOGGER.warn("Failed to clean up guide component {} ({}) in {}", this.index + 1,
                this.component.getClass().getName(), this.screen.documentLocation, exception);
        }
    }

    int measure(Minecraft minecraft, int width, int viewportHeight, int top) {
        this.top = top;
        MDInteractiveComponent instance = this.interactive;
        if (instance == null) {
            // Legacy elements may change height without notifying the guide, for example when LaTeX finishes.
            this.width = width;
            this.height = Math.max(0, this.component.getHeight(minecraft, width, Integer.MAX_VALUE));
        } else if (this.needsMeasurement || this.measuredWidth != width || this.measuredViewportHeight != viewportHeight) {
            this.needsMeasurement = false;
            this.measuredWidth = width;
            this.measuredViewportHeight = viewportHeight;
            int preferred = instance.getPreferredWidth(width, viewportHeight);
            // A callback can switch screens and unmount this entry synchronously.
            if (!this.attached || this.interactive != instance) return 0;
            this.width = preferred > 0 ? Math.min(preferred, width) : width;
            this.height = Math.max(0, instance.getHeight(this.width, viewportHeight));
        }
        return this.height;
    }

    void extractRenderState(MDRenderContext context) {
        if (this.interactive == null) {
            this.component.extractRenderState(context);
            return;
        }
        this.renderContext = context;
        try {
            this.interactive.extractRenderState(context.graphics());
        } finally {
            this.renderContext = null;
        }
    }

    @Override
    public int getContentWidth() {
        return this.screen.getContentWidth();
    }

    @Override
    public int getContentHeight() {
        return this.screen.getContentHeight();
    }

    @Override
    public MDRenderContext renderContext() {
        if (this.renderContext == null) {
            throw new IllegalStateException("The guide render context is only available during extraction");
        }
        return this.renderContext;
    }

    @Override
    public ScreenPoint toScreen(double localX, double localY) {
        return new ScreenPoint((this.screen.leftPos + this.screen.getContentStartX() + localX) / this.screen.scale,
            (this.screen.topPos + this.screen.getContentStartY() + this.top - this.screen.contentScroll + localY) / this.screen.scale);
    }

    @Override
    public boolean isInsideViewport(double localX, double localY) {
        double viewportY = this.top - this.screen.contentScroll + localY;
        return localX >= 0 && localX < this.getContentWidth() && viewportY >= 0 && viewportY < this.getContentHeight();
    }

    @Override
    public void invalidateLayout() {
        this.needsMeasurement = true;
    }

    @Override
    public void requestFocus() {
        this.screen.requestComponentFocus(this);
    }

    @Override
    public void clearFocus() {
        this.screen.clearComponentFocus(this);
    }
}
