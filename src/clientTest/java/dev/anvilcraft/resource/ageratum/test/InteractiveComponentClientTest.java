package dev.anvilcraft.resource.ageratum.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.anvilcraft.resource.ageratum.client.AgeratumClient;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.GuideDocumentCache;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.MDDocument;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.MDRenderContext;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.MDComponent;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.MDComponentHost;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.MDInteractiveComponent;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.extend.MDInteractiveDemoComponent;
import dev.anvilcraft.resource.ageratum.client.gui.GuideScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class InteractiveComponentClientTest {
    private static final MouseButtonInfo LEFT = new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, InputConstants.MOD_SHIFT);

    private InteractiveComponentClientTest() {}

    static void verify(Minecraft minecraft) {
        for (String language : List.of("en_us", "zh_cn")) {
            Identifier example = Identifier.parse("ageratum:ageratum/" + language + "/examples/interactive.md");
            MDDocument document = GuideDocumentCache.getParsedDocument(example).orElseThrow();
            check(document.components().stream().filter(MDInteractiveDemoComponent.class::isInstance).count() == 2, "both sliders are parsed");
        }
        Screen previous = minecraft.gui.screen();
        double oldScale = AgeratumClient.CONFIG.scale;
        try {
            verifyEntries(minecraft, previous);
            verifyPreviewReplacement(minecraft);
        } finally {
            AgeratumClient.CONFIG.scale = oldScale;
            minecraft.gui.setScreen(previous);
        }
    }

    private static void verifyEntries(Minecraft minecraft, @Nullable Screen previous) {
        Identifier id = Identifier.parse("ageratum:ageratum/en_us/interactive_probe.md");
        ProbeElement shared = new ProbeElement();
        FailedElement failed = new FailedElement();
        MDDocument document = new MDDocument(id, Map.of(), List.of(shared, shared, failed));
        GuideScreen screen = new GuideScreen(id, document, List.of(), false);
        check(shared.instances.isEmpty(), "construction does not mount");
        minecraft.gui.setScreen(screen);
        check(shared.instances.size() == 2 && failed.attempts == 1 && failed.measurements > 0, "mount per occurrence and legacy fallback");
        Probe first = shared.instances.get(0);
        Probe second = shared.instances.get(1);
        check(first.host.toScreen(0, 0).y() < second.host.toScreen(0, 0).y(), "one parsed element can have two positions");
        check(second.host.isInsideViewport(10, 8), "second occurrence is visible");
        int measurements = first.measurements;
        extract(minecraft, screen, second);
        check(first.renders == 1 && second.renders == 1 && first.measurements == measurements, "render once with cached measurement");
        expectNoContext(second);

        check(screen.mouseClicked(click(second, 10, 8), true), "second occurrence handles click");
        check(first.clicks == 0 && second.clicks == 1 && second.doubleClick, "independent click with double-click flag");
        check(second.lastClick.buttonInfo().equals(LEFT), "modifiers and button pass through");
        near(second.lastClick.x(), 10, "local click x");
        near(second.lastClick.y(), 8, "local click y");
        check(second.focused && screen.isInputCaptured(), "focus captures input");

        screen.mouseMoved(0, 0);
        KeyEvent key = new KeyEvent(InputConstants.KEY_A, InputConstants.KEYCODE_A, 0, false);
        check(screen.keyPressed(key) && screen.keyReleased(key), "key events reach focus off hover");
        check(screen.charTyped(new CharacterEvent('字')), "character reaches focus off hover");
        PreeditEvent preedit = new PreeditEvent("test", 4, List.of("test"), 0);
        check(screen.preeditUpdated(preedit) && second.preedit == preedit && first.typed == 0, "preedit reaches only focus");
        check(screen.preeditUpdated(null) && second.preedit == null, "cleared preedit is forwarded");

        AgeratumClient.CONFIG.scale = screen.getZoom() > 1.1 ? 0.875 : 1.375;
        screen.tick();
        minecraft.resizeGui();
        check(shared.instances.size() == 2 && second.focused && second.typed == 1 && second.ticks == 1, "zoom and resize preserve state");
        check(failed.attempts == 1, "layout does not retry failed factories");
        double scale = screen.getScale();
        KeyEvent end = new KeyEvent(InputConstants.KEY_END, InputConstants.KEYCODE_END, 0, false);
        check(screen.keyPressed(end) && !second.host.isInsideViewport(10, 8), "unconsumed shortcut scrolls while captured");
        check(screen.mouseDragged(click(second, -12, 7), 3 / scale, -4 / scale), "captured drag outside content");
        near(second.dragX, 3, "local dx");
        near(second.dragY, -4, "local dy");
        MouseButtonEvent outside = click(second, -12, 7);
        screen.mouseReleased(new MouseButtonEvent(outside.x(), outside.y(), new MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT, 0)));
        check(second.releases == 0, "unrelated button does not release capture");
        check(screen.mouseReleased(outside) && second.releases == 1 && second.captureLosses == 0, "normal release outside ends capture");
        KeyEvent home = new KeyEvent(InputConstants.KEY_HOME, InputConstants.KEYCODE_HOME, 0, false);
        check(screen.keyPressed(home) && second.host.isInsideViewport(10, 8), "scroll back to the retained instance");

        MDComponentHost.ScreenPoint point = second.host.toScreen(10, 8);
        check(screen.mouseScrolled(point.x(), point.y(), 0.25, 0), "horizontal-only gesture is delivered");
        point = first.host.toScreen(10, 8);
        check(screen.mouseScrolled(point.x(), point.y(), -0.5, 1), "gesture continues across entries");
        check(second.wheelX == -0.5 && second.wheelY == 1 && second.scrolls == 2 && first.scrolls == 0, "gesture keeps target and both axes");

        double oldSecondY = second.host.toScreen(0, 0).y();
        first.height += 20;
        first.host.invalidateLayout();
        extract(minecraft, screen, second);
        near(second.host.toScreen(0, 0).y() - oldSecondY, 20 / scale, "invalidation moves the next entry");
        int focusChanges = second.focusChanges;
        KeyEvent escape = new KeyEvent(InputConstants.KEY_ESCAPE, 27, 0, false);
        check(screen.keyPressed(escape) && minecraft.gui.screen() == screen && !screen.isInputCaptured(), "first Escape clears focus");
        check(second.focusChanges == focusChanges + 1, "focus loss is notified");

        check(screen.mouseClicked(click(first, 10, 8), false), "first occurrence handles its own press");
        first.failOnRemoval = true;
        minecraft.gui.setScreen(previous);
        check(first.captureLosses == 1 && first.removals == 1 && second.removals == 1, "close cancels capture and continues after failed cleanup");
        check(!first.focused && !second.focused, "close clears focus");

        GuideScreen reopened = new GuideScreen(id, document, List.of(), false);
        minecraft.gui.setScreen(reopened);
        check(shared.instances.size() == 4 && shared.instances.get(3).typed == 0, "reopening the same document starts fresh");
        Probe navigating = shared.instances.get(3);
        navigating.onClick = () -> minecraft.gui.setScreen(previous);
        check(reopened.mouseClicked(click(navigating, 10, 8), false), "a click can navigate during its callback");
        check(navigating.removals == 1 && !navigating.focused && !reopened.isInputCaptured(),
            "the callback cannot restore focus or capture after navigation");
    }

    private static void verifyPreviewReplacement(Minecraft minecraft) {
        boolean previewEnabled = AgeratumClient.CONFIG.enablePreview;
        Path file = null;
        try {
            Path root = AgeratumClient.getPreviewRootPath();
            Files.createDirectories(root);
            file = Files.createTempFile(root, "interactive-probe-", ".md");
            Files.writeString(file, "# Original preview");
            Identifier id = AgeratumClient.toPreviewLocation(file.getFileName().toString());
            ProbeElement probe = new ProbeElement();
            MDDocument document = new MDDocument(id, Map.of(), List.of(probe));
            PreviewScreen screen = new PreviewScreen(id, document);
            AgeratumClient.CONFIG.enablePreview = true;
            minecraft.gui.setScreen(screen);
            Probe original = probe.instances.getFirst();
            check(screen.mouseClicked(click(original, 10, 8), false), "preview captures input before replacement");
            Files.writeString(file, "<interactive_demo label=\"Reloaded preview\"/>\n");
            screen.tick();
            check(original.removals == 1 && original.captureLosses == 1 && !original.focused, "preview replacement unmounts the old entry");
            check(screen.hasDemo() && !screen.isInputCaptured(), "same preview location uses the replacement and clears input");
        } catch (IOException exception) {
            throw new AssertionError("preview fixture", exception);
        } finally {
            AgeratumClient.CONFIG.enablePreview = previewEnabled;
            if (file != null) {
                try {
                    Files.deleteIfExists(file);
                } catch (IOException exception) {
                    throw new AssertionError("preview fixture cleanup", exception);
                }
            }
        }
    }

    private static final class PreviewScreen extends GuideScreen {
        PreviewScreen(Identifier location, MDDocument document) {
            super(location, document, List.of(), true);
        }

        boolean hasDemo() {
            return this.parsedComponents.getFirst() instanceof MDInteractiveDemoComponent;
        }
    }

    private static MouseButtonEvent click(Probe probe, double x, double y) {
        MDComponentHost.ScreenPoint point = probe.host.toScreen(x, y);
        return new MouseButtonEvent(point.x(), point.y(), LEFT);
    }

    private static void extract(Minecraft minecraft, GuideScreen screen, Probe probe) {
        MDComponentHost.ScreenPoint mouse = probe.host.toScreen(10, 8);
        int x = (int) Math.round(mouse.x());
        int y = (int) Math.round(mouse.y());
        screen.extractRenderState(new GuiGraphicsExtractor(minecraft, new GuiRenderState(), x, y));
        check(probe.graphicsX == x && probe.graphicsY == y, "extractor retains GUI mouse coordinates");
        if (probe.renders == 1) {
            near(probe.renderMouseX, 10 + (x - mouse.x()) * screen.getScale(), "render local x");
            near(probe.renderMouseY, 8 + (y - mouse.y()) * screen.getScale(), "render local y");
        }
    }

    private static void expectNoContext(Probe probe) {
        try {
            probe.host.renderContext();
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("a render context must not escape its callback");
    }

    private static void near(double value, double expected, String message) {
        check(Math.abs(value - expected) < 0.001, message + " (got " + value + ", expected " + expected + ")");
    }

    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }

    private static final class ProbeElement extends MDComponent {
        final List<Probe> instances = new ArrayList<>();

        ProbeElement() {
            super("");
        }

        @Override
        public MDInteractiveComponent createInteractiveComponent(MDComponentHost host) {
            check(host.getContentWidth() > 0 && host.getContentHeight() > 0, "viewport is defined at mount");
            Probe instance = new Probe(host);
            this.instances.add(instance);
            return instance;
        }
    }

    private static final class FailedElement extends MDComponent {
        int attempts;
        int measurements;

        FailedElement() {
            super("");
        }

        @Override
        public MDInteractiveComponent createInteractiveComponent(MDComponentHost host) {
            this.attempts++;
            throw new IllegalStateException("expected factory failure in client test");
        }

        @Override
        public int getHeight(Minecraft minecraft, int maxX, int maxY) {
            check(maxY == Integer.MAX_VALUE, "legacy height retains its original constraints");
            this.measurements++;
            return 2000;
        }
    }

    private static final class Probe implements MDInteractiveComponent {
        final MDComponentHost host;
        int height = 28;
        int measurements;
        int renders;
        int clicks;
        int releases;
        int removals;
        int captureLosses;
        int ticks;
        int focusChanges;
        int typed;
        int graphicsX;
        int graphicsY;
        int scrolls;
        float renderMouseX;
        float renderMouseY;
        double dragX;
        double dragY;
        double wheelX;
        double wheelY;
        boolean focused;
        boolean doubleClick;
        boolean failOnRemoval;
        MouseButtonEvent lastClick;
        @Nullable PreeditEvent preedit;
        @Nullable Runnable onClick;

        Probe(MDComponentHost host) {
            this.host = host;
        }

        @Override
        public int getHeight(int availableWidth, int viewportHeight) {
            check(availableWidth == this.host.getContentWidth() && viewportHeight == this.host.getContentHeight(),
                "interactive measurement uses the viewport size");
            this.measurements++;
            return this.height;
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics) {
            MDRenderContext context = this.host.renderContext();
            check(context.graphics() == graphics && context.maxY() == this.height, "render uses the measured entry");
            this.renders++;
            this.renderMouseX = context.mouseX();
            this.renderMouseY = context.mouseY();
            this.graphicsX = graphics.mouseX();
            this.graphicsY = graphics.mouseY();
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            this.clicks++;
            this.lastClick = event;
            this.doubleClick = doubleClick;
            if (this.onClick != null) this.onClick.run();
            return true;
        }

        @Override
        public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
            check(!this.host.isInsideViewport(event.x(), event.y()), "captured pointer is outside the viewport");
            this.dragX = dx;
            this.dragY = dy;
            return true;
        }

        @Override
        public boolean mouseReleased(MouseButtonEvent event) {
            this.releases++;
            return true;
        }

        @Override
        public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
            this.wheelX = scrollX;
            this.wheelY = scrollY;
            this.scrolls++;
            return true;
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            return this.focused && event.key() == InputConstants.KEY_A;
        }

        @Override
        public boolean keyReleased(KeyEvent event) {
            return this.focused;
        }

        @Override
        public boolean charTyped(CharacterEvent event) {
            this.typed++;
            return this.focused;
        }

        @Override
        public boolean preeditUpdated(@Nullable PreeditEvent event) {
            this.preedit = event;
            return this.focused;
        }

        @Override
        public void setFocused(boolean focused) {
            this.focused = focused;
            this.focusChanges++;
        }

        @Override
        public boolean isFocused() {
            return this.focused;
        }

        @Override
        public boolean capturesInput() {
            return this.focused;
        }

        @Override
        public void tick() {
            this.ticks++;
        }

        @Override
        public void mouseCaptureLost() {
            this.captureLosses++;
        }

        @Override
        public void removed() {
            this.removals++;
            check(!this.focused, "focus is cleared before removal");
            if (this.failOnRemoval) throw new IllegalStateException("expected cleanup failure in client test");
        }
    }
}
