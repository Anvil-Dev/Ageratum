package dev.anvilcraft.resource.ageratum.client.gui;

import dev.anvilcraft.lib.v2.rendering.sdf.SdfGraphics;
import dev.anvilcraft.resource.ageratum.client.layout.GuideLayout;
import dev.anvilcraft.resource.ageratum.client.layout.LayoutGeometry.Rect;
import dev.anvilcraft.resource.ageratum.client.layout.LayoutTexture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.util.function.LongSupplier;

/// 独立于文档缩放的瞬态缩放浮窗，位于窗口 GUI 坐标系右上角。
public final class GuideZoomSlider {
    private static final int FADE_IN_MS = 150;
    private static final int HOLD_MS = 2000;
    private static final int FADE_OUT_MS = 200;
    private static final int WIDTH = 166;
    private static final int HEIGHT = 60;
    private static final int MARGIN = 10;
    private static final int THUMB_WIDTH = 10;
    private final LongSupplier millis;
    private long fadeInAt;
    private long fadeOutAt = Long.MIN_VALUE;
    private boolean dismissed = true;

    private Rect bounds = Rect.EMPTY;
    private Rect track = Rect.EMPTY;
    private Rect reset = Rect.EMPTY;
    private Rect minus = Rect.EMPTY;
    private Rect plus = Rect.EMPTY;
    private float unit;
    private double zoom;
    private double defaultZoom;
    private double dragTravel;
    private double dragStartX;
    private double dragStartZoom;

    public GuideZoomSlider() { this(Util::getMillis); }

    public GuideZoomSlider(LongSupplier millis) { this.millis = millis; }

    public void show() {
        long now = this.millis.getAsLong();
        this.fadeInAt = now - Math.round(this.opacity(now) * FADE_IN_MS);
        this.fadeOutAt = now + HOLD_MS;
        this.dismissed = false;
    }

    public boolean visible() {
        return !this.dismissed && this.bounds.width() > 0 && this.bounds.height() > 0
            && (this.dragging() || this.millis.getAsLong() < this.fadeOutAt + FADE_OUT_MS);
    }

    public float opacity() { return this.opacity(this.millis.getAsLong()); }

    private float opacity(long now) {
        if (this.fadeOutAt == Long.MIN_VALUE) return 0;
        float enter = Math.clamp((now - this.fadeInAt) / (float) FADE_IN_MS, 0, 1);
        float exit = this.dragging() ? 1 : Math.clamp(1 - (now - this.fadeOutAt) / (float) FADE_OUT_MS, 0, 1);
        return Math.min(enter, exit);
    }

    public boolean dismiss(boolean controlDown) {
        if (!this.visible() || controlDown || this.dragging()) return false;
        long now = this.millis.getAsLong();
        this.fadeOutAt = now - Math.round((1 - this.opacity(now)) * FADE_OUT_MS);
        this.dismissed = true;
        return true;
    }

    /// 根据当前窗口视口更新浮窗与子控件的布局区域。
    ///
    /// @param viewport 窗口 GUI 坐标视口
    /// @param zoom 当前缩放比例
    /// @param defaultZoom 配置的默认缩放比例
    public void update(Rect viewport, double zoom, double defaultZoom) {
        this.zoom = GuideScale.clamp(zoom);
        this.defaultZoom = GuideScale.clamp(defaultZoom);
        this.unit = Math.min(1f, Math.min(viewport.width() / (float) (WIDTH + 2 * MARGIN),
            viewport.height() / (float) (HEIGHT + 2 * MARGIN)));
        int margin = Math.round(MARGIN * this.unit);
        int width = Math.round(WIDTH * this.unit);
        this.bounds = new Rect(viewport.right() - margin - width, viewport.y() + margin, width, Math.round(HEIGHT * this.unit));
        this.reset = this.toGui(99, 8, 57, 19);
        this.minus = this.toGui(8, 31, 22, 22);
        this.plus = this.toGui(136, 31, 22, 22);
        this.track = this.toGui(35, 40, 96, 4);
    }

    private Rect toGui(int x, int y, int width, int height) {
        int left = Math.round(x * this.unit), top = Math.round(y * this.unit);
        return new Rect(this.bounds.x() + left, this.bounds.y() + top,
            Math.round((x + width) * this.unit) - left, Math.round((y + height) * this.unit) - top);
    }

    public Rect track() { return this.track; }
    public Rect resetButton() { return this.reset; }
    /// 返回减少缩放步进按钮的 GUI 坐标区域。
    ///
    /// @return 减号按钮矩形
    public Rect minusButton() {
        return this.minus;
    }

    /// 返回增加缩放步进按钮的 GUI 坐标区域。
    ///
    /// @return 加号按钮矩形
    public Rect plusButton() {
        return this.plus;
    }

    /// 返回当前缩放比例对应的滑块矩形区域。
    ///
    /// @return 滑块矩形
    public Rect thumb() {
        int width = Math.min(this.track.width(), Math.max(1, Math.round(THUMB_WIDTH * this.unit)));
        double fraction = (this.zoom - GuideScale.MIN) / (GuideScale.MAX - GuideScale.MIN);
        int x = this.track.x() + (int) Math.round(fraction * (this.track.width() - width));
        return new Rect(x, this.track.y() + (this.track.height() - width) / 2, width, width);
    }

    private float slideOffset(float opacity) {
        return -4 * this.unit * (1 - opacity) * (1 - opacity);
    }

    /// 判断指定 GUI 坐标是否位于当前可见的浮窗区域内。
    ///
    /// @param x GUI 横坐标
    /// @param y GUI 纵坐标
    /// @return 位于可见浮窗内时返回 `true`
    public boolean contains(double x, double y) {
        return this.visible() && this.bounds.contains(x, y - this.slideOffset(this.opacity()));
    }

    /// 判断指定 GUI 坐标是否位于当前可用的恢复默认按钮内。
    ///
    /// @param x GUI 横坐标
    /// @param y GUI 纵坐标
    /// @return 浮窗可见、当前比例非默认值且坐标命中按钮时返回 `true`
    public boolean resetContains(double x, double y) {
        return this.visible() && this.zoom != this.defaultZoom && this.reset.contains(x, y - this.slideOffset(this.opacity()));
    }

    public boolean dragging() { return this.dragTravel > 0; }
    public double zoom() { return this.zoom; }

    /// 处理浮窗上的主指针按下事件（步进按钮点击或轨道拖动开始）。
    ///
    /// @param x GUI 横坐标
    /// @param y GUI 纵坐标
    /// @return 消费该事件时返回 `true`
    public boolean press(double x, double y) {
        if (!this.contains(x, y)) return false;
        y -= this.slideOffset(this.opacity());
        if (this.minus.contains(x, y) || this.plus.contains(x, y)) {
            this.show();
            this.zoom = GuideScale.scroll(this.zoom, this.minus.contains(x, y) ? -1 : 1, true);
            return true;
        }
        if (x < this.track.x() || x >= this.track.right() || y < this.minus.y() || y >= this.minus.bottom()) return false;
        Rect thumb = this.thumb();
        int travel = this.track.width() - thumb.width();
        if (travel <= 0) return false;
        this.show();
        this.dragTravel = travel;
        if (x < thumb.x() || x >= thumb.right()) {
            double fraction = (x - this.track.x() - thumb.width() / 2.0) / this.dragTravel;
            this.zoom = GuideScale.clamp(GuideScale.MIN + fraction * (GuideScale.MAX - GuideScale.MIN));
        }
        this.dragStartX = x;
        this.dragStartZoom = this.zoom;
        return true;
    }

    public double drag(double x) {
        if (this.dragging()) {
            this.zoom = GuideScale.clamp(this.dragStartZoom + (x - this.dragStartX) / this.dragTravel * (GuideScale.MAX - GuideScale.MIN));
        }
        return this.zoom;
    }

    public void cancel() {
        if (this.dragging()) this.show();
        this.dragTravel = 0;
    }

    /// 在顶层渲染缩放浮窗，并在鼠标悬停期间保持显示。
    ///
    /// @param graphics GUI 绘制上下文
    /// @param layout 当前手册布局配置
    /// @param mouseX 当前 GUI 鼠标横坐标
    /// @param mouseY 当前 GUI 鼠标纵坐标
    public void render(GuiGraphicsExtractor graphics, GuideLayout layout, int mouseX, int mouseY) {
        if (this.contains(mouseX, mouseY)) this.show();
        float opacity = this.opacity();
        if (opacity <= 0 || this.bounds.width() == 0 || this.bounds.height() == 0) return;
        float offset = this.slideOffset(opacity);
        graphics.nextStratum();
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(0, offset);
        try {
            this.drawPanel(graphics, layout, opacity, mouseX, mouseY - offset);
        } finally {
            pose.popMatrix();
        }
    }

    private void drawPanel(GuiGraphicsExtractor graphics, GuideLayout layout, float opacity, int mouseX, float mouseY) {
        int ink = layout.color("colors.label_text_clickable", 0xFF5D4630);
        int background = layout.color("colors.zoom_panel", 0xFFFFF7E7);
        final int trackColor = layout.color("textures.zoom_track.tint", layout.color("colors.zoom_track", 0xFFC2B49B));
        final int accent = layout.color("textures.zoom_thumb.tint", layout.color("colors.zoom_thumb", 0xFF8B7355));
        boolean canReset = this.zoom != this.defaultZoom;
        int resetColor = this.reset.contains(mouseX, mouseY) ? layout.color("colors.zoom_reset_hover", 0xFFA65432)
            : layout.color("colors.zoom_reset", 0xFF86442C);
        SdfGraphics sdf = SdfGraphics.instance.reset().center(true);
        float cx = this.bounds.x() + this.bounds.width() * 0.5f;
        float cy = this.bounds.y() + this.bounds.height() * 0.5f;
        sdf.box(cx, cy + 2 * this.unit, this.bounds.width(), this.bounds.height()).round(9 * this.unit)
            .smooth(3 * this.unit).color(LayoutTexture.withOpacity(0x40000000, opacity)).draw(graphics);
        sdf.box(cx, cy, this.bounds.width(), this.bounds.height()).smooth(0).round(9 * this.unit)
            .color(LayoutTexture.withOpacity(background, opacity)).draw(graphics)
            .stroke(1.5f * this.unit).color(LayoutTexture.withOpacity(ink, opacity * 0.25f)).draw(graphics).stroke(0);
        sdf.box(this.reset.x() + this.reset.width() * 0.5f, this.reset.y() + this.reset.height() * 0.5f,
                this.reset.width(), this.reset.height()).round(5 * this.unit)
            .color(LayoutTexture.withOpacity(canReset ? resetColor : ink, canReset ? opacity : opacity * 0.1f)).draw(graphics);
        this.drawStep(sdf, graphics, this.minus, false, this.zoom > GuideScale.MIN, ink, opacity, mouseX, mouseY);
        this.drawStep(sdf, graphics, this.plus, true, this.zoom < GuideScale.MAX, ink, opacity, mouseX, mouseY);
        Rect thumb = this.thumb();
        float tx = thumb.x() + thumb.width() * 0.5f;
        float ty = this.track.y() + this.track.height() * 0.5f;
        sdf.box(this.track.x() + this.track.width() * 0.5f, ty, this.track.width(), this.track.height())
            .round(this.track.height() * 0.5f).color(LayoutTexture.withOpacity(trackColor, opacity)).draw(graphics);
        sdf.box((this.track.x() + tx) * 0.5f, ty, tx - this.track.x(), this.track.height())
            .color(LayoutTexture.withOpacity(accent, opacity)).draw(graphics);
        sdf.circle(tx, ty, thumb.width() * 0.5f).round(0).draw(graphics).reset();
        int text = LayoutTexture.withOpacity(ink, opacity);
        this.label(graphics, Component.translatable("ageratum.guide.zoom.title").getString(), this.toGui(11, 9, 36, 16), 1.25f, text);
        this.label(graphics, Math.round(this.zoom * 100) + "%", this.toGui(48, 9, 45, 16), 1.55f, text);
        this.label(graphics, Component.translatable("ageratum.guide.zoom.default").getString(), this.reset.inset(4, 1, 4, 1),
            1.1f, LayoutTexture.withOpacity(canReset ? 0xFFFFF4DE : ink, canReset ? opacity : opacity * 0.55f));
    }

    private void drawStep(SdfGraphics sdf, GuiGraphicsExtractor graphics, Rect button, boolean plus, boolean enabled,
                          int ink, float opacity, int mouseX, float mouseY) {
        float x = button.x() + button.width() * 0.5f;
        float y = button.y() + button.height() * 0.5f;
        if (enabled && button.contains(mouseX, mouseY)) {
            sdf.circle(x, y, button.width() * 0.5f).round(0).color(LayoutTexture.withOpacity(ink, opacity * 0.12f)).draw(graphics);
        }
        float r = 4 * this.unit;
        sdf.segment(x - r, y, x + r, y).round(0.85f * this.unit)
            .color(LayoutTexture.withOpacity(ink, enabled ? opacity : opacity * 0.35f)).draw(graphics);
        if (plus) sdf.segment(x, y - r, x, y + r).draw(graphics);
    }

    private void label(GuiGraphicsExtractor graphics, String text, Rect area, float size, int color) {
        if (area.width() <= 0 || area.height() <= 0) return;
        GuideFont font = GuideFont.get();
        int width = Math.max(1, font.width(text));
        float scale = Math.min(size * this.unit, Math.min(area.width() / (float) width, area.height() / (float) font.lineHeight));
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(area.x() + (area.width() - width * scale) / 2, area.y() + (area.height() - font.lineHeight * scale) / 2);
        pose.scale(scale, scale);
        font.draw(graphics, text, 0, 0, color, false);
        pose.popMatrix();
    }
}
