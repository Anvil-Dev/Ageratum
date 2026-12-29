package dev.anvilcraft.resource.ageratum.client.gui;

import dev.anvilcraft.lib.v2.font.AnvilLibFont;
import dev.anvilcraft.lib.v2.font.sdf.SdfGlyphAtlas;
import dev.anvilcraft.lib.v2.font.sdf.SdfTextMetrics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import java.awt.Font;
import java.util.List;

/** Uses the selected AnvilLib font's fractional advances and pair kerning throughout the guide. */
public final class GuideFont {
    private static GuideFont current;
    private final Font font;
    private final SdfTextMetrics metrics;
    private final StringSplitter splitter;
    public final int lineHeight;

    private GuideFont(Font font, int lineHeight) {
        this.font = font;
        this.lineHeight = lineHeight;
        this.metrics = new SdfTextMetrics(font, lineHeight);
        this.splitter = new StringSplitter((cp, style) -> {
            if (cp == '\n' || cp == '\r') return 0;
            SdfGlyphAtlas atlas = this.metrics.atlas(style);
            return atlas.advance(cp) * this.metrics.scale(atlas);
        });
    }

    public static GuideFont get() {
        Font selected = AnvilLibFont.getSelectFont();
        int height = Minecraft.getInstance().font.lineHeight;
        if (current == null || !current.font.equals(selected) || current.lineHeight != height) current = new GuideFont(selected, height);
        return current;
    }

    /** Compatibility for callers requiring a vanilla splitter. Its per-codepoint API cannot express kerning. */
    public StringSplitter getSplitter() { return this.splitter; }

    public int width(String text) { return this.width(FormattedText.of(text)); }
    public int width(FormattedText text) { return (int) Math.ceil(this.metrics.width(text)); }
    public int width(FormattedCharSequence text) { return (int) Math.ceil(this.metrics.width(text)); }

    public String plainSubstrByWidth(String text, int width) {
        // Titles may contain legacy § codes. Count only visible glyphs, as width() does.
        return this.metrics.headByWidth(FormattedText.of(text), Math.max(0, width)).getString(Component.STRING_SIZE_LIMIT);
    }

    public List<FormattedCharSequence> split(FormattedText text, int width) {
        return Language.getInstance().getVisualOrder(this.metrics.split(text, Math.max(1, width)));
    }

    public @Nullable Style styleAt(FormattedCharSequence text, double x) {
        if (x < 0 || !Double.isFinite(x)) return null;
        Style[] found = {null};
        this.visitRuns(text, (style, start, end) -> {
            if (x >= end) return true;
            found[0] = style;
            return false;
        });
        return found[0];
    }

    public void draw(GuiGraphicsExtractor graphics, String text, int x, int y, int color, boolean shadow) {
        // The SDF string overload renders § codes literally. Use the same styled path
        // as document text so colors, resets and font styles agree with our metrics.
        this.draw(graphics, FormattedText.of(text), x, y, color, shadow);
    }

    public void draw(GuiGraphicsExtractor graphics, FormattedText text, int x, int y, int color, boolean shadow) {
        this.draw(graphics, Language.getInstance().getVisualOrder(text), x, y, color, shadow);
    }

    public void draw(GuiGraphicsExtractor graphics, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(x, y);
            boolean[] hasUnderline = {false};
            FormattedCharSequence glyphs = sink -> text.accept((index, style, cp) -> {
                if (style.isUnderlined()) {
                    hasUnderline[0] = true;
                    style = style.withUnderlined(false);
                }
                return sink.accept(index, style, cp);
            });
            graphics.anvillib$text(this.font, glyphs, 0, 0, color, shadow);
            if (!hasUnderline[0]) return;

            // Keep the underline below CJK glyphs. Transform a unit quad so both ends retain subpixel precision.
            double pixelsPerUnit = Math.hypot(pose.m10(), pose.m11()) * Minecraft.getInstance().getWindow().getGuiScale();
            if (pixelsPerUnit <= 0) return;
            pose.translate(0, this.lineHeight);
            pose.scale(1, Math.max(0.5f, (float) (1 / pixelsPerUnit)));
            this.visitRuns(text, (style, start, end) -> {
                if (style.isUnderlined() && end > start) {
                    int tint = style.getColor() == null ? color : (color & 0xFF000000) | style.getColor().getValue();
                    pose.pushMatrix();
                    pose.translate(start, 0);
                    pose.scale(end - start, 1);
                    graphics.fill(0, 0, 1, 1, tint);
                    pose.popMatrix();
                }
                return true;
            });
        } finally {
            pose.popMatrix();
        }
    }

    @FunctionalInterface
    private interface RunVisitor {
        boolean visit(Style style, float start, float end);
    }

    /** Walk contiguous styles in visual order, sharing exact boundaries between underline and hit testing. */
    private void visitRuns(FormattedCharSequence text, RunVisitor visitor) {
        class Runs implements FormattedCharSink {
            private final StringBuilder run = new StringBuilder();
            private Style style = Style.EMPTY;
            private float start;

            @Override
            public boolean accept(int index, Style style, int cp) {
                if (!this.style.equals(style)) {
                    if (!this.run.isEmpty() && !this.flush(style, cp)) return false;
                    this.style = style;
                }
                this.run.appendCodePoint(cp);
                return true;
            }

            boolean flush(Style nextStyle, int next) {
                SdfGlyphAtlas atlas = metrics.atlas(this.style);
                // The renderer adds kerning across color and decoration changes. Include the next
                // glyph in the measurement, then subtract only its advance to retain the pair adjustment.
                boolean sameFont = next >= 0 && atlas == metrics.atlas(nextStyle);
                if (sameFont) this.run.appendCodePoint(next);
                float advance = atlas.textAdvance(this.run.toString());
                if (sameFont) advance -= atlas.advance(next);
                float end = this.start + advance * metrics.scale(atlas);
                boolean more = visitor.visit(this.style, this.start, end);
                this.start = end;
                this.run.setLength(0);
                return more;
            }
        }
        Runs runs = new Runs();
        if (text.accept(runs) && !runs.run.isEmpty()) runs.flush(Style.EMPTY, -1);
    }
}
