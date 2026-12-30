package dev.anvilcraft.resource.ageratum.client.gui;

import dev.anvilcraft.lib.v2.font.AnvilLibFont;
import dev.anvilcraft.lib.v2.font.extension.GuiGraphicsExtractorExtension;
import dev.anvilcraft.lib.v2.font.sdf.SdfGlyphAtlas;
import dev.anvilcraft.lib.v2.font.sdf.SdfTextMetrics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;

import java.awt.Font;
import java.util.List;
import javax.annotation.Nullable;

/**
 * 手册文本的测量、换行、绘制和命中测试共用 AnvilLib 当前字体的浮点字宽和字偶距。
 */
public final class GuideFont {
    private static GuideFont current;
    private final Font font;
    private final SdfTextMetrics metrics;
    private final StringSplitter splitter;
    /**
     * 手册文本的行高，单位为逻辑像素。
     */
    public final int lineHeight;

    private GuideFont(Font font, int lineHeight) {
        this.font = font;
        this.lineHeight = lineHeight;
        this.metrics = new SdfTextMetrics(font, lineHeight);
        this.splitter = new StringSplitter((cp, style) -> {
            if (cp == '\n' || cp == '\r') {
                return 0;
            }
            SdfGlyphAtlas atlas = this.metrics.atlas(style);
            return atlas.advance(cp) * this.metrics.scale(atlas);
        });
    }

    /**
     * 获取与当前所选字体和游戏行高匹配的手册字体。
     *
     * @return 当前手册字体
     */
    public static GuideFont get() {
        Font selected = AnvilLibFont.getSelectFont();
        int height = Minecraft.getInstance().font.lineHeight;
        if (current == null || !current.font.equals(selected) || current.lineHeight != height) {
            current = new GuideFont(selected, height);
        }
        return current;
    }

    /**
     * 获取供原版接口使用的分行器。其逐字符宽度回调无法计算字偶距。
     *
     * @return 使用当前字体字宽的原版分行器
     */
    public StringSplitter getSplitter() {
        return this.splitter;
    }

    /**
     * 测量可包含传统格式代码的字符串的显示宽度。
     *
     * @param text 待测量的文本
     * @return 向上取整的宽度，单位为逻辑像素
     */
    public int width(String text) {
        return this.width(FormattedText.of(text));
    }

    /**
     * 测量带样式的文本的显示宽度。
     *
     * @param text 待测量的文本
     * @return 向上取整的宽度，单位为逻辑像素
     */
    public int width(FormattedText text) {
        return (int) Math.ceil(this.metrics.width(text));
    }

    /**
     * 测量按视觉顺序排列的字符序列的显示宽度。
     *
     * @param text 待测量的文本
     * @return 向上取整的宽度，单位为逻辑像素
     */
    public int width(FormattedCharSequence text) {
        return (int) Math.ceil(this.metrics.width(text));
    }

    /**
     * 截取指定宽度内可显示的文本前缀，计算宽度时忽略格式代码。
     *
     * @param text  原始字符串
     * @param width 可用宽度，负值按零处理
     * @return 可显示的纯文本前缀
     */
    public String plainSubstrByWidth(String text, int width) {
        return this.metrics.headByWidth(FormattedText.of(text), Math.max(0, width)).getString();
    }

    /**
     * 按可用宽度换行，保留样式并按当前语言确定视觉顺序。
     *
     * @param text  待换行的文本
     * @param width 每行可用宽度，至少按一个逻辑像素处理
     * @return 按显示顺序排列的各行字符序列
     */
    public List<FormattedCharSequence> split(FormattedText text, int width) {
        return Language.getInstance().getVisualOrder(this.metrics.split(text, Math.max(1, width)));
    }

    /**
     * 按下划线绘制所用的样式区间查找指定位置的文本样式。
     *
     * @param text 按视觉顺序排列的一行字符
     * @param x    相对于行首的水平偏移，单位为逻辑像素
     * @return 命中位置的样式，位置无效或超出文本范围时返回 {@code null}
     */
    @Nullable
    public Style styleAt(FormattedCharSequence text, double x) {
        if (x < 0 || !Double.isFinite(x)) {
            return null;
        }
        Style[] found = {null};
        this.visitRuns(text, (style, start, end) -> {
            if (x >= end) {
                return true;
            }
            found[0] = style;
            return false;
        });
        return found[0];
    }

    /**
     * 绘制可包含传统格式代码的字符串。
     *
     * @param graphics 当前 GUI 绘制上下文
     * @param text     待绘制的文本
     * @param x        起点横坐标
     * @param y        行顶纵坐标
     * @param color    默认文本颜色，采用 ARGB 格式
     * @param shadow   是否绘制阴影
     */
    public void draw(GuiGraphics graphics, String text, int x, int y, int color, boolean shadow) {
        // SDF 的字符串重载会直接显示 § 代码，先交给格式解析器处理。
        this.draw(graphics, FormattedText.of(text), x, y, color, shadow);
    }

    /**
     * 绘制带样式的文本。
     *
     * @param graphics 当前 GUI 绘制上下文
     * @param text     待绘制的文本
     * @param x        起点横坐标
     * @param y        行顶纵坐标
     * @param color    默认文本颜色，采用 ARGB 格式
     * @param shadow   是否绘制阴影
     */
    public void draw(GuiGraphics graphics, FormattedText text, int x, int y, int color, boolean shadow) {
        this.draw(graphics, Language.getInstance().getVisualOrder(text), x, y, color, shadow);
    }

    /**
     * 绘制按视觉顺序排列的字符序列。
     *
     * @param graphics 当前 GUI 绘制上下文
     * @param text     待绘制的文本
     * @param x        起点横坐标
     * @param y        行顶纵坐标
     * @param color    默认文本颜色，采用 ARGB 格式
     * @param shadow   是否绘制阴影
     */
    public void draw(GuiGraphics graphics, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
        var pose = graphics.pose();
        pose.pushPose();
        try {
            pose.translate(x, y, 0);
            boolean[] hasUnderline = {false};
            FormattedCharSequence glyphs = sink -> text.accept((index, style, cp) -> {
                if (style.isUnderlined()) {
                    hasUnderline[0] = true;
                    style = style.withUnderlined(false);
                }
                return sink.accept(index, style, cp);
            });
            ((GuiGraphicsExtractorExtension) graphics).anvillib$text(this.font, glyphs, 0, 0, color, shadow);
            if (!hasUnderline[0]) {
                return;
            }

            // 在汉字下方绘制下划线，缩放单位矩形以保留两端的亚像素精度。
            double pixelsPerUnit = Math.hypot(pose.last().pose().m10(), pose.last().pose().m11())
                * Minecraft.getInstance().getWindow().getGuiScale();
            if (pixelsPerUnit <= 0) {
                return;
            }
            pose.translate(0, this.lineHeight, 0);
            pose.scale(1, Math.max(0.5f, (float) (1 / pixelsPerUnit)), 1);
            this.visitRuns(text, (style, start, end) -> {
                if (style.isUnderlined() && end > start) {
                    final int tint = style.getColor() == null ? color : (color & 0xFF000000) | style.getColor().getValue();
                    pose.pushPose();
                    pose.translate(start, 0, 0);
                    pose.scale(end - start, 1, 1);
                    graphics.fill(0, 0, 1, 1, tint);
                    pose.popPose();
                }
                return true;
            });
        } finally {
            pose.popPose();
        }
    }

    @FunctionalInterface
    private interface RunVisitor {
        boolean visit(Style style, float start, float end);
    }

    // 按视觉顺序遍历连续样式区间，让下划线和点击命中共用边界。
    private void visitRuns(FormattedCharSequence text, RunVisitor visitor) {
        class Runs implements FormattedCharSink {
            private final StringBuilder run = new StringBuilder();
            private Style style = Style.EMPTY;
            private float start;

            @Override
            public boolean accept(int index, Style style, int cp) {
                if (!this.style.equals(style)) {
                    if (!this.run.isEmpty() && !this.flush(style, cp)) {
                        return false;
                    }
                    this.style = style;
                }
                this.run.appendCodePoint(cp);
                return true;
            }

            boolean flush(Style nextStyle, int next) {
                SdfGlyphAtlas atlas = GuideFont.this.metrics.atlas(this.style);
                // 颜色或装饰改变时仍需保留字偶距。测量时包含下一个字形，再扣除它自身的宽度。
                boolean sameFont = next >= 0 && atlas == GuideFont.this.metrics.atlas(nextStyle);
                if (sameFont) {
                    this.run.appendCodePoint(next);
                }
                float advance = atlas.textAdvance(this.run.toString());
                if (sameFont) {
                    advance -= atlas.advance(next);
                }
                float end = this.start + advance * GuideFont.this.metrics.scale(atlas);
                boolean more = visitor.visit(this.style, this.start, end);
                this.start = end;
                this.run.setLength(0);
                return more;
            }
        }

        Runs runs = new Runs();
        if (text.accept(runs) && !runs.run.isEmpty()) {
            runs.flush(Style.EMPTY, -1);
        }
    }
}
