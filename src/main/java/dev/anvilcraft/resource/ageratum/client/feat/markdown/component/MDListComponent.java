package dev.anvilcraft.resource.ageratum.client.feat.markdown.component;

import dev.anvilcraft.lib.v2.rendering.sdf.SdfGraphics;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.MDRenderContext;
import dev.anvilcraft.resource.ageratum.client.gui.GuideFont;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

/**
 * Markdown 列表组件。
 *
 * <p>统一渲染无序列表、有序列表与任务列表，按首行对齐标记并为多位编号预留统一宽度。</p>
 */
public class MDListComponent extends MDBlockComponent<MDListComponent.ListItem> {
    private static final int INDENT_WIDTH = 12;
    private static final int MIN_MARKER_WIDTH = 8;
    private static final int MARKER_GAP = 5;
    private final java.util.Map<Integer, Integer> orderedDigits = new java.util.HashMap<>();

    /**
     * 使用解析后的列表项创建组件。
     */
    public MDListComponent(List<ListItem> items) {
        this(prepare(items));
    }

    private MDListComponent(PreparedData preparedData) {
        super(preparedData.componentText(), preparedData.cachedItems());
        for (CachedItem<ListItem> cached : this.cachedItems) {
            if (cached.item().kind() == ListKind.ORDERED) {
                this.orderedDigits.merge(cached.level(), Integer.toString(cached.item().index()).length(), Math::max);
            }
        }
    }

    /**
     * 创建无序列表项。
     */
    public static ListItem unordered(int level, String text) {
        return new ListItem(ListKind.UNORDERED, Math.max(0, level), 0, false, text);
    }

    /**
     * Creates an unordered item with preformatted text.
     */
    public static ListItem unordered(int level, FormattedText text) {
        return new ListItem(ListKind.UNORDERED, Math.max(0, level), 0, false, text.getString(net.minecraft.network.chat.Component.STRING_SIZE_LIMIT), text);
    }

    /**
     * 创建有序列表项。
     */
    public static ListItem ordered(int level, int index, String text) {
        return new ListItem(ListKind.ORDERED, Math.max(0, level), Math.max(1, index), false, text);
    }

    /**
     * 创建任务列表项。
     */
    public static ListItem task(int level, boolean checked, String text) {
        return new ListItem(ListKind.TASK, Math.max(0, level), 0, checked, text);
    }

    @Override
    protected int getTextX(CachedItem<ListItem> cachedItem) {
        int x = this.markerWidth(0) + MARKER_GAP;
        for (int level = 1; level <= cachedItem.level(); level++) {
            x += Math.max(INDENT_WIDTH, this.markerWidth(level) + MARKER_GAP);
        }
        return x;
    }

    @Override
    protected void extractDecorationRenderState(MDRenderContext context, CachedItem<ListItem> item, int y, int height, int maxX) {
        this.drawMarker(context.graphics(), item, y, context.layout().color("colors.content_text", 0xFF202020));
    }

    @Override
    protected void extractDecorationRenderState(
        GuiGraphicsExtractor guiGraphics,
        Minecraft minecraft,
        CachedItem<ListItem> cachedItem,
        int y,
        int lineHeight,
        int maxX
    ) {
        this.drawMarker(guiGraphics, cachedItem, y, 0xFF202020);
    }

    private void drawMarker(GuiGraphicsExtractor guiGraphics, CachedItem<ListItem> cachedItem, int y, int color) {
        ListItem item = cachedItem.item();
        int right = this.getTextX(cachedItem) - MARKER_GAP;
        if (item.kind() == ListKind.ORDERED) {
            String text = item.index() + ".";
            GuideFont.get().draw(guiGraphics, text, right - GuideFont.get().width(text), y, color, false);
            return;
        }
        int centerX = right - this.markerWidth(cachedItem.level()) / 2;
        int centerY = y + GuideFont.get().lineHeight / 2;
        ScreenRectangle clip = guiGraphics.peekScissorStack();
        if (clip != null && !clip.intersects(new ScreenRectangle(centerX - 3, centerY - 3, 7, 7).transformMaxBounds(guiGraphics.pose()))) {
            return;
        }
        float cx = centerX + 0.5f;
        float cy = centerY + 0.5f;
        SdfGraphics sdf = SdfGraphics.instance.reset().center(true).smooth(0.25f).color(color);
        if (item.kind() == ListKind.TASK) {
            sdf.box(cx, cy, 6.2f, 6.2f).round(1f).stroke(1.6f).draw(guiGraphics);
            if (item.checked()) {
                sdf.stroke(0f).round(0.5f);
                sdf.segment(cx - 1.7f, cy, cx - 0.5f, cy + 1.2f).draw(guiGraphics);
                sdf.segment(cx - 0.5f, cy + 1.2f, cx + 1.7f, cy - 1.3f).draw(guiGraphics);
            }
        } else {
            float stroke = item.level() % 2 == 0 ? 0f : 1f;
            float side = 3f / (float) Math.sqrt(2) - stroke * 0.5f;
            sdf.box(cx, cy, side, side).rotate(45f).stroke(stroke).draw(guiGraphics);
        }
        sdf.reset();
    }

    private int markerWidth(int level) {
        int digits = this.orderedDigits.getOrDefault(level, 0);
        if (digits == 0) return MIN_MARKER_WIDTH;
        int digitWidth = 0;
        for (char digit = '0'; digit <= '9'; digit++) {
            digitWidth = Math.max(digitWidth, GuideFont.get().width(String.valueOf(digit)));
        }
        return Math.max(MIN_MARKER_WIDTH, digits * digitWidth + GuideFont.get().width("."));
    }

    private static PreparedData prepare(List<ListItem> sourceItems) {
        List<ListItem> items = List.copyOf(sourceItems);
        List<CachedItem<ListItem>> cachedItems = new ArrayList<>(items.size());

        for (ListItem item : items) {
            Style style = Style.EMPTY;
            if (item.kind() == ListKind.TASK && item.checked()) {
                style = style.withStrikethrough(true);
            }
            FormattedText formattedText = item.formattedText() != null
                ? item.formattedText()
                : MDComponent.textFormat(item.text(), style);
            cachedItems.add(new CachedItem<>(item.level(), item, formattedText));
        }

        return new PreparedData(List.copyOf(cachedItems), composeBlockText(cachedItems));
    }

    private record PreparedData(List<CachedItem<ListItem>> cachedItems, FormattedText componentText) {
    }

    /**
     * 列表类型。
     */
    public enum ListKind {
        UNORDERED,
        ORDERED,
        TASK
    }

    /**
     * 单个列表项的数据结构。
     */
    public record ListItem(
        ListKind kind,
        int level,
        int index,
        boolean checked,
        String text,
        @Nullable FormattedText formattedText
    ) {
        public ListItem(ListKind kind, int level, int index, boolean checked, String text) {
            this(kind, level, index, checked, text, null);
        }
    }
}

