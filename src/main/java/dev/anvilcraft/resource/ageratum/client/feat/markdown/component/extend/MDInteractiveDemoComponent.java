package dev.anvilcraft.resource.ageratum.client.feat.markdown.component.extend;

import com.mojang.blaze3d.platform.InputConstants;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.MDExtensionContext;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.MDRenderContext;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.MDComponent;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.MDComponentHost;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.MDInteractiveComponent;
import dev.anvilcraft.resource.ageratum.client.gui.GuideFont;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.FormattedText;

/// 通过独立滑块演示手册交互实例的状态管理、鼠标捕获和布局更新。
public final class MDInteractiveDemoComponent extends MDComponent {
    private final String label;

    private MDInteractiveDemoComponent(String label) {
        super(FormattedText.of(label));
        this.label = label;
    }

    /// 从 `<interactive_demo/>` 标签解析滑块示例。
    ///
    /// @param context 扩展标签上下文，可通过 `label` 属性指定标题
    /// @return 使用该标题的滑块组件
    public static MDComponent parse(MDExtensionContext context) {
        return new MDInteractiveDemoComponent(context.params().getOrDefault("label", "Slider"));
    }

    @Override
    public MDInteractiveComponent createInteractiveComponent(MDComponentHost host) {
        return new Slider(host, this.label);
    }

    private static final class Slider implements MDInteractiveComponent {
        private static final int PADDING = 8;
        private static final int HEIGHT = 38;
        private static final int DETAILS_HEIGHT = 16;
        private static final int SLIDER_Y = 21;
        private static final int BUTTON_WIDTH = 16;

        private final MDComponentHost host;
        private final String label;
        private int width;
        private int value;
        private boolean focused;
        private boolean dragging;
        private boolean showDetails;
        private double wheelRemainder;

        private Slider(MDComponentHost host, String label) {
            this.host = host;
            this.label = label;
        }

        @Override
        public int getPreferredWidth(int availableWidth, int viewportHeight) {
            return Math.min(availableWidth, 240);
        }

        @Override
        public int getHeight(int availableWidth, int viewportHeight) {
            this.width = availableWidth;
            return HEIGHT + (this.showDetails ? DETAILS_HEIGHT : 0);
        }

        private int buttonLeft() {
            return Math.max(PADDING, this.width - PADDING - BUTTON_WIDTH);
        }

        private int trackRight() {
            return Math.max(PADDING + 1, this.buttonLeft() - PADDING);
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            if (this.width < 2 * PADDING + BUTTON_WIDTH + 8) {
                return;
            }
            MDRenderContext context = this.host.renderContext();
            int height = context.maxY();
            graphics.fill(0, 0, this.width, height, this.focused ? 0xFF86C8FF : 0xFF515D6C);
            graphics.fill(1, 1, this.width - 1, height - 1, 0xFF243242);
            int right = this.trackRight();
            int handleX = PADDING + Math.round((right - PADDING) * (this.value / 100.0f));
            graphics.fill(PADDING, SLIDER_Y + 5, right, SLIDER_Y + 8, 0xFF687889);
            graphics.fill(PADDING, SLIDER_Y + 5, handleX, SLIDER_Y + 8, 0xFF86C8FF);
            boolean hover = this.isOnTrack(context.mouseX(), context.mouseY())
                && this.host.isInsideViewport(context.mouseX(), context.mouseY());
            graphics.fill(handleX - 2, SLIDER_Y + 1, handleX + 3, SLIDER_Y + 12,
                this.dragging || hover ? 0xFFFFFFFF : 0xFFB8DFFF);
            int button = this.buttonLeft();
            graphics.fill(button, SLIDER_Y, button + BUTTON_WIDTH, SLIDER_Y + 13, 0xFF40566B);
            GuideFont font = GuideFont.get();
            font.draw(graphics, font.plainSubstrByWidth(this.label + "  " + this.value, this.width - 2 * PADDING),
                PADDING, PADDING, 0xFFFFFFFF, false);
            font.draw(graphics, this.showDetails ? "-" : "+", button + 5, SLIDER_Y + 2, 0xFFFFFFFF, false);
            if (this.showDetails) {
                font.draw(graphics, this.value + " / 100", PADDING, HEIGHT, 0xFFB8DFFF, false);
            }
        }

        private boolean isOnTrack(double x, double y) {
            return this.width >= 2 * PADDING + BUTTON_WIDTH + 8
                && x >= PADDING - 2 && x <= this.trackRight() + 2 && y >= SLIDER_Y && y < SLIDER_Y + 13;
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || this.width < 2 * PADDING + BUTTON_WIDTH + 8) {
                return false;
            }
            if (this.isOnTrack(event.x(), event.y())) {
                this.dragging = true;
                this.moveHandle(event.x());
                return true;
            }
            if (event.x() >= this.buttonLeft() && event.x() < this.buttonLeft() + BUTTON_WIDTH
                && event.y() >= SLIDER_Y && event.y() < SLIDER_Y + 13) {
                this.showDetails = !this.showDetails;
                this.host.invalidateLayout();
                return true;
            }
            return false;
        }

        @Override
        public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
            if (!this.dragging) {
                return false;
            }
            this.moveHandle(event.x());
            return true;
        }

        @Override
        public boolean mouseReleased(MouseButtonEvent event) {
            if (!this.dragging) {
                return false;
            }
            this.moveHandle(event.x());
            this.dragging = false;
            return true;
        }

        @Override
        public void mouseCaptureLost() {
            this.dragging = false;
        }

        @Override
        public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
            if (!this.isOnTrack(x, y)) {
                return false;
            }
            this.wheelRemainder += 5 * (scrollX + scrollY);
            int steps = (int) this.wheelRemainder;
            this.wheelRemainder -= steps;
            this.setValue(this.value + steps);
            return true;
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            return switch (event.keycode()) {
                case InputConstants.KEYCODE_LEFT -> {
                    this.setValue(this.value - 1);
                    yield true;
                }
                case InputConstants.KEYCODE_RIGHT -> {
                    this.setValue(this.value + 1);
                    yield true;
                }
                default -> false;
            };
        }

        private void moveHandle(double x) {
            double ratio = (x - PADDING) / (this.trackRight() - PADDING);
            this.setValue((int) Math.round(100 * Math.clamp(ratio, 0, 1)));
        }

        private void setValue(int value) {
            this.value = Math.clamp(value, 0, 100);
        }

        @Override
        public void setFocused(boolean focused) {
            this.focused = focused;
        }

        @Override
        public boolean isFocused() {
            return this.focused;
        }
    }
}
