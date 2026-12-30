package dev.anvilcraft.resource.ageratum.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import dev.anvilcraft.lib.v2.rendering.preview.gui.StructureGuiPreview;
import dev.anvilcraft.resource.ageratum.Ageratum;
import dev.anvilcraft.resource.ageratum.client.AgeratumClient;
import dev.anvilcraft.resource.ageratum.client.GuideBookmarkStore;
import dev.anvilcraft.resource.ageratum.client.GuideZoomStore;
import dev.anvilcraft.resource.ageratum.client.constants.AgeratumConstants;
import dev.anvilcraft.resource.ageratum.client.feat.github.GitHubDocUri;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.GuideDocumentCache;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.GuideDocumentLoader;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.HeadingAnchor;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.MDDocument;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.MDRenderContext;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.MarkdownParser;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.MDComponent;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.MDHeaderComponent;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.MDInteractiveComponent;
import dev.anvilcraft.resource.ageratum.client.layout.DirectorySide;
import dev.anvilcraft.resource.ageratum.client.layout.GuideLayout;
import dev.anvilcraft.resource.ageratum.client.layout.GuideLayoutManager;
import dev.anvilcraft.resource.ageratum.client.layout.LayoutGeometry;
import dev.anvilcraft.resource.ageratum.client.layout.LayoutMarquee;
import dev.anvilcraft.resource.ageratum.client.layout.LayoutScrollbar;
import dev.anvilcraft.resource.ageratum.client.layout.LayoutTexture;
import dev.anvilcraft.resource.ageratum.client.util.RelativePathResolver;
import dev.anvilcraft.resource.ageratum.network.ShareGuidePayload;
import lombok.Getter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.joml.Matrix3x2fStack;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * 内置文档阅读界面，用于渲染 Markdown 格式的指南文档。
 *
 * <p>界面由一张背景纹理（模拟书页）和可滚动的内容区域组成。
 * 内容通过 {@link MarkdownParser} 解析为 {@link MDComponent} 列表后逐行渲染。</p>
 *
 * <p>可通过客户端命令 {@code /ageratum <namespace> [file]} 打开。</p>
 */
@SuppressWarnings("unused")
public class GuideScreen extends Screen {
    private static final int HIDDEN_POINTER = -100000;
    protected static final Identifier GUIDE_LOCATION = AgeratumConstants.GuideScreenUI.Textures.GUIDE;
    protected static final int GUIDE_IMAGE_SIZE = AgeratumConstants.GuideScreenUI.TextureSizes.GUIDE_IMAGE_SIZE;
    protected static final int GUIDE_IMAGE_WIDTH = AgeratumConstants.GuideScreenUI.TextureSizes.GUIDE_IMAGE_WIDTH;
    protected static final int GUIDE_IMAGE_HEIGHT = AgeratumConstants.GuideScreenUI.TextureSizes.GUIDE_IMAGE_HEIGHT;
    protected static final Identifier LABEL_PRIMARY_LOCATION = AgeratumConstants.GuideScreenUI.Textures.LABEL_PRIMARY;
    protected static final Identifier LABEL_SECONDARY_LOCATION = AgeratumConstants.GuideScreenUI.Textures.LABEL_SECONDARY;
    protected static final int LABEL_IMAGE_SIZE = AgeratumConstants.GuideScreenUI.TextureSizes.LABEL_IMAGE_SIZE;
    protected static final int LABEL_IMAGE_WIDTH = AgeratumConstants.GuideScreenUI.TextureSizes.LABEL_IMAGE_WIDTH;
    protected static final int LABEL_IMAGE_HEIGHT = AgeratumConstants.GuideScreenUI.TextureSizes.LABEL_IMAGE_HEIGHT;
    protected static final Identifier BUTTON_DOWN_LOCATION = AgeratumConstants.GuideScreenUI.Textures.BUTTON_DOWN;
    protected static final Identifier BUTTON_UP_LOCATION = AgeratumConstants.GuideScreenUI.Textures.BUTTON_UP;
    protected static final Identifier BUTTON_CLOSE_LOCATION = AgeratumConstants.GuideScreenUI.Textures.BUTTON_CLOSE;
    protected static final Identifier BUTTON_SHARE_LOCATION = AgeratumConstants.GuideScreenUI.Textures.BUTTON_SHARE;
    protected static final Identifier BUTTON_RETURN_LOCATION = AgeratumConstants.GuideScreenUI.Textures.BUTTON_RETURN;
    protected static final Identifier BUTTON_ADD_LOCATION = AgeratumConstants.GuideScreenUI.Textures.BUTTON_ADD;
    protected static final Identifier LABEL_BOOKMARK_LOCATION = AgeratumConstants.GuideScreenUI.Textures.LABEL_BOOKMARK;
    protected static final int BUTTON_IMAGE_SIZE = AgeratumConstants.GuideScreenUI.TextureSizes.BUTTON_IMAGE_SIZE;
    protected static final int BUTTON_IMAGE_WIDTH = AgeratumConstants.GuideScreenUI.TextureSizes.BUTTON_IMAGE_WIDTH;
    protected static final int BUTTON_IMAGE_HEIGHT = AgeratumConstants.GuideScreenUI.TextureSizes.BUTTON_IMAGE_HEIGHT;
    protected static final int CLOSE_BUTTON_X_OFFSET = AgeratumConstants.GuideScreenUI.Layout.CLOSE_BUTTON_X_OFFSET;
    protected static final int BOOKMARK_HOVER_SHIFT = AgeratumConstants.GuideScreenUI.Layout.BOOKMARK_HOVER_SHIFT;
    protected static final int MIN_HORIZONTAL_MARGIN = AgeratumConstants.GuideScreenUI.Layout.MIN_HORIZONTAL_MARGIN;
    protected static final int MIN_VERTICAL_MARGIN = AgeratumConstants.GuideScreenUI.Layout.MIN_VERTICAL_MARGIN;
    protected static final int MIN_LABEL_ROW_MARGIN = AgeratumConstants.GuideScreenUI.Layout.MIN_LABEL_ROW_MARGIN;
    protected static final int LABEL_LEVEL2_INDENT = AgeratumConstants.GuideScreenUI.Layout.LABEL_LEVEL2_INDENT;
    protected static final int LABEL_HOVER_SHIFT = AgeratumConstants.GuideScreenUI.Layout.LABEL_HOVER_SHIFT;
    protected static final int CONTENT_ROWS_MARGIN = AgeratumConstants.GuideScreenUI.Layout.CONTENT_ROWS_MARGIN;
    protected static final float SCROLL_STEP = AgeratumConstants.GuideScreenUI.Interaction.SCROLL_STEP;
    protected static final long PREVIEW_REFRESH_INTERVAL_MS = AgeratumConstants.GuideScreenUI.Interaction.PREVIEW_REFRESH_INTERVAL_MS;

    /**
     * Markdown 解析器实例。
     */
    protected final MarkdownParser parser;
    /**
     * 当前文档资源位置。
     */
    protected final Identifier documentLocation;

    /**
     * 解析后得到的 Markdown 渲染组件列表，按文档顺序排列。
     */
    protected final List<MDComponent> parsedComponents;
    private List<MDComponentEntry> componentEntries = List.of();
    private boolean pageMounted;
    private boolean unmountingComponents;
    // 资源包文档使用缓存版本，预览文件直接使用 Markdown 源文本。
    private @Nullable Object documentSourceRevision;
    protected final @Nullable Path previewDocumentPath;
    protected long previewDocumentLastModified;
    protected long previewDocumentLastSize;
    protected long nextPreviewRefreshTime;

    // ── 界面布局变量（运行时计算）──────────────────────────────────────────────

    /**
     * 当前背景图像实际显示宽度（屏幕像素，= IMAGE_WIDTH / 2）。
     */
    protected int imageWidth = 0;
    /**
     * 当前背景图像实际显示高度（屏幕像素，= IMAGE_HEIGHT / 2）。
     */
    protected int imageHeight = 0;
    /**
     * 侧边标签实际显示宽度（屏幕像素）。
     */
    protected int labelWidth = LABEL_IMAGE_WIDTH;
    /**
     * 侧边标签实际显示高度（屏幕像素）。
     */
    protected int labelHeight = LABEL_IMAGE_HEIGHT;
    /**
     * 界面左侧在屏幕上的 X 坐标（居中对齐计算结果）。
     */
    protected int leftPos;
    /**
     * 界面顶部在屏幕上的 Y 坐标（居中对齐计算结果）。
     */
    protected int topPos;
    /**
     * 当前内容滚动偏移量（Markdown 坐标系像素，向下为正）。
     */
    protected float contentScroll;
    private final LayoutScrollbar contentScrollbar = new LayoutScrollbar();
    protected final GuideZoomSlider zoomSlider = new GuideZoomSlider();
    private double zoom = GuideScale.clamp(AgeratumClient.CONFIG.scale);
    private double configuredZoom = this.zoom;
    private long zoomSaveAt;
    protected double lastMouseX;
    protected double lastMouseY;
    private final GuideScrollGesture scrollGesture = new GuideScrollGesture();
    private @Nullable MDComponentEntry activeMouseEntry;
    protected int activeMouseButton = -1;
    private @Nullable MDComponentEntry focusedEntry;
    private long focusVersion;
    private @Nullable MDComponentEntry hoveredEntry;
    /**
     * 内容最大可滚动距离（等于内容总高度减去可见高度，最小为 0）。
     */
    protected float maxContentScroll;
    /**
     * 当前标签列表滚动的起始行索引。
     * -- GETTER --
     * 返回当前侧栏滚动的起始行索引。
     */
    @Getter
    protected int labelScrollRows;
    /**
     * 标签列表最大可滚动行数。
     */
    protected int maxLabelScrollRows;
    /**
     * 触控板等高精度滚轮的小数累积，按系统增量折算后取整到行滚动。
     * -- GETTER --
     * 返回当前侧栏滚动的小数累积量。
     */
    @Getter
    protected double labelScrollRemainder;
    /**
     * 已折叠的父标签组索引（对应 labelEntries 中 level==1 条目的索引）。
     */
    protected final Set<Integer> collapsedLabelGroups = new HashSet<>();
    /**
     * 当前可见标签在 labelEntries 中的索引列表（受折叠状态影响）。
     */
    protected List<Integer> visibleLabelIndices = List.of();
    /**
     * 当前标签列表（仅显示到二级）。
     */
    protected List<LabelEntry> labelEntries = List.of();
    /**
     * 全局书签列表（在会话期间跨页面保持）。
     */
    protected static final Map<String, List<GuideBookmarkStore.BookmarkEntry>> BOOKMARKS_BY_NAMESPACE = new HashMap<>();
    /**
     * 书签列表当前滚动行索引。
     */
    protected int bookmarkScrollRows = 0;
    /**
     * 书签列表触控板滚动小数累积。
     */
    protected double bookmarkScrollRemainder = 0.0;
    /**
     * 书签列表最大可滚动行数。
     */
    protected int maxBookmarkScrollRows = 0;
    /**
     * 当前语言代码（用于文档定位回退）。
     */
    protected String currentLanguageCode = GuideDocumentLoader.DEFAULT_LANGUAGE_CODE;
    /**
     * 待定位的锚点（从其他页面链接过来时设置）。
     */
    protected @Nullable String pendingAnchor;
    protected @Nullable String theNearestAnchor;
    protected List<Identifier> breadCrumbs;
    @Getter
    protected double scale = 1.0f;
    private final StructureGuiPreview structureGuiPreview = new StructureGuiPreview(() -> AgeratumClient.CONFIG.reducedMotion);

    public StructureGuiPreview structureGuiPreview() { return this.structureGuiPreview; }

    protected double scaleCountDown = 1.0f;
    protected final boolean preview;
    protected MDDocument document;
    protected GuideLayout layout = GuideLayoutManager.defaults();
    protected LayoutGeometry layoutGeometry;
    protected GuidePanelView panelView;
    private long layoutGeneration = -1;
    private long documentGeneration = -1;
    private final LayoutMarquee marquee = new LayoutMarquee();
    private boolean darkMode = AgeratumClient.CONFIG.darkMode;
    private double appliedZoom = Double.NaN;
    private DirectorySide appliedDirectorySide;
    private GuideFont appliedFont;

    public GuideLayout getLayout() { return this.layout; }
    private int rowsMargin() { return this.layout.integer("content.rows_margin", CONTENT_ROWS_MARGIN); }

    private void resolveLayout() {
        this.layoutGeometry = null;
        this.appliedDirectorySide = AgeratumClient.CONFIG.directorySide;
        this.layout = GuideLayoutManager.forDocument(this.document, this.minecraft.getResourceManager(), this.darkMode)
            .withDirectorySide(this.appliedDirectorySide);
        this.layoutGeneration = GuideLayoutManager.generation();
        this.panelView = this.layout.bookTabs() ? null : new GuidePanelView(this);
    }

    void calculateLayoutGeometry() {
        this.layoutGeometry = this.panelView == null ? null
            : LayoutGeometry.compute(this.layout, this.imageWidth, this.imageHeight, this.panelView::naturalHeight);
        var page = this.layoutGeometry == null ? new LayoutGeometry.Rect(0, 0, this.imageWidth, this.imageHeight)
            : this.layoutGeometry.contentBackground();
        // The centered book stretches its 16-pixel roll with the page. Nine-sliced layouts keep the top border fixed.
        LayoutTexture background = this.backgroundTexture();
        double rim = background.top() > 0 ? background.top() : 16.0 * page.height() / GUIDE_IMAGE_HEIGHT;
        int paddingTop = this.getContentStartY() - page.y();
        double headerHeight = paddingTop > 0 ? Math.min(rim, paddingTop) : rim;
        double headerTop = this.topPos + page.y();
        // A custom page can run text right to its edge. Use the space above it when available.
        if (paddingTop == 0 && headerTop >= rim) headerTop -= rim;
        int left = (int) Math.round((this.leftPos + page.x() + Math.min(background.left(), page.width() / 4)) / this.scale);
        int top = (int) Math.round(headerTop / this.scale);
        int right = (int) Math.round((this.leftPos + page.right() - Math.min(background.right(), page.width() / 4)) / this.scale);
        int bottom = (int) Math.round((headerTop + headerHeight) / this.scale);
        this.zoomSlider.update(new LayoutGeometry.Rect(left, top, right - left, bottom - top), this.zoom);
    }


    /**
     * 使用预解析组件创建界面，避免重复解析 Markdown 文本。
     *
     * @param documentLocation 文档资源位置，用于构造界面标题
     * @param document         预解析后的文档
     * @param preview          是否为预览
     */
    public GuideScreen(Identifier documentLocation, MDDocument document, List<Identifier> breadCrumbs, boolean preview) {
        super(Component.literal("Guide - " + documentLocation));
        this.documentLocation = documentLocation;
        this.zoom = GuideZoomStore.instance().get(documentLocation.getNamespace(), this.configuredZoom);
        this.parser = new MarkdownParser();
        this.document = document;
        this.parsedComponents = new ArrayList<>(document.components());
        this.documentSourceRevision = GuideDocumentCache.getSourceRevision(documentLocation, document).orElse(null);
        this.documentGeneration = GuideDocumentCache.generation();
        this.breadCrumbs = breadCrumbs;
        if (AgeratumClient.isPreviewLocation(documentLocation)) {
            this.previewDocumentPath = AgeratumClient.resolvePreviewDocumentPath(documentLocation);
            this.recordPreviewDocumentFingerprint();
            if (this.previewDocumentPath != null) {
                try {
                    this.documentSourceRevision = Files.readString(this.previewDocumentPath, StandardCharsets.UTF_8);
                } catch (IOException ignored) {
                    // Markdown 预览文件可能在解析后被删除。
                }
            }
        } else {
            this.previewDocumentPath = null;
            this.previewDocumentLastModified = -1L;
            this.previewDocumentLastSize = -1L;
        }
        this.nextPreviewRefreshTime = 0L;
        this.preview = preview;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.zoomSaveAt != 0 && Util.getMillis() >= this.zoomSaveAt) {
            GuideZoomStore.instance().flush();
            this.zoomSaveAt = 0;
        }
        if (!this.pageMounted) {
            return;
        }
        boolean reloaded = this.documentGeneration != GuideDocumentCache.generation();
        boolean replaced = reloaded && this.refreshDocumentOnResourceReload();
        if (!this.pageMounted) {
            return;
        }
        if (replaced) {
            this.init();
        } else if (this.layoutGeneration != GuideLayoutManager.generation() || reloaded
            || this.configuredZoom != GuideScale.clamp(AgeratumClient.CONFIG.scale) || this.appliedFont != GuideFont.get()
            || this.appliedDirectorySide != AgeratumClient.CONFIG.directorySide
            || this.darkMode != AgeratumClient.CONFIG.darkMode) {
            this.reflowPreferences();
        }
        if (!this.pageMounted) {
            return;
        }
        this.tryRefreshPreviewDocument();
        for (MDComponentEntry entry : this.componentEntries) {
            if (entry.attached && entry.interactive != null) {
                entry.interactive.tick();
            }
        }
    }

    /// 资源重载时更新文档。
    ///
    /// @return 需要重新挂载组件时返回 `true`
    private boolean refreshDocumentOnResourceReload() {
        this.documentGeneration = GuideDocumentCache.generation();
        if (this.previewDocumentPath != null) {
            return this.refreshPreviewDocument(true);
        }
        MDDocument updated = GuideDocumentCache.getParsedDocument(this.documentLocation).orElse(this.document);
        if (updated == this.document) {
            return false;
        }
        Object revision = GuideDocumentCache.getSourceRevision(this.documentLocation, updated).orElse(null);
        return this.applyReloadedDocument(updated, revision);
    }

    private boolean applyReloadedDocument(MDDocument updated, @Nullable Object revision) {
        boolean reuse = revision != null && revision.equals(this.documentSourceRevision)
            && this.componentEntries.size() == updated.components().size();
        for (int i = 0; reuse && i < this.componentEntries.size(); i++) {
            MDComponent previous = this.componentEntries.get(i).component;
            MDComponent next = updated.components().get(i);
            reuse = previous.getClass() == next.getClass()
                && Objects.equals(previous.interactiveContentRevision(), next.interactiveContentRevision());
        }
        this.documentSourceRevision = revision;
        if (!reuse) {
            this.replaceDocument(updated);
        } else {
            // 普通组件将被新解析的对象替换，只有保留的交互实例能继续接收拖动和释放事件。
            this.cancelLegacyMouseCapture();
            this.scrollGesture.reset();
            this.document = updated;
            this.parsedComponents.clear();
            this.parsedComponents.addAll(updated.components());
            for (int i = 0; i < this.componentEntries.size(); i++) {
                this.componentEntries.get(i).component = this.parsedComponents.get(i);
            }
        }
        return !reuse;
    }

    private void replaceDocument(MDDocument updated) {
        this.unmountComponents();
        this.document = updated;
        this.parsedComponents.clear();
        this.parsedComponents.addAll(updated.components());
    }

    /** Keep the same reading component and folding state when a decimal zoom/font preference changes. */
    private void reflowPreferences() {
        int index = 0;
        int top = 0;
        while (index < this.componentEntries.size()) {
            MDComponentEntry entry = this.componentEntries.get(index);
            top = entry.top;
            if (top + (float) entry.height + this.rowsMargin() > this.contentScroll) {
                break;
            }
            top += entry.height + this.rowsMargin();
            index++;
        }
        float within = this.contentScroll - top;
        Set<Integer> folded = Set.copyOf(this.collapsedLabelGroups);
        int labelRow = this.labelScrollRows;
        int bookmarkRow = this.bookmarkScrollRows;
        this.init();
        if (!this.pageMounted) {
            return;
        }
        this.collapsedLabelGroups.clear();
        this.collapsedLabelGroups.addAll(folded);
        this.rebuildVisibleLabelIndices();
        this.calculateLayoutGeometry();
        this.updateScrollBounds();
        if (!this.pageMounted) {
            return;
        }
        this.maxLabelScrollRows = Math.max(0, this.visibleLabelIndices.size() - this.getLabelVisibleRows());
        this.labelScrollRows = Math.clamp(labelRow, 0, this.maxLabelScrollRows);
        this.bookmarkScrollRows = Math.clamp(bookmarkRow, 0, this.maxBookmarkScrollRows);
        if (index < this.componentEntries.size()) {
            MDComponentEntry entry = this.componentEntries.get(index);
            top = entry.top;
            within = Math.min(within, entry.height);
        } else {
            top = this.totalContentHeight();
        }
        this.contentScroll = Math.clamp(top + within, 0, this.maxContentScroll);
        this.cancelLegacyMouseCapture();
    }

    private void cancelLegacyMouseCapture() {
        if (this.activeMouseEntry != null && this.activeMouseEntry.interactive == null) {
            this.cancelMouseCapture();
        }
    }

    private void tryRefreshPreviewDocument() {
        if (!AgeratumClient.CONFIG.enablePreview || this.previewDocumentPath == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now < this.nextPreviewRefreshTime) {
            return;
        }
        this.nextPreviewRefreshTime = now + PREVIEW_REFRESH_INTERVAL_MS;
        if (!Files.isRegularFile(this.previewDocumentPath)) {
            return;
        }

        long currentModified;
        long currentSize;
        try {
            currentModified = Files.getLastModifiedTime(this.previewDocumentPath).toMillis();
            currentSize = Files.size(this.previewDocumentPath);
        } catch (Exception ignored) {
            return;
        }

        if (currentModified == this.previewDocumentLastModified && currentSize == this.previewDocumentLastSize) {
            return;
        }
        float previousScroll = this.contentScroll;
        if (!this.refreshPreviewDocument(false) || !this.pageMounted) {
            return;
        }
        this.init();
        if (this.pageMounted) {
            this.contentScroll = Math.clamp(previousScroll, 0.0f, this.maxContentScroll);
        }
    }

    private boolean refreshPreviewDocument(boolean resourcesReloaded) {
        if (this.previewDocumentPath == null) {
            return false;
        }
        String markdown;
        try {
            markdown = Files.readString(this.previewDocumentPath, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            return false;
        }
        // 即使预览文件未变，组件引用的外部资源也可能变化。
        if (!resourcesReloaded && markdown.equals(this.documentSourceRevision)) {
            this.recordPreviewDocumentFingerprint();
            return false;
        }

        MDDocument updated = this.parser.parseDocument(this.documentLocation, markdown);
        this.recordPreviewDocumentFingerprint();
        return this.applyReloadedDocument(updated, markdown);
    }

    private void recordPreviewDocumentFingerprint() {
        if (this.previewDocumentPath == null || !Files.isRegularFile(this.previewDocumentPath)) {
            this.previewDocumentLastModified = -1L;
            this.previewDocumentLastSize = -1L;
            return;
        }
        try {
            this.previewDocumentLastModified = Files.getLastModifiedTime(this.previewDocumentPath).toMillis();
            this.previewDocumentLastSize = Files.size(this.previewDocumentPath);
        } catch (Exception ignored) {
            this.previewDocumentLastModified = -1L;
            this.previewDocumentLastSize = -1L;
        }
    }

    /**
     * 设置新打开页面的侧栏滚动状态，用于跨页面保留浏览位置。
     */
    public void setLabelScrollState(int labelScrollRows, double labelScrollRemainder) {
        this.labelScrollRows = Math.max(0, labelScrollRows);
        this.labelScrollRemainder = labelScrollRemainder;
    }

    /**
     * 界面初始化（每次打开或窗口大小改变时调用）。
     *
     * <p>重新计算 {@link #leftPos} 与 {@link #topPos} 使界面居中，
     * 同时将滚动量约束在合法范围内。</p>
     */
    @Override
    protected void init() {
        // 窗口调整可能先于资源重载后的首次 tick，卸载回调也可能同步切换界面。
        if (this.documentGeneration != GuideDocumentCache.generation()) {
            boolean wasMounted = this.pageMounted;
            this.refreshDocumentOnResourceReload();
            if (wasMounted && !this.pageMounted) {
                return;
            }
        }
        this.contentScrollbar.cancel();
        this.darkMode = AgeratumClient.CONFIG.darkMode;
        this.resolveLayout();
        Window window = this.minecraft.getWindow();
        double configured = GuideScale.clamp(AgeratumClient.CONFIG.scale);
        if (this.configuredZoom != configured) {
            this.configuredZoom = configured;
            this.zoom = GuideZoomStore.instance().get(this.documentLocation.getNamespace(), configured);
        }
        this.appliedZoom = this.zoom;
        this.appliedFont = GuideFont.get();
        double calculateScale = GuideScale.physicalScale(window.getWidth(), window.getHeight(), window.calculateScale(1, true), this.zoom);
        this.width = GuideScale.logicalSize(window.getWidth(), calculateScale);
        this.height = GuideScale.logicalSize(window.getHeight(), calculateScale);
        this.scale = window.getGuiScale() / calculateScale;
        this.scaleCountDown = 1.0d / this.scale;
        if (this.panelView == null) {
            int rightMargin = this.pageWidth() - this.getRightButtonBound() - this.imageWidth;
            // Wide book tabs must not consume the entire reading area at high zoom.
            if (this.width < this.getLabelLeftBound() + rightMargin + 64) this.panelView = new GuidePanelView(this);
        }

        int maxBgWidth = Math.max(1, this.pageWidth() - 2 * this.layout.integer("screen.min_margin.horizontal", MIN_HORIZONTAL_MARGIN));
        if (this.panelView == null) {
            int rightMargin = this.pageWidth() - this.getRightButtonBound() - this.imageWidth;
            maxBgWidth = Math.min(maxBgWidth, Math.max(1, this.pageWidth() - this.getLabelLeftBound() - rightMargin));
        }
        int maxBgHeight = Math.max(1, this.height - 2 * this.layout.integer("screen.min_margin.vertical", MIN_VERTICAL_MARGIN));

        // 先尽可能放大背景，再通过 leftPos 约束保证侧栏与按钮可见。
        float imageRatio = (float) GUIDE_IMAGE_WIDTH / GUIDE_IMAGE_HEIGHT;
        float usableRatio = (float) maxBgWidth / maxBgHeight;
        if (usableRatio > imageRatio) {
            this.imageHeight = maxBgHeight;
            this.imageWidth = Math.round(this.imageHeight * imageRatio);
        } else {
            this.imageWidth = maxBgWidth;
            this.imageHeight = Math.round(this.imageWidth / imageRatio);
        }
        this.imageWidth = Math.clamp(this.imageWidth, 1, maxBgWidth);
        this.imageHeight = Math.clamp(this.imageHeight, 1, maxBgHeight);

        int centeredLeftPos = (this.pageWidth() - this.imageWidth) / 2;
        int minLeftPos = this.getLabelLeftBound();
        int maxLeftPos = this.getRightButtonBound();
        int clampMin = Math.min(minLeftPos, maxLeftPos);
        int clampMax = Math.max(minLeftPos, maxLeftPos);
        this.leftPos = Math.clamp(centeredLeftPos, clampMin, clampMax);

        int minTopPos = this.layout.integer("screen.min_margin.vertical", MIN_VERTICAL_MARGIN);
        int maxTopPos = this.height - minTopPos - this.imageHeight;
        int centeredTopPos = (this.height - this.imageHeight) / 2;
        this.topPos = Math.clamp(centeredTopPos, Math.min(minTopPos, maxTopPos), Math.max(minTopPos, maxTopPos));
        if (this.layout.string("screen.mode", "centered").equals("fullscreen")) {
            this.leftPos = Math.min(this.pageWidth() - 1, this.layout.integer("screen.padding.left", 0));
            this.topPos = Math.min(this.height - 1, this.layout.integer("screen.padding.top", 0));
            this.imageWidth = Math.max(1, this.pageWidth() - this.leftPos - this.layout.integer("screen.padding.right", 0));
            this.imageHeight = Math.max(1, this.height - this.topPos - this.layout.integer("screen.padding.bottom", 0));
        }
        this.calculateLayoutGeometry();
        this.currentLanguageCode = this.getClientLanguageCode(this.minecraft);
        this.rebuildLabelEntries(this.minecraft.getResourceManager());
        String collapse = this.layout.string("tree.collapse_mode", "auto");
        if (collapse.equals("expanded")) { this.collapsedLabelGroups.clear(); this.rebuildVisibleLabelIndices(); }
        if (collapse.equals("collapsed")) this.collapseAllLabelGroups();
        this.calculateLayoutGeometry();
        this.pageMounted = true;
        this.componentEntries.forEach(MDComponentEntry::invalidateLayout);
        this.updateScrollBounds();
        if (!this.pageMounted) {
            return;
        }
        this.tryScrollToPendingAnchor();
        this.ensureBookmarksLoaded();
        // 防止窗口缩小后滚动量超出边界
        this.contentScroll = Math.clamp(this.contentScroll, 0.0f, this.maxContentScroll);
        this.labelScrollRows = Math.clamp(this.labelScrollRows, 0, this.maxLabelScrollRows);
        this.refreshBookmarkScrollState();
    }

    /** Compatibility helper for integrations that require an integer scale. The reader uses the continuous value. */
    @Deprecated
    public static int calculateScale(Window window, int guiScale, boolean forceUnicode) {
        return Math.max(1, (int) Math.round(calculateContinuousScale(window, guiScale, forceUnicode)));
    }

    public static double calculateContinuousScale(Window window, int guiScale, boolean forceUnicode) {
        return GuideScale.physicalScale(window.getWidth(), window.getHeight(), window.calculateScale(guiScale, forceUnicode), AgeratumClient.CONFIG.scale);
    }

    private int getLabelLeftBound() {
        return -(this.getLabelBaseX() - LABEL_HOVER_SHIFT);
    }

    private int getRightButtonBound() {
        if (!this.isBookmarkEnabled()) {
            int buttonRenderWidth = Math.max(1, Math.round(BUTTON_IMAGE_WIDTH * this.getLabelImageScale()));
            return this.pageWidth() - (this.imageWidth + CLOSE_BUTTON_X_OFFSET + buttonRenderWidth);
        }
        int bookmarkRenderWidth = Math.max(
            1,
            Math.round((this.labelWidth / 2.0f + this.labelWidth + BOOKMARK_HOVER_SHIFT) * this.getLabelImageScale())
        );
        return this.pageWidth() - (this.imageWidth + bookmarkRenderWidth - this.labelWidth);
    }

    private int pageWidth() {
        return this.width;
    }

    public double getZoom() { return this.zoom; }

    @Override
    public void resize(int width, int height) {
        this.zoomSlider.cancel();
        super.resize(width, height);
    }

    void toggleDarkMode() {
        AgeratumClient.CONFIG.setDarkMode(!AgeratumClient.CONFIG.darkMode);
        this.reflowPreferences();
    }

    private void applyZoom(double value) {
        double next = GuideScale.clamp(value);
        if (next == this.zoom) return;
        GuideZoomStore.instance().set(this.documentLocation.getNamespace(), next);
        this.zoomSaveAt = Util.getMillis() + 300;
        this.zoom = next;
        this.reflowPreferences();
    }

    private void resetZoom() {
        this.zoomSlider.cancel();
        this.zoomSlider.show();
        GuideZoomStore.instance().reset(this.documentLocation.getNamespace());
        GuideZoomStore.instance().flush();
        this.zoomSaveAt = 0;
        this.zoom = GuideScale.clamp(AgeratumClient.CONFIG.scale);
        this.reflowPreferences();
    }

    /**
     * 每帧渲染回调，依次绘制：透明背景遮罩、侧边标签、背景纹理、内容区域。
     *
     * @param guiGraphics 当帧 GUI 绘制上下文
     * @param mouseX      鼠标 X 坐标（屏幕像素）
     * @param mouseY      鼠标 Y 坐标（屏幕像素）
     * @param partialTick 当前帧的插值因子（0-1）
     */
    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics) {
        this.extractRenderState(guiGraphics, guiGraphics.mouseX(), guiGraphics.mouseY(), guiGraphics.partialTicks());
    }

    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.structureGuiPreview.beginFrame();
        boolean previewHovered = this.structureGuiPreview.contains(mouseX, mouseY);
        if (previewHovered) {
            mouseX = HIDDEN_POINTER;
            mouseY = HIDDEN_POINTER;
        }
        int zoomMouseX = mouseX, zoomMouseY = mouseY;
        boolean sliderCapturesMouse = this.zoomSlider.contains(mouseX, mouseY) || this.zoomSlider.dragging();
        if (sliderCapturesMouse) {
            mouseX = HIDDEN_POINTER;
            mouseY = HIDDEN_POINTER;
        }
        final int effectiveMouseX = mouseX;
        final int effectiveMouseY = mouseY;
        Runnable drawBook = () -> this.extractBookRenderState(guiGraphics, effectiveMouseX, effectiveMouseY, partialTick);
        if (previewHovered || sliderCapturesMouse) {
            guiGraphics.extractWithoutMouse(drawBook);
        } else {
            drawBook.run();
        }
        guiGraphics.nextStratum();
        this.zoomSlider.render(guiGraphics, this.layout, zoomMouseX, zoomMouseY);
        this.structureGuiPreview.render(guiGraphics);
    }

    private void extractBookRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        Matrix3x2fStack pose = guiGraphics.pose();
        pose.pushMatrix();
        pose.scale((float) this.scaleCountDown, (float) this.scaleCountDown);
        double logicalMouseX = mouseX * this.scale;
        double logicalMouseY = mouseY * this.scale;
        mouseX = (int) Math.round(logicalMouseX);
        mouseY = (int) Math.round(logicalMouseY);
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;

        // 绘制半透明背景遮罩
        this.extractTransparentBackground(guiGraphics);
        int i = this.leftPos;
        int j = this.topPos;
        pose.pushMatrix();
        // 将坐标系移动到界面左上角，方便后续使用相对坐标
        pose.translate(i, j);
        if (this.panelView == null) {
            this.extractLabelRenderState(guiGraphics, partialTick, mouseX - i, mouseY - j);
            this.extractBookmarksRenderState(guiGraphics, partialTick, mouseX - i, mouseY - j);
        } else this.panelView.render(guiGraphics, mouseX - i, mouseY - j);
        this.extractBackgroundRenderState(guiGraphics, partialTick, mouseX - i, mouseY - j);
        this.extractContentRenderState(guiGraphics, logicalMouseX - i, logicalMouseY - j);
        this.extractScrollbarRenderState(guiGraphics, mouseX - i, mouseY - j);
        pose.popMatrix();

        // 显示悬停提示信息
        if (this.mouseInContentRange(mouseX, mouseY) && !this.contentScrollbar.contains(mouseX - i, mouseY - j)
            && !this.contentScrollbar.dragging()) {
            this.extractHoverTooltipRenderState(guiGraphics, mouseX, mouseY);
        }
        // 渲染侧边标签 tooltip
        if (this.panelView == null) this.extractLabelTooltipRenderState(guiGraphics, mouseX - i, mouseY - j);
        pose.popMatrix();
    }

    @Override
    public void extractTransparentBackground(GuiGraphicsExtractor guiGraphics) {
        guiGraphics.fillGradient(
            0,
            0,
            this.width + AgeratumConstants.GuideScreenUI.Positions.BACKGROUND_EXTRA_PADDING,
            this.height + AgeratumConstants.GuideScreenUI.Positions.BACKGROUND_EXTRA_PADDING,
            this.layout.color("colors.background_gradient_start", AgeratumConstants.GuideScreenUI.Colors.BACKGROUND_GRADIENT_1),
            this.layout.color("colors.background_gradient_end", AgeratumConstants.GuideScreenUI.Colors.BACKGROUND_GRADIENT_2)
        );
    }

    /// 优先将滚轮输入交给指针下的交互组件，再处理 Ctrl 缩放和页面滚动。
    ///
    /// @param mouseX 指针在 Minecraft GUI 中的横坐标
    /// @param mouseY 指针在 Minecraft GUI 中的纵坐标
    /// @param scrollX 水平滚动量
    /// @param scrollY 垂直滚动量
    /// @return 事件已被消费时返回 `true`
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return this.mouseScrolled(mouseX, mouseY, scrollX, scrollY, hasControlDown(), hasShiftDown());
    }

    /// 将滚轮输入交给当前手势的接收者，或按指针位置和修饰键选择新的接收者。
    ///
    /// @param mouseX 指针在 Minecraft GUI 中的横坐标
    /// @param mouseY 指针在 Minecraft GUI 中的纵坐标
    /// @param scrollX 水平滚动量
    /// @param scrollY 垂直滚动量
    /// @param control 是否按下缩放修饰键
    /// @param shift 是否按下加速修饰键
    /// @return 事件已被处理或处理期间已切换界面时返回 `true`
    protected boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY, boolean control, boolean shift) {
        GuideScrollGesture.ScrollInput input = new GuideScrollGesture.ScrollInput(mouseX, mouseY, scrollX, scrollY);
        if (input.isEmpty()) {
            return false;
        }
        this.updateScrollBounds();
        if (!this.pageMounted) {
            return true;
        }
        long now = System.nanoTime();
        if (this.scrollGesture.continueScroll(input, now)) {
            return true;
        }
        if (this.structureGuiPreview.contains(mouseX, mouseY)) {
            return this.scrollGesture.begin(input, now, event -> true);
        }
        boolean onOverlay = this.zoomSlider.contains(mouseX, mouseY) || this.zoomSlider.dragging();
        double contentX = mouseX * this.scale, contentY = mouseY * this.scale;
        if (!onOverlay && this.mouseInContentRange(contentX, contentY)
            && !this.contentScrollbar.contains(contentX - this.leftPos, contentY - this.topPos)
            && !this.contentScrollbar.dragging()) {
            ComponentMouseHit hit = this.getComponentHitAtContentPosition(contentX, contentY);
            if (hit != null) {
                MDComponentEntry entry = hit.entry();
                MDInteractiveComponent interactive = entry.interactive;
                if (interactive != null) {
                    if (this.scrollGesture.begin(input, now, event -> {
                        ComponentMouseHit current = this.getComponentMousePosition(
                            entry, event.mouseX() * this.scale, event.mouseY() * this.scale);
                        return entry.attached && interactive.mouseScrolled(
                            current.mouseX(), current.mouseY(), event.scrollX(), event.scrollY());
                    }) || !entry.attached) {
                        return true;
                    }
                } else if (this.scrollGesture.beginVertical(input, now,
                    entry.component.scrollHandler(this.minecraft, hit.mouseX(), hit.mouseY(), this.getContentWidth())) || !entry.attached) {
                    return true;
                }
            }
        }
        if (scrollY == 0) {
            return super.mouseScrolled(contentX, contentY, scrollX, scrollY);
        }
        if (control) {
            return this.scrollGesture.beginVertical(input, now, delta -> {
                this.zoomSlider.show();
                this.applyZoom(GuideScale.scroll(this.zoom, delta, shift));
                return true;
            });
        }
        if (onOverlay) {
            return this.scrollGesture.beginVertical(input, now, delta -> true);
        }
        // 卷轴覆盖了标签装饰的部分，输入优先级必须与绘制顺序一致。
        if (this.mouseInPageRange(contentX, contentY)) {
            return this.scrollGesture.beginVertical(input, now, delta -> {
                this.scrollBy((float) (-delta * this.layout.number("interaction.scroll_step", SCROLL_STEP)));
                return true;
            });
        }
        if (this.mouseInLabelRange(contentX, contentY)) {
            double acceleration = shift || hasAltDown() ? 3 : 1;
            return this.scrollGesture.beginVertical(input, now, delta -> {
                int rows = this.consumeLabelScrollRows(delta * acceleration);
                if (rows != 0) this.scrollLabelsBy(rows);
                return true;
            });
        }
        if (this.mouseInBookmarkRange(contentX, contentY)) {
            return this.scrollGesture.beginVertical(input, now, delta -> {
                this.bookmarkScrollRemainder -= delta;
                int rows = (int) Math.copySign(Math.floor(Math.abs(this.bookmarkScrollRemainder) + 0.5d), this.bookmarkScrollRemainder);
                if (rows != 0) {
                    this.bookmarkScrollRemainder -= rows;
                    this.bookmarkScrollRows = Math.clamp(this.bookmarkScrollRows + rows, 0, this.maxBookmarkScrollRows);
                }
                return true;
            });
        }
        return super.mouseScrolled(contentX, contentY, scrollX, scrollY);
    }


    /**
     * 处理鼠标点击事件，响应 click 事件的 ClickEvent。
     *
     * @param event       鼠标点击事件对象，包含坐标、按钮等信息
     * @param doubleClick 是否双击
     * @return 若已消费该事件返回 {@code true}，否则返回 {@code false}
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.structureGuiPreview.mouseClicked(event.x(), event.y(), previewButton(event))) {
            this.cancelMouseCapture();
            return true;
        }
        if (this.zoomSlider.contains(event.x(), event.y())) {
            if (event.isLeftMouse() && this.zoomSlider.resetContains(event.x(), event.y())) {
                this.resetZoom();
            } else if (event.isLeftMouse() && this.zoomSlider.press(event.x(), event.y())) {
                this.cancelMouseCapture();
                this.contentScrollbar.cancel();
                this.applyZoom(this.zoomSlider.zoom());
            }
            return true;
        }
        if (this.zoomSlider.dismiss(event.hasControlDownWithQuirk())) {
            this.setComponentFocus(null);
            return true;
        }
        double mouseX = event.x() * this.scale;
        double mouseY = event.y() * this.scale;
        int button = event.button();
        this.updateScrollBounds();
        if (!this.pageMounted) {
            return true;
        }
        if (button == InputConstants.MOUSE_BUTTON_LEFT && this.contentScrollbar.press(mouseX - this.leftPos, mouseY - this.topPos)) {
            this.cancelMouseCapture();
            this.contentScroll = (float) this.contentScrollbar.position();
            return true;
        }
        if (this.panelView != null && this.panelView.click(mouseX - this.leftPos, mouseY - this.topPos, button, event.hasControlDownWithQuirk())) return true;
        if (this.panelView == null && button == InputConstants.MOUSE_BUTTON_LEFT && this.tryHandleSidebarButtonClick(mouseX, mouseY)) {
            return true;
        }
        if (this.panelView == null && button == InputConstants.MOUSE_BUTTON_LEFT && this.mouseInLabelRange(mouseX, mouseY)) {
            if (this.tryOpenLabelAt(mouseX, mouseY)) {
                return true;
            }
        }
        if (this.panelView == null && button == InputConstants.MOUSE_BUTTON_LEFT && this.mouseInBookmarkRange(mouseX, mouseY)) {
            if (this.tryOpenBookmarkAt(mouseX, mouseY)) {
                return true;
            }
        }
        if (this.panelView == null && button == InputConstants.MOUSE_BUTTON_RIGHT && event.hasControlDownWithQuirk() && this.mouseInBookmarkRange(mouseX, mouseY)) {
            if (this.tryRemoveBookmarkAt(mouseX, mouseY)) {
                return true;
            }
        }
        if (!this.mouseInContentRange(mouseX, mouseY)) {
            this.setComponentFocus(null);
            return super.mouseClicked(new MouseButtonEvent(mouseX, mouseY, event.buttonInfo()), doubleClick);
        }

        ComponentMouseHit hit = this.getComponentHitAtContentPosition(mouseX, mouseY);
        if (hit != null) {
            MDComponentEntry entry = hit.entry();
            MDInteractiveComponent interactive = entry.interactive;
            long beforeFocus = this.focusVersion;
            boolean consumed = interactive == null
                ? entry.component.mouseClicked(this.minecraft, hit.mouseX(), hit.mouseY(), button, this.getContentWidth())
                : interactive.mouseClicked(hit.localEvent(event), doubleClick);
            if (!entry.attached) {
                return true;
            }
            if (this.focusVersion == beforeFocus) {
                boolean takeFocus = consumed && interactive != null && interactive.shouldTakeFocusAfterInteraction();
                this.setComponentFocus(takeFocus ? entry : null);
            }
            if (!entry.attached) {
                return true;
            }
            if (consumed) {
                if (this.activeMouseEntry != entry || this.activeMouseButton != button) {
                    this.cancelMouseCapture();
                }
                if (entry.attached) {
                    this.activeMouseEntry = entry;
                    this.activeMouseButton = button;
                }
                return true;
            }
        } else {
            this.setComponentFocus(null);
        }

        // 左键点击时尝试触发 ClickEvent
        if (button == InputConstants.MOUSE_BUTTON_LEFT) {
            Style style = this.getStyleAtContentPosition(mouseX, mouseY);
            if (style != null) {
                ClickEvent clickEvent = style.getClickEvent();
                if (clickEvent instanceof ClickEvent.OpenUrl link && this.tryOpenLinkedGuide(link.uri().toString())) {
                    return true;
                }
                /* TODO
                if (clickEvent != null && this.handleComponentClicked(style)) {
                    return true;
                }
                */
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        MDComponentEntry captured = this.activeMouseEntry;
        if (captured != null && captured.interactive != null && event.button() == this.activeMouseButton) {
            this.updateScrollBounds();
            if (!captured.attached || this.activeMouseEntry != captured) {
                return true;
            }
            ComponentMouseHit hit = this.getComponentMousePosition(captured, event.x() * this.scale, event.y() * this.scale);
            captured.interactive.mouseDragged(hit.localEvent(event), dragX * this.scale, dragY * this.scale);
            return true;
        }
        if (this.structureGuiPreview.mouseDragged(event.x(), event.y(), previewButton(event))) return true;
        if (this.zoomSlider.dragging()) {
            if (event.isLeftMouse()) this.applyZoom(this.zoomSlider.drag(event.x()));
            return true;
        }
        double mouseX = event.x() * this.scale;
        double mouseY = event.y() * this.scale;
        int button = event.button();
        dragX = dragX * this.scale;
        dragY = dragY * this.scale;
        if (button == InputConstants.MOUSE_BUTTON_LEFT && this.contentScrollbar.dragging()) {
            this.contentScroll = (float) this.contentScrollbar.drag(mouseY - this.topPos);
            return true;
        }
        if (captured != null && captured.interactive == null && button == this.activeMouseButton) {
            this.updateScrollBounds();
            if (!captured.attached || this.activeMouseEntry != captured) {
                return true;
            }
            ComponentMouseHit hit = this.getComponentMousePosition(captured, mouseX, mouseY);
            if (captured.component.mouseDragged(
                this.minecraft,
                hit.mouseX(),
                hit.mouseY(),
                button,
                dragX,
                dragY,
                this.getContentWidth()
            )) {
                return true;
            }
        }
        return super.mouseDragged(new MouseButtonEvent(mouseX, mouseY, event.buttonInfo()), dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        MDComponentEntry captured = this.activeMouseEntry;
        if (captured != null && captured.interactive != null && event.button() == this.activeMouseButton) {
            this.updateScrollBounds();
            if (!captured.attached || this.activeMouseEntry != captured) {
                return true;
            }
            ComponentMouseHit hit = this.getComponentMousePosition(captured, event.x() * this.scale, event.y() * this.scale);
            this.activeMouseEntry = null;
            this.activeMouseButton = -1;
            captured.interactive.mouseReleased(hit.localEvent(event));
            return true;
        }
        if (this.structureGuiPreview.mouseReleased(previewButton(event))) return true;
        if (this.zoomSlider.dragging()) {
            if (event.isLeftMouse()) {
                this.applyZoom(this.zoomSlider.drag(event.x()));
                this.zoomSlider.cancel();
                GuideZoomStore.instance().flush();
            }
            return true;
        }
        double mouseX = event.x() * this.scale;
        double mouseY = event.y() * this.scale;
        int button = event.button();
        if (button == InputConstants.MOUSE_BUTTON_LEFT && this.contentScrollbar.dragging()) {
            this.contentScroll = (float) this.contentScrollbar.drag(mouseY - this.topPos);
            this.contentScrollbar.cancel();
            return true;
        }
        if (captured != null && captured.interactive == null) {
            this.updateScrollBounds();
            if (!captured.attached || this.activeMouseEntry != captured) {
                return true;
            }
            ComponentMouseHit hit = this.getComponentMousePosition(captured, mouseX, mouseY);
            if (button == this.activeMouseButton) {
                this.activeMouseEntry = null;
                this.activeMouseButton = -1;
            }
            boolean consumed = captured.component.mouseReleased(
                this.minecraft,
                hit.mouseX(),
                hit.mouseY(),
                button,
                this.getContentWidth()
            );

            if (consumed) {
                return true;
            }
        }
        return super.mouseReleased(new MouseButtonEvent(mouseX, mouseY, event.buttonInfo()));
    }

    /// 将指针移动事件交给捕获或悬停的交互实例。指针被浮层遮挡时通知实例结束悬停。
    ///
    /// @param mouseX 指针在 Minecraft GUI 中的横坐标
    /// @param mouseY 指针在 Minecraft GUI 中的纵坐标
    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        super.mouseMoved(mouseX, mouseY);
        double contentX = mouseX * this.scale;
        double contentY = mouseY * this.scale;
        boolean obscured = this.structureGuiPreview.contains(mouseX, mouseY)
            || this.zoomSlider.contains(mouseX, mouseY) || this.zoomSlider.dragging()
            || this.contentScrollbar.contains(contentX - this.leftPos, contentY - this.topPos)
            || this.contentScrollbar.dragging();
        MDComponentEntry target = this.activeMouseEntry;
        if (target == null || target.interactive == null) {
            ComponentMouseHit hit = !obscured && this.mouseInContentRange(contentX, contentY)
                ? this.getComponentHitAtContentPosition(contentX, contentY) : null;
            target = hit != null && hit.entry().interactive != null ? hit.entry() : null;
        }
        MDComponentEntry previous = this.hoveredEntry;
        this.hoveredEntry = target;
        if (previous != null && previous != target) {
            this.movePointer(previous, contentX, contentY, obscured);
        }
        if (target != null) {
            this.movePointer(target, contentX, contentY, obscured);
        }
    }

    private void movePointer(MDComponentEntry entry, double x, double y, boolean obscured) {
        if (!entry.attached || entry.interactive == null) {
            return;
        }
        if (obscured) {
            entry.interactive.mouseMoved(HIDDEN_POINTER, HIDDEN_POINTER);
            return;
        }
        ComponentMouseHit hit = this.getComponentMousePosition(entry, x, y);
        entry.interactive.mouseMoved(hit.mouseX(), hit.mouseY());
    }

    // AnvilLib 2.0.0's floating preview uses 0 for left and 1 for right.
    private static int previewButton(MouseButtonEvent event) {
        return switch (event.button()) {
            case InputConstants.MOUSE_BUTTON_LEFT -> 0;
            case InputConstants.MOUSE_BUTTON_RIGHT -> 1;
            default -> event.button();
        };
    }

    public static boolean hasControlDown() {
        if (Util.getPlatform() == Util.OS.OSX) {
            return InputConstants.isKeyDown(InputConstants.KEY_LGUI) || InputConstants.isKeyDown(InputConstants.KEY_RGUI);
        }
        return Minecraft.getInstance().hasControlDown();
    }

    public static boolean hasShiftDown() {
        return Minecraft.getInstance().hasShiftDown();
    }

    public static boolean hasAltDown() {
        return Minecraft.getInstance().hasAltDown();
    }

    /**
     * 渲染鼠标悬停时的提示信息。
     *
     * @param guiGraphics GuiGraphicsExtractor 对象
     * @param mouseX      鼠标 X 坐标（屏幕像素）
     * @param mouseY      鼠标 Y 坐标（屏幕像素）
     */
    private void extractHoverTooltipRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        Style style = this.getStyleAtContentPosition(mouseX, mouseY);
        if (style == null) {
            return;
        }

        HoverEvent hoverEvent = style.getHoverEvent();
        if (hoverEvent != null && hoverEvent.action() == HoverEvent.Action.SHOW_TEXT) {
            Component hoverComponent = ((HoverEvent.ShowText) hoverEvent).value();
            guiGraphics.tooltip(
                this.minecraft.font,
                List.of(ClientTooltipComponent.create(hoverComponent.getVisualOrderText())),
                mouseX,
                mouseY,
                DefaultTooltipPositioner.INSTANCE,
                null,
                1
            );
        }
    }

    /**
     * 获取内容区域指定屏幕坐标对应的文本样式。
     *
     * @param mouseX 鼠标 X 坐标（屏幕像素）
     * @param mouseY 鼠标 Y 坐标（屏幕像素）
     * @return 命中的文本样式；若未命中则返回 {@code null}
     */
    @Nullable
    private Style getStyleAtContentPosition(double mouseX, double mouseY) {

        ComponentMouseHit hit = this.getComponentHitAtContentPosition(mouseX, mouseY);
        if (hit != null && hit.entry().interactive == null) {
            return this.getStyleAtComponentPosition(hit.entry().component, this.minecraft, hit.mouseX(), hit.mouseY());
        }
        return null;
    }

    private @Nullable ComponentMouseHit getComponentHitAtContentPosition(double mouseX, double mouseY) {

        double relX = mouseX - (this.leftPos + this.getContentStartX());
        double relY = mouseY - (this.topPos + this.getContentStartY());
        double mdY = relY + this.contentScroll;

        if (relX < 0 || relX > this.getContentWidth()) {
            return null;
        }

        for (MDComponentEntry entry : this.componentEntries) {
            double bottom = entry.top + (double) entry.height;
            if (mdY >= entry.top && (entry.interactive == null ? mdY <= bottom : mdY < bottom && relX < entry.width)) {
                return new ComponentMouseHit(entry, relX, mdY - entry.top);
            }
        }
        return null;
    }

    private ComponentMouseHit getComponentMousePosition(MDComponentEntry target, double mouseX, double mouseY) {
        double relX = mouseX - (this.leftPos + this.getContentStartX());
        double relY = mouseY - (this.topPos + this.getContentStartY());
        return new ComponentMouseHit(target, relX, relY + this.contentScroll - target.top);
    }

    /**
     * 处理键盘滚动输入，提升无鼠标场景下的阅读体验。
     *
     * <p>支持按键：↑/↓、PageUp/PageDown、Home/End。</p>
     */
    @Override
    public boolean keyPressed(KeyEvent event) {
        MDComponentEntry focus = this.focusedEntry;
        if (focus != null && focus.interactive != null) {
            if (event.isEscape()) {
                this.setComponentFocus(null);
                return true;
            }
            if (focus.interactive.keyPressed(event) || !focus.attached) {
                return true;
            }
        }
        int keyCode = event.keycode();
        if (event.hasControlDownWithQuirk() && (event.key() == InputConstants.KEY_0 || event.key() == InputConstants.KEY_NUMPAD0)) {
            this.resetZoom();
            return true;
        }
        int scanCode = event.key();
        int modifiers = event.modifiers();
        if (focus == null && this.mouseInContentRange(this.lastMouseX, this.lastMouseY)) {
            this.updateScrollBounds();
            if (!this.pageMounted) {
                return true;
            }
            ComponentMouseHit hit = this.getComponentHitAtContentPosition(this.lastMouseX, this.lastMouseY);
            if (hit != null && hit.entry().interactive == null) {
                MDComponent component = hit.entry().component;
                if (component
                    .keyPressed(this.minecraft, hit.mouseX(), hit.mouseY(), keyCode, scanCode, modifiers, this.getContentWidth())) {
                    return true;
                }
                if (!hit.entry().attached) {
                    return true;
                }

                if (component
                    .blocksParentKeyHandling(
                        this.minecraft,
                        hit.mouseX(),
                        hit.mouseY(),
                        keyCode,
                        scanCode,
                        modifiers,
                        this.getContentWidth()
                    )) {
                    return true;
                }
            }
        }

        float pageStep = this.getContentHeight() / 2.0f;
        if (keyCode == InputConstants.KEYCODE_UP) {
            this.scrollBy(-SCROLL_STEP);
            return true;
        }
        if (keyCode == InputConstants.KEYCODE_DOWN) {
            this.scrollBy(SCROLL_STEP);
            return true;
        }
        if (keyCode == InputConstants.KEYCODE_PAGEUP) {
            this.scrollBy(-pageStep);
            return true;
        }
        if (keyCode == InputConstants.KEYCODE_PAGEDOWN) {
            this.scrollBy(pageStep);
            return true;
        }
        if (keyCode == InputConstants.KEYCODE_HOME) {
            this.contentScroll = 0.0f;
            return true;
        }
        if (keyCode == InputConstants.KEYCODE_END) {
            this.contentScroll = this.maxContentScroll;
            return true;
        }
        return super.keyPressed(event);
    }

    /// 优先将按键释放事件交给持有焦点的交互实例。
    ///
    /// @param event 按键释放事件
    /// @return 事件已被消费时返回 `true`
    @Override
    public boolean keyReleased(KeyEvent event) {
        MDComponentEntry focus = this.focusedEntry;
        return (focus != null && focus.interactive != null && (focus.interactive.keyReleased(event) || !focus.attached))
            || super.keyReleased(event);
    }

    /// 优先将字符输入交给持有焦点的交互实例。
    ///
    /// @param event 字符输入事件
    /// @return 事件已被消费时返回 `true`
    @Override
    public boolean charTyped(CharacterEvent event) {
        MDComponentEntry focus = this.focusedEntry;
        return (focus != null && focus.interactive != null && (focus.interactive.charTyped(event) || !focus.attached))
            || super.charTyped(event);
    }

    /// 优先将输入法预编辑内容交给持有焦点的交互实例。
    ///
    /// @param event 预编辑事件，清空预编辑内容时为 `null`
    /// @return 事件已被消费时返回 `true`
    @Override
    public boolean preeditUpdated(@Nullable PreeditEvent event) {
        MDComponentEntry focus = this.focusedEntry;
        return (focus != null && focus.interactive != null && (focus.interactive.preeditUpdated(event) || !focus.attached))
            || super.preeditUpdated(event);
    }

    /// 检查持有焦点的交互实例和界面自身是否正在捕获输入。
    ///
    /// @return 任一方正在捕获输入时返回 `true`
    @Override
    public boolean isInputCaptured() {
        MDInteractiveComponent focus = this.focusedInteractiveComponent();
        return (focus != null && focus.capturesInput()) || super.isInputCaptured();
    }

    private @Nullable MDInteractiveComponent focusedInteractiveComponent() {
        return this.focusedEntry == null ? null : this.focusedEntry.interactive;
    }

    void requestComponentFocus(MDComponentEntry entry) {
        if (entry.attached && entry.interactive != null) {
            this.setComponentFocus(entry);
        }
    }

    void clearComponentFocus(MDComponentEntry entry) {
        if (!entry.attached) {
            return;
        }
        if (entry == this.focusedEntry) {
            this.setComponentFocus(null);
        } else {
            this.focusVersion++;
        }
    }

    private void setComponentFocus(@Nullable MDComponentEntry target) {
        if (target != null && (!target.attached || target.interactive == null)) {
            return;
        }
        this.focusVersion++;
        MDComponentEntry previous = this.focusedEntry;
        if (previous == target) {
            return;
        }
        this.focusedEntry = null;
        long beforeBlur = this.focusVersion;
        if (previous != null && previous.interactive != null) {
            previous.cleanup(() -> previous.interactive.setFocused(false));
        }
        if (target != null && target.attached && this.focusVersion == beforeBlur) {
            this.focusedEntry = target;
            target.interactive.setFocused(true);
        }
    }

    private LayoutTexture backgroundTexture() {
        return this.layout.texture("content.background", LayoutTexture.of(GUIDE_LOCATION, 256, 232, 256, 256));
    }

    /**
     * 绘制书页背景纹理。
     *
     * @param guiGraphics 绘制上下文
     * @param partialTick 帧插值因子（未使用）
     * @param mouseX      相对鼠标 X（未使用）
     * @param mouseY      相对鼠标 Y（未使用）
     */
    private void extractBackgroundRenderState(GuiGraphicsExtractor guiGraphics, float partialTick, int mouseX, int mouseY) {
        if (this.layout.value("content.background") == null) return;
        LayoutTexture texture = this.backgroundTexture();
        if (this.layoutGeometry == null) texture.draw(guiGraphics, 0, 0, this.imageWidth, this.imageHeight, false);
        else {
            var rect = this.layoutGeometry.contentBackground();
            texture.draw(guiGraphics, rect.x(), rect.y(), rect.width(), rect.height(), false);
        }
    }

    private int getLabelScaleCountDown() {
        return (int) Math.ceil(1 / this.getLabelImageScale());
    }

    /**
     * 绘制侧边章节标签列表。
     *
     * <p>共 11 个标签位，鼠标悬停时向左偏移 5px 以产生高亮效果。
     * 标签纹理位于背景纹理右侧（U = imageWidth）。</p>
     *
     * @param guiGraphics 绘制上下文
     * @param partialTick 帧插值因子（未使用）
     * @param mouseX      相对鼠标 X
     * @param mouseY      相对鼠标 Y
     */
    private void extractLabelRenderState(GuiGraphicsExtractor guiGraphics, float partialTick, int mouseX, int mouseY) {
        // ── 检查是否需要固定父标签 ──
        int pinnedParentIndex = this.findPinnedParentIndex();
        int pinnedRowCount = pinnedParentIndex >= 0 ? 1 : 0;
        int start = this.labelScrollRows;
        int end = Math.min(this.getVisibleLabelCount(), start + this.getLabelVisibleRows() - pinnedRowCount);
        String currentFile = this.getCurrentFileArgument();
        Matrix3x2fStack pose = guiGraphics.pose();
        float labelImageScale = this.getLabelImageScale();

        // 渲染固定的父标签
        if (pinnedParentIndex >= 0) {
            LabelEntry pinnedEntry = this.labelEntries.get(pinnedParentIndex);
            int originX = this.getLabelBaseX();
            int originY = this.getLabelStartY();
            this.renderSingleLabel(
                guiGraphics, pose, labelImageScale,
                pinnedEntry, pinnedParentIndex, originX, originY,
                0, currentFile, mouseX, mouseY
            );
        }

        for (int index = start; index < end; index++) {
            int row = (index - start) + pinnedRowCount;
            int entryIndexInFull = this.visibleLabelIndices.get(index);
            // 跳过已作为固定标签渲染的条目
            if (entryIndexInFull == pinnedParentIndex) {
                continue;
            }
            this.renderSingleLabel(
                guiGraphics, pose, labelImageScale,
                this.labelEntries.get(entryIndexInFull), entryIndexInFull,
                this.getLabelBaseX() + (this.labelEntries.get(entryIndexInFull).level == 1 ? 0 : LABEL_LEVEL2_INDENT),
                this.getLabelStartY() + row * this.getLabelRowOffset(),
                row, currentFile, mouseX, mouseY
            );
        }
        // 关闭按钮
        int originX = this.getCloseButtonX();
        int originY = this.getCloseButtonY();
        boolean isHover = this.mouseInRange(originX, originY, BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, mouseX, mouseY);
        pose.pushMatrix();
        pose.scale(labelImageScale, labelImageScale);
        this.layout.controlTexture("button_close").draw(
            guiGraphics, originX * this.getLabelScaleCountDown(), originY * this.getLabelScaleCountDown(), BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, (isHover ? BUTTON_IMAGE_HEIGHT : 0) != 0
        );
        if (!this.preview) {
            originY += BUTTON_IMAGE_HEIGHT + AgeratumConstants.GuideScreenUI.Positions.BUTTON_SPACING;
            isHover = this.mouseInRange(originX, originY, BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, mouseX, mouseY);
            this.layout.controlTexture("button_share").draw(
            guiGraphics, originX * this.getLabelScaleCountDown(), originY * this.getLabelScaleCountDown(), BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, (isHover ? BUTTON_IMAGE_HEIGHT : 0) != 0
        );
        }
        originY = this.getDarkButtonY();
        isHover = this.mouseInRange(originX, originY, BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, mouseX, mouseY);
        this.layout.controlTexture("button_dark").draw(guiGraphics,
            originX * this.getLabelScaleCountDown(), originY * this.getLabelScaleCountDown(),
            BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, isHover);
        // 返回按钮
        if (this.hasReturnButton()) {
            originY = this.getReturnButtonY();
            isHover = this.mouseInRange(originX, originY, BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, mouseX, mouseY);
            this.layout.controlTexture("button_return").draw(
            guiGraphics, originX * this.getLabelScaleCountDown(), originY * this.getLabelScaleCountDown(), BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, (isHover ? BUTTON_IMAGE_HEIGHT : 0) != 0
        );
        }
        pose.popMatrix();
        this.extractLabelScrollHintRenderState(guiGraphics);
    }

    /**
     * 渲染单个标签条目。
     */
    private void renderSingleLabel(
        GuiGraphicsExtractor guiGraphics,
        Matrix3x2fStack pose,
        float labelImageScale,
        LabelEntry entry,
        int entryIndexInFull,
        int originX,
        int originY,
        int row,
        String currentFile,
        int mouseX,
        int mouseY
    ) {
        boolean isHover = this.mouseInRange(
            originX,
            originY,
            this.labelWidth,
            this.labelHeight,
            mouseX,
            mouseY
        ) && mouseX < this.getContentStartX();
        boolean isActive = entry.fileArgument != null && entry.fileArgument.equals(currentFile);
        if (entry.clickable && (isHover || isActive)) {
            originX -= LABEL_HOVER_SHIFT;
        }
        pose.pushMatrix();
        pose.scale(labelImageScale, labelImageScale);
        this.layout.controlTexture(entry.level == 1 ? "label_primary" : "label_secondary").draw(
            guiGraphics, originX * this.getLabelScaleCountDown(), originY * this.getLabelScaleCountDown(), LABEL_IMAGE_WIDTH, LABEL_IMAGE_HEIGHT, false
        );
        pose.popMatrix();
        int textColor = isActive
                        ? this.layout.color("colors.label_text_active", AgeratumConstants.GuideScreenUI.Colors.LABEL_TEXT_ACTIVE)
                        : (
                            entry.clickable
                            ? this.layout.color("colors.label_text_clickable", AgeratumConstants.GuideScreenUI.Colors.LABEL_TEXT_CLICKABLE)
                            : this.layout.color("colors.label_text_disabled", AgeratumConstants.GuideScreenUI.Colors.LABEL_TEXT_DISABLED)
                        );
        int resolvedColor = (entry.color != null && !isActive) ? entry.color : textColor;
        int textX = originX + (entry.level == 1
            ? AgeratumConstants.GuideScreenUI.Positions.LABEL_TEXT_PADDING_LEFT
            : AgeratumConstants.GuideScreenUI.Positions.LABEL_TEXT_PADDING_LEFT_LEVEL2);
        this.marquee.draw(guiGraphics, this.layout, "tree", "tree:" + entryIndexInFull, entry.title.getString(),
            textX, originY + AgeratumConstants.GuideScreenUI.Positions.LABEL_TEXT_PADDING_VERTICAL,
            Math.min(this.getContentStartX() - textX, Math.max(1, this.labelWidth - AgeratumConstants.GuideScreenUI.Positions.LABEL_TEXT_MAX_WIDTH_PADDING)),
            resolvedColor, isHover);

    }

    private int getCloseButtonX() {
        return this.imageWidth + CLOSE_BUTTON_X_OFFSET;
    }

    public int getLabelBaseX() {
        return AgeratumConstants.GuideScreenUI.Positions.LABEL_BASE_X;
    }

    private int getLabelStartY() {
        return this.getContentStartY();
    }

    private int getCloseButtonY() {
        return this.getLabelStartY();
    }

    private int getDarkButtonY() {
        return this.getAddButtonY() + (this.isBookmarkEnabled()
            ? BUTTON_IMAGE_HEIGHT + AgeratumConstants.GuideScreenUI.Positions.BUTTON_SPACING : 0);
    }

    private int getReturnButtonY() {
        return this.imageHeight - BUTTON_IMAGE_HEIGHT - this.getLabelStartY();
    }

    boolean hasReturnButton() {
        return !this.breadCrumbs.isEmpty();
    }

    private boolean tryHandleSidebarButtonClick(double mouseX, double mouseY) {
        int relMouseX = (int) Math.floor(mouseX - this.leftPos);
        int relMouseY = (int) Math.floor(mouseY - this.topPos);
        int closeButtonX = this.getCloseButtonX();
        int closeButtonY = this.getCloseButtonY();
        if (this.mouseInRange(closeButtonX, this.getDarkButtonY(), BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, relMouseX, relMouseY)) {
            this.toggleDarkMode();
            return true;
        }
        if (this.mouseInRange(closeButtonX, closeButtonY, BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, relMouseX, relMouseY)) {
            this.onClose();
            return true;
        }
        if (!this.preview) {
            int shareButtonY = closeButtonY + BUTTON_IMAGE_HEIGHT + AgeratumConstants.GuideScreenUI.Positions.BUTTON_SPACING;
            if (this.mouseInRange(closeButtonX, shareButtonY, BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, relMouseX, relMouseY)) {
                this.onShare();
                return true;
            }
        }
        if (this.isBookmarkEnabled()) {
            int addButtonX = this.getAddButtonX();
            int addButtonY = this.getAddButtonY();
            if (this.mouseInRange(addButtonX, addButtonY, BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, relMouseX, relMouseY)) {
                this.addCurrentPageToBookmarks();
                return true;
            }
        }
        if (!this.hasReturnButton()) {
            return false;
        }
        int returnButtonY = this.getReturnButtonY();
        return this.mouseInRange(
            closeButtonX,
            returnButtonY,
            BUTTON_IMAGE_WIDTH,
            BUTTON_IMAGE_HEIGHT,
            relMouseX,
            relMouseY
        ) && this.tryReturnToPreviousGuide();
    }

    boolean tryReturnToPreviousGuide() {
        ArrayList<Identifier> remainingBreadCrumbs = new ArrayList<>(this.breadCrumbs);
        while (!remainingBreadCrumbs.isEmpty()) {
            Identifier previousLocation = remainingBreadCrumbs.removeLast();
            if (previousLocation.equals(this.documentLocation)) {
                continue;
            }
            return AgeratumClient.openGuideOnClient(previousLocation, List.copyOf(remainingBreadCrumbs));
        }
        return false;
    }

    private void extractLabelScrollHintRenderState(GuiGraphicsExtractor guiGraphics) {
        if (this.maxLabelScrollRows <= 0) {
            return;
        }

        int arrowX = this.getLabelBaseX() + AgeratumConstants.GuideScreenUI.Positions.LABEL_TEXT_PADDING_LEFT_LEVEL2;
        int arrowUpY = this.getArrowUpY();
        int arrowDownY = this.getArrowDownY();
        Matrix3x2fStack pose = guiGraphics.pose();
        pose.pushMatrix();
        float labelImageScale = this.getLabelImageScale();
        pose.scale(labelImageScale, labelImageScale);
        if (this.labelScrollRows > 0) {
            float alpha = this.computeArrowAlpha(this.labelScrollRows);
            int argb = (int) (alpha * 255) << 18 & 0xFFFFFF;
            this.layout.controlTexture("button_up").draw(
            guiGraphics, arrowX * this.getLabelScaleCountDown(), arrowUpY * this.getLabelScaleCountDown(), BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, false
        );
        }
        int rowsToBottom = this.maxLabelScrollRows - this.labelScrollRows;
        if (rowsToBottom > 0) {
            float alpha = this.computeArrowAlpha(rowsToBottom);
            int argb = (int) (alpha * 255) << 18 & 0xFFFFFF;
            this.layout.controlTexture("button_down").draw(
            guiGraphics, arrowX * this.getLabelScaleCountDown(), arrowDownY * this.getLabelScaleCountDown(), BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, false
        );
        }
        pose.popMatrix();
    }

    private float computeArrowAlpha(int remainingRows) {
        return Math.clamp(0.35f + Math.min(remainingRows, 3) * 0.2f, 0.35f, 0.95f);
    }

    private int getArrowUpY() {
        return 0;
    }

    private int getArrowDownY() {
        return this.imageHeight - this.getLabelRowOffset();
    }

    private int getLabelViewportHeight() {
        return (this.getLabelVisibleRows() - 2) * this.getLabelRowOffset() + this.labelHeight;
    }

    // ── 书签相关方法 ────────────────────────────────────────────────────────────

    private int getBookmarkBaseX() {
        // 镜像左侧标签：从书页右边缘往左 30px 开始，使书签 tab 向右伸出
        return this.imageWidth - this.labelWidth / 2;
    }

    private int getBookmarkStartY() {
        return this.getBookmarkViewportTopY();
    }

    private int getBookmarkViewportTopY() {
        return this.getAddButtonY() + (BUTTON_IMAGE_HEIGHT + AgeratumConstants.GuideScreenUI.Positions.BUTTON_SPACING) * 2;
    }

    private int getBookmarkViewportBottomY() {
        int bottom = this.hasReturnButton()
                     ? this.getReturnButtonY() - AgeratumConstants.GuideScreenUI.Positions.BUTTON_SPACING
                     : this.getContentStartY() + this.getContentHeight();
        return Math.max(
            this.getBookmarkViewportTopY() + this.labelHeight,
            bottom - (BUTTON_IMAGE_HEIGHT + AgeratumConstants.GuideScreenUI.Positions.BUTTON_SPACING)
        );
    }

    private int getAddButtonX() {
        return this.getCloseButtonX(); // imageWidth - 5，与关闭/分享按钮同列
    }

    private int getAddButtonY() {
        int y = this.getCloseButtonY() + BUTTON_IMAGE_HEIGHT + AgeratumConstants.GuideScreenUI.Positions.BUTTON_SPACING; // 关闭按钮之后
        if (!this.preview) {
            y += BUTTON_IMAGE_HEIGHT + AgeratumConstants.GuideScreenUI.Positions.BUTTON_SPACING; // 分享按钮之后
        }
        return y;
    }

    private int getBookmarkVisibleRows() {
        if (this.layoutGeometry != null) return this.panelView.bookmarkRows();
        int availableHeight = Math.max(this.labelHeight, this.getBookmarkViewportBottomY() - this.getBookmarkViewportTopY());
        return Math.max(1, (availableHeight - this.labelHeight) / this.getLabelRowOffset() + 1);
    }

    boolean isBookmarkEnabled() {
        return !this.preview;
    }

    String getBookmarkNamespace() {
        return this.documentLocation.getNamespace();
    }

    List<GuideBookmarkStore.BookmarkEntry> getBookmarks() {
        if (!this.isBookmarkEnabled()) {
            return List.of();
        }
        return BOOKMARKS_BY_NAMESPACE.computeIfAbsent(this.getBookmarkNamespace(), key -> new ArrayList<>());
    }

    private void ensureBookmarksLoaded() {
        if (!this.isBookmarkEnabled()) {
            return;
        }
        GuideBookmarkStore.ensureLoaded(this.getBookmarkNamespace(), this.getBookmarks());
    }

    private void updateBookmarkScrollBounds() {
        if (!this.isBookmarkEnabled()) {
            this.maxBookmarkScrollRows = 0;
            return;
        }
        this.maxBookmarkScrollRows = Math.max(0, this.getBookmarks().size() - this.getBookmarkVisibleRows());
    }

    void refreshBookmarkScrollState() {
        this.calculateLayoutGeometry();
        this.updateBookmarkScrollBounds();
        this.bookmarkScrollRows = Math.clamp(this.bookmarkScrollRows, 0, this.maxBookmarkScrollRows);
        if (!this.isBookmarkEnabled() || this.maxBookmarkScrollRows == 0) {
            this.bookmarkScrollRemainder = 0.0d;
        }
    }

    /**
     * 渲染右侧书签列表和"添加书签"按钮。
     * 须在 {@code extractBackgroundRenderState()} 之前调用，使书签 tab 的嵌入部分被书页背景覆盖。
     */
    private void extractBookmarksRenderState(GuiGraphicsExtractor guiGraphics, float partialTick, int mouseX, int mouseY) {
        if (!this.isBookmarkEnabled()) {
            return;
        }
        Matrix3x2fStack pose = guiGraphics.pose();
        float labelScale = this.getLabelImageScale();
        List<GuideBookmarkStore.BookmarkEntry> bookmarks = this.getBookmarks();

        // ── 渲染 Add 按钮 ──────────────────────────────────────────────────────
        int addX = this.getAddButtonX();
        int addY = this.getAddButtonY();
        boolean addHover = this.mouseInRange(addX, addY, BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, mouseX, mouseY);
        pose.pushMatrix();
        pose.scale(labelScale, labelScale);
        this.layout.controlTexture("button_add").draw(
            guiGraphics, addX * this.getLabelScaleCountDown(), addY * this.getLabelScaleCountDown(), BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, (addHover ? BUTTON_IMAGE_HEIGHT : 0) != 0
        );
        pose.popMatrix();

        // ── 渲染书签列表 ───────────────────────────────────────────────────────
        if (bookmarks.isEmpty()) {
            return;
        }
        int start = this.bookmarkScrollRows;
        int end = Math.min(bookmarks.size(), start + this.getBookmarkVisibleRows());
        for (int index = start; index < end; index++) {
            int row = index - start;
            GuideBookmarkStore.BookmarkEntry entry = bookmarks.get(index);
            int originX = this.getBookmarkBaseX();
            int originY = this.getBookmarkStartY() + row * this.getLabelRowOffset();
            boolean isHover = this.mouseInRange(originX, originY, this.labelWidth + BOOKMARK_HOVER_SHIFT, this.labelHeight, mouseX, mouseY);
            int markX = isHover ? originX + BOOKMARK_HOVER_SHIFT : originX;
            pose.pushMatrix();
            pose.scale(labelScale, labelScale);
            this.layout.controlTexture("label_bookmark").draw(
            guiGraphics, markX * this.getLabelScaleCountDown(), originY * this.getLabelScaleCountDown(), LABEL_IMAGE_WIDTH, LABEL_IMAGE_HEIGHT, false
        );
            pose.popMatrix();
            int textColor = this.layout.color("colors.bookmark_text", AgeratumConstants.GuideScreenUI.Colors.BOOKMARK_TEXT);
            int width = Math.min(GuideFont.get().width(entry.title()), Math.max(1,
                this.labelWidth - AgeratumConstants.GuideScreenUI.Positions.LABEL_TEXT_MAX_WIDTH_PADDING));
            this.marquee.draw(guiGraphics, this.layout, "bookmarks", "bookmark:" + index, entry.title().getString(),
                markX + AgeratumConstants.GuideScreenUI.Positions.BOOKMARK_TEXT_BASE_X - width,
                originY + AgeratumConstants.GuideScreenUI.Positions.LABEL_TEXT_PADDING_VERTICAL, width, textColor, isHover);

        }

        // ── 渲染书签滚动提示箭头 ───────────────────────────────────────────────
        if (this.maxBookmarkScrollRows > 0) {
            int arrowX = this.getAddButtonX();
            int arrowUpY = this.getBookmarkViewportTopY() - (BUTTON_IMAGE_HEIGHT + AgeratumConstants.GuideScreenUI.Positions.BUTTON_SPACING);
            int arrowDownY = this.getBookmarkViewportBottomY();
            pose.pushMatrix();
            pose.scale(labelScale, labelScale);
            if (this.bookmarkScrollRows > 0) {
                float alpha = this.computeArrowAlpha(this.bookmarkScrollRows);
                int argb = (int) (alpha * 255) << 18 & 0xFFFFFF;
                this.layout.controlTexture("button_up").draw(
            guiGraphics, arrowX * this.getLabelScaleCountDown(), arrowUpY * this.getLabelScaleCountDown(), BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, false
        );
            }
            int rowsToBottom = this.maxBookmarkScrollRows - this.bookmarkScrollRows;
            if (rowsToBottom > 0) {
                float alpha = this.computeArrowAlpha(rowsToBottom);
                int argb = (int) (alpha * 255) << 18 & 0xFFFFFF;
                this.layout.controlTexture("button_down").draw(
            guiGraphics, arrowX * this.getLabelScaleCountDown(), arrowDownY * this.getLabelScaleCountDown(), BUTTON_IMAGE_WIDTH, BUTTON_IMAGE_HEIGHT, false
        );
            }
            pose.popMatrix();
        }
    }

    /**
     * 渲染侧边标签的 tooltip。
     *
     * <p>对父标签显示完整名称和 Shift+左键 折叠/展开提示。</p>
     */
    private void extractLabelTooltipRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        int start = this.labelScrollRows;
        int end = Math.min(this.getVisibleLabelCount(), start + this.getLabelVisibleRows());
        int pinnedParentIndex = this.findPinnedParentIndex();
        int pinnedRowCount = pinnedParentIndex >= 0 ? 1 : 0;

        // 先检查固定父标签
        if (pinnedParentIndex >= 0) {
            int originX = this.getLabelBaseX();
            int originY = this.getLabelStartY();
            if (this.mouseInRange(originX, originY, this.labelWidth, this.labelHeight, mouseX, mouseY)
                && mouseX < this.getContentStartX()) {
                LabelEntry entry = this.labelEntries.get(pinnedParentIndex);
                this.drawLabelTooltip(guiGraphics, entry, pinnedParentIndex, originX, originY, mouseX, mouseY);
                return;
            }
        }

        for (int index = start; index < end; index++) {
            int row = (index - start) + pinnedRowCount;
            int entryIndexInFull = this.visibleLabelIndices.get(index);
            if (entryIndexInFull == pinnedParentIndex) {
                continue;
            }
            LabelEntry entry = this.labelEntries.get(entryIndexInFull);
            int originX = this.getLabelBaseX() + (entry.level == 1 ? 0 : LABEL_LEVEL2_INDENT);
            int originY = this.getLabelStartY() + row * this.getLabelRowOffset();
            if (this.mouseInRange(originX, originY, this.labelWidth, this.labelHeight, mouseX, mouseY)
                && mouseX < this.getContentStartX()) {
                this.drawLabelTooltip(guiGraphics, entry, entryIndexInFull, originX, originY, mouseX, mouseY);
                return;
            }
        }

        // 渲染收藏标签 tooltip
        this.extractBookmarkTooltipRenderState(guiGraphics, mouseX, mouseY);
    }

    /**
     * 绘制单个标签的 tooltip。
     */
    private void drawLabelTooltip(
        GuiGraphicsExtractor guiGraphics,
        LabelEntry entry,
        int entryIndexInFull,
        int originX,
        int originY,
        int mouseX,
        int mouseY
    ) {
        List<Component> lines = new ArrayList<>();
        // 第一行：完整名称
        lines.add(Component.literal(entry.title.getString()));
        // 父标签且拥有子标签时，显示折叠提示
        if (entry.level == 1 && this.labelGroupHasChildren(entryIndexInFull)) {
            boolean collapsed = this.collapsedLabelGroups.contains(entryIndexInFull);
            lines.add(Component.literal(collapsed ? "Shift+左键 展开" : "Shift+左键 收起"));
        }
        List<ClientTooltipComponent> tooltipComponents = new ArrayList<>();
        for (Component line : lines) {
            tooltipComponents.add(ClientTooltipComponent.create(line.getVisualOrderText()));
        }
        guiGraphics.tooltip(
            this.minecraft.font,
            tooltipComponents,
            this.leftPos + mouseX,
            this.topPos + mouseY,
            DefaultTooltipPositioner.INSTANCE,
            null,
            1
        );
    }

    /**
     * 渲染收藏标签的 tooltip。
     *
     * <p>对悬停的收藏标签显示完整标题和 Ctrl+右键 移除收藏提示。</p>
     */
    private void extractBookmarkTooltipRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        if (!this.isBookmarkEnabled()) {
            return;
        }
        List<GuideBookmarkStore.BookmarkEntry> bookmarks = this.getBookmarks();
        if (bookmarks.isEmpty()) {
            return;
        }
        int start = this.bookmarkScrollRows;
        int end = Math.min(bookmarks.size(), start + this.getBookmarkVisibleRows());
        for (int index = start; index < end; index++) {
            int row = index - start;
            int originX = this.getBookmarkBaseX();
            int originY = this.getBookmarkStartY() + row * this.getLabelRowOffset();
            if (this.mouseInRange(originX, originY, this.labelWidth + BOOKMARK_HOVER_SHIFT, this.labelHeight, mouseX, mouseY)) {
                GuideBookmarkStore.BookmarkEntry entry = bookmarks.get(index);
                List<Component> lines = new ArrayList<>();
                lines.add(Component.literal(entry.title().getString()));
                lines.add(Component.literal("Ctrl+右键 移除收藏"));
                List<ClientTooltipComponent> tooltipComponents = new ArrayList<>();
                for (Component line : lines) {
                    tooltipComponents.add(ClientTooltipComponent.create(line.getVisualOrderText()));
                }
                guiGraphics.tooltip(
                    this.font,
                    tooltipComponents,
                    this.leftPos + mouseX,
                    this.topPos + mouseY,
                    DefaultTooltipPositioner.INSTANCE,
                    null,
                    1
                );
                return;
            }
        }
    }

    /**
     * 判断鼠标是否位于书签列表可交互区域。
     */
    private boolean mouseInBookmarkRange(double mouseX, double mouseY) {
        if (this.layoutGeometry != null) return this.layoutGeometry.section("bookmarks").contains(mouseX - this.leftPos, mouseY - this.topPos);
        if (!this.isBookmarkEnabled() || this.getBookmarks().isEmpty()) {
            return false;
        }
        int bLeft = this.leftPos + this.getBookmarkBaseX();
        int bRight = this.leftPos + this.getBookmarkBaseX() + this.labelWidth + BOOKMARK_HOVER_SHIFT;
        int bTop = this.topPos + this.getBookmarkViewportTopY();
        int bBottom = this.topPos + this.getBookmarkViewportBottomY();
        return mouseX >= bLeft && mouseX <= bRight && mouseY >= bTop && mouseY <= bBottom;
    }

    /**
     * 尝试点击书签，若命中则导航到对应页面。
     */
    private boolean tryOpenBookmarkAt(double mouseX, double mouseY) {
        List<GuideBookmarkStore.BookmarkEntry> bookmarks = this.getBookmarks();
        if (bookmarks.isEmpty()) {
            return false;
        }
        int bookmarkIndex = this.getBookmarkIndexAt(mouseX, mouseY);
        return bookmarkIndex >= 0 && AgeratumClient.openGuideOnClient(bookmarks.get(bookmarkIndex).location(), List.of());
    }

    private boolean tryRemoveBookmarkAt(double mouseX, double mouseY) {
        if (!this.isBookmarkEnabled()) {
            return false;
        }
        List<GuideBookmarkStore.BookmarkEntry> bookmarks = this.getBookmarks();
        int bookmarkIndex = this.getBookmarkIndexAt(mouseX, mouseY);
        if (bookmarkIndex < 0) {
            return false;
        }
        bookmarks.remove(bookmarkIndex);
        GuideBookmarkStore.save(this.getBookmarkNamespace(), bookmarks);
        this.refreshBookmarkScrollState();
        return true;
    }

    private int getBookmarkIndexAt(double mouseX, double mouseY) {
        List<GuideBookmarkStore.BookmarkEntry> bookmarks = this.getBookmarks();
        int relMouseX = (int) Math.floor(mouseX - this.leftPos);
        int relMouseY = (int) Math.floor(mouseY - this.topPos);
        int start = this.bookmarkScrollRows;
        int end = Math.min(bookmarks.size(), start + this.getBookmarkVisibleRows());
        for (int index = start; index < end; index++) {
            int row = index - start;
            int originX = this.getBookmarkBaseX();
            int originY = this.getBookmarkStartY() + row * this.getLabelRowOffset();
            if (this.mouseInRange(originX, originY, this.labelWidth + BOOKMARK_HOVER_SHIFT, this.labelHeight, relMouseX, relMouseY)) {
                return index;
            }
        }
        return -1;
    }

    /**
     * 将当前页面添加到书签（已存在则忽略）。
     */
    void addCurrentPageToBookmarks() {
        if (!this.isBookmarkEnabled()) {
            return;
        }
        List<GuideBookmarkStore.BookmarkEntry> bookmarks = this.getBookmarks();
        for (GuideBookmarkStore.BookmarkEntry existing : bookmarks) {
            if (existing.location().equals(this.documentLocation)) {
                return;
            }
        }
        bookmarks.add(new GuideBookmarkStore.BookmarkEntry(this.getPageTitle(), this.documentLocation));
        GuideBookmarkStore.save(this.getBookmarkNamespace(), bookmarks);
        this.refreshBookmarkScrollState();
        this.bookmarkScrollRows = this.maxBookmarkScrollRows;
    }

    /**
     * 获取当前文档的标题（取第一个标题组件文本，否则用路径末段）。
     */
    private Component getPageTitle() {
        String path = this.documentLocation.getPath();
        int slash = path.lastIndexOf('/');
        String pathTitle = slash >= 0 ? path.substring(slash + 1) : path;
        String title = this.document.getTitle(pathTitle);
        if (!title.isEmpty()) {
            return Component.literal(title);
        }
        return Component.translatableWithFallback(
            "ageratum.directory.%s.label".formatted(pathTitle.toLowerCase(Locale.ROOT)),
            pathTitle.toUpperCase(Locale.ROOT)
        );
    }

    private int consumeLabelScrollRows(double scrollY) {
        this.labelScrollRemainder -= scrollY;
        int rowDelta = (int) Math.copySign(Math.floor(Math.abs(this.labelScrollRemainder) + 0.5d), this.labelScrollRemainder);
        if (rowDelta != 0) {
            this.labelScrollRemainder -= rowDelta;
        }
        return rowDelta;
    }

    void scrollLabelsBy(int deltaRows) {
        this.labelScrollRows = Math.clamp(this.labelScrollRows + deltaRows, 0, this.maxLabelScrollRows);
    }

    private void rebuildLabelEntries(ResourceManager resourceManager) {
        if (AgeratumClient.isPreviewLocation(this.documentLocation)) {
            this.rebuildPreviewLabelEntries();
            return;
        }
        if (dev.anvilcraft.resource.ageratum.client.feat.github.GitHubAssetResolver.isGitHubLocation(this.documentLocation)) {
            this.rebuildGitHubLabelEntries();
            return;
        }

        Optional<GuideDocumentCache.NavigationTree> cachedTree = GuideDocumentCache.getNavigationTree(
            this.documentLocation.getNamespace(),
            this.currentLanguageCode
        );
        if (cachedTree.isEmpty() && !GuideDocumentLoader.DEFAULT_LANGUAGE_CODE.equals(this.currentLanguageCode)) {
            cachedTree = GuideDocumentCache.getNavigationTree(
                this.documentLocation.getNamespace(),
                GuideDocumentLoader.DEFAULT_LANGUAGE_CODE
            );
        }
        if (cachedTree.isEmpty()) {
            this.labelEntries = List.of();
            this.visibleLabelIndices = List.of();
            this.maxLabelScrollRows = 0;
            this.labelScrollRows = 0;
            return;
        }

        GuideDocumentCache.NavigationTree tree = cachedTree.get();
        List<LabelEntry> finalEntries = new ArrayList<>();

        for (GuideDocumentCache.NavigationDocument rootDocument : tree.rootDocuments()) {
            finalEntries.add(new LabelEntry(
                rootDocument.fileArgument(),
                rootDocument.location(),
                1,
                Component.literal(rootDocument.title()),
                true,
                parseHexColor(rootDocument.color())
            ));
        }

        for (GuideDocumentCache.NavigationDirectory directory : tree.rootDirectories()) {
            this.appendDirectoryLabels(finalEntries, directory);
        }

        this.labelEntries = List.copyOf(finalEntries);
        // 默认折叠所有父标签组
        this.collapseAllLabelGroups();
        this.maxLabelScrollRows = Math.max(0, this.getVisibleLabelCount() - this.getLabelVisibleRows());
        this.labelScrollRows = Math.clamp(this.labelScrollRows, 0, this.maxLabelScrollRows);
        this.scrollLabelToCurrentDocument();
    }

    /**
     * 为 GitHub 远程指南构建侧边导航：扫描本地仓库 {@code ageratum/<lang>/} 下的文档。
     */
    private void rebuildGitHubLabelEntries() {
        var state = dev.anvilcraft.resource.ageratum.client.feat.github.GitHubRepoCache.getActiveState(this.documentLocation);
        if (state == null) {
            this.labelEntries = List.of();
            this.visibleLabelIndices = List.of();
            this.maxLabelScrollRows = 0;
            this.labelScrollRows = 0;
            return;
        }

        Path guideRoot = state.resourceRoot();

        // 语言回退：仅选择单一语言目录（当前语言 → en_us → 无语言目录），避免中英条目混排
        Path languageDir = null;
        String resolvedLanguageCode = this.currentLanguageCode;
        Path currentLangDir = guideRoot.resolve("ageratum").resolve(resolvedLanguageCode);
        if (Files.isDirectory(currentLangDir)) {
            languageDir = currentLangDir;
        } else {
            Path enUsDir = guideRoot.resolve("ageratum").resolve("en_us");
            if (Files.isDirectory(enUsDir)) {
                languageDir = enUsDir;
                resolvedLanguageCode = "en_us";
            } else {
                Path plainDir = guideRoot.resolve("ageratum");
                if (Files.isDirectory(plainDir)) {
                    languageDir = plainDir;
                    resolvedLanguageCode = "";
                }
            }
        }

        final Path resolvedLanguageDir = languageDir;
        final String resolvedLanguageCodeFinal = resolvedLanguageCode;
        GitHubLabelNode root = new GitHubLabelNode("");
        if (resolvedLanguageDir != null) {
            try (java.util.stream.Stream<Path> paths = Files.walk(resolvedLanguageDir)) {
                paths.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT)
                        .endsWith(AgeratumConstants.Guide.MARKDOWN_EXTENSION))
                    .forEach(path -> this.insertGitHubLabelDocument(
                        root,
                        resolvedLanguageDir,
                        resolvedLanguageCodeFinal,
                        path
                    ));
            } catch (Exception ignored) {
            }
        }

        List<LabelEntry> finalEntries = new ArrayList<>();
        root.documents.sort(Comparator.comparing(GitHubLabelDocument::fileArgument));
        if (root.indexDocument != null) {
            root.documents.addFirst(root.indexDocument);
        }
        for (GitHubLabelDocument rootDocument : root.documents) {
            finalEntries.add(this.toGitHubLabel(rootDocument, 1));
        }
        for (GitHubLabelNode childDirectory : root.children.values()) {
            this.appendGitHubDirectoryLabels(finalEntries, childDirectory);
        }

        this.labelEntries = List.copyOf(finalEntries);
        this.collapseAllLabelGroups();
        this.maxLabelScrollRows = Math.max(0, this.getVisibleLabelCount() - this.getLabelVisibleRows());
        this.labelScrollRows = Math.clamp(this.labelScrollRows, 0, this.maxLabelScrollRows);
        this.scrollLabelToCurrentDocument();
    }

    private void insertGitHubLabelDocument(GitHubLabelNode root, Path languageDir, String languageCode, Path absolutePath) {
        Path relativePath = languageDir.relativize(absolutePath);
        String normalizedPath = relativePath.toString().replace('\\', '/');
        if (normalizedPath.length() <= AgeratumConstants.Guide.MARKDOWN_EXTENSION.length()
            || !normalizedPath.endsWith(AgeratumConstants.Guide.MARKDOWN_EXTENSION)) {
            return;
        }
        String fileArgument = normalizedPath.substring(
            0,
            normalizedPath.length() - AgeratumConstants.Guide.MARKDOWN_EXTENSION.length()
        );
        if (fileArgument.isBlank()) {
            return;
        }

        String[] segments = fileArgument.split("/");
        GitHubLabelNode current = root;
        for (int i = 0; i < segments.length - 1; i++) {
            String segment = segments[i];
            current = current.children.computeIfAbsent(segment, GitHubLabelNode::new);
        }
        String locationFileArgument = "ageratum/"
                                      + (languageCode.isBlank() ? "" : languageCode + "/")
                                      + fileArgument
                                      + AgeratumConstants.Guide.MARKDOWN_EXTENSION;
        Identifier location = dev.anvilcraft.resource.ageratum.client.feat.github.GitHubGuideSource.toDisplayLocation(
            this.githubUri(),
            locationFileArgument
        );
        GitHubLabelDocument document = new GitHubLabelDocument(
            fileArgument,
            this.resolveGitHubLabelTitle(absolutePath, fileArgument, location),
            location
        );
        String fileName = segments[segments.length - 1];
        if (AgeratumConstants.Guide.INDEX_FILE.equalsIgnoreCase(fileName)) {
            current.indexDocument = document;
        } else {
            current.documents.add(document);
        }
    }

    private String resolveGitHubLabelTitle(Path absolutePath, String fileArgument, Identifier location) {
        try {
            String markdown = Files.readString(absolutePath, StandardCharsets.UTF_8);
            return this.parser.parseDocument(location, markdown).getTitle(fileArgument);
        } catch (Exception ignored) {
            return this.previewTitleFor(fileArgument);
        }
    }

    private void appendGitHubDirectoryLabels(List<LabelEntry> target, GitHubLabelNode directory) {
        if (directory.indexDocument != null) {
            target.add(this.toGitHubLabel(directory.indexDocument, 1));
        } else {
            target.add(new LabelEntry(null, null, 1, Component.literal(this.previewDirectoryTitle(directory.name)), false));
        }
        directory.documents.sort(Comparator.comparing(GitHubLabelDocument::fileArgument));
        for (GitHubLabelDocument document : directory.documents) {
            target.add(this.toGitHubLabel(document, 2));
        }
        for (GitHubLabelNode childDirectory : directory.children.values()) {
            if (childDirectory.indexDocument != null) {
                target.add(this.toGitHubLabel(childDirectory.indexDocument, 2));
            }
        }
    }

    private LabelEntry toGitHubLabel(GitHubLabelDocument document, int level) {
        return new LabelEntry(document.fileArgument, document.location, level, Component.literal(document.title), true);
    }

    private void rebuildPreviewLabelEntries() {
        Path previewRoot = AgeratumClient.getPreviewRootPath();
        if (!Files.isDirectory(previewRoot)) {
            this.labelEntries = List.of();
            this.visibleLabelIndices = List.of();
            this.maxLabelScrollRows = 0;
            this.labelScrollRows = 0;
            return;
        }

        PreviewDirectoryNode root = new PreviewDirectoryNode("");
        try (Stream<Path> paths = Files.walk(previewRoot)) {
            paths.filter(Files::isRegularFile)
                .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(AgeratumConstants.Guide.MARKDOWN_EXTENSION))
                .forEach(path -> this.insertPreviewDocument(root, previewRoot, path));
        } catch (Exception ignored) {
            this.labelEntries = List.of();
            this.visibleLabelIndices = List.of();
            this.maxLabelScrollRows = 0;
            this.labelScrollRows = 0;
            return;
        }

        List<LabelEntry> finalEntries = new ArrayList<>();

        root.documents.sort(Comparator.comparing(PreviewDocument::fileArgument));
        if (root.indexDocument != null) {
            root.documents.addFirst(root.indexDocument);
        }
        for (PreviewDocument rootDocument : root.documents) {
            finalEntries.add(this.toPreviewLabel(rootDocument, 1));
        }

        for (PreviewDirectoryNode childDirectory : root.children.values()) {
            this.appendPreviewDirectoryLabels(finalEntries, childDirectory);
        }

        this.labelEntries = List.copyOf(finalEntries);
        // 默认折叠所有父标签组
        this.collapseAllLabelGroups();
        this.maxLabelScrollRows = Math.max(0, this.getVisibleLabelCount() - this.getLabelVisibleRows());
        this.labelScrollRows = Math.clamp(this.labelScrollRows, 0, this.maxLabelScrollRows);
        this.scrollLabelToCurrentDocument();
    }

    private void insertPreviewDocument(PreviewDirectoryNode root, Path previewRoot, Path absolutePath) {
        Path relativePath = previewRoot.relativize(absolutePath);
        String normalizedPath = relativePath.toString().replace('\\', '/');
        if (normalizedPath.length() <= AgeratumConstants.Guide.MARKDOWN_EXTENSION.length() || !normalizedPath.endsWith(AgeratumConstants.Guide.MARKDOWN_EXTENSION)) {
            return;
        }
        String fileArgument = normalizedPath.substring(0, normalizedPath.length() - AgeratumConstants.Guide.MARKDOWN_EXTENSION.length());
        if (fileArgument.isBlank()) {
            return;
        }

        String[] segments = fileArgument.split("/");
        PreviewDirectoryNode current = root;
        for (int i = 0; i < segments.length - 1; i++) {
            String segment = segments[i];
            current = current.children.computeIfAbsent(segment, PreviewDirectoryNode::new);
        }
        Identifier location = AgeratumClient.toPreviewLocation(fileArgument);
        PreviewDocument document = new PreviewDocument(
            fileArgument,
            this.resolvePreviewDocumentTitle(absolutePath, fileArgument, location),
            location
        );
        String fileName = segments[segments.length - 1];
        if (AgeratumConstants.Guide.INDEX_FILE.equalsIgnoreCase(fileName)) {
            current.indexDocument = document;
        } else {
            current.documents.add(document);
        }
    }

    private String resolvePreviewDocumentTitle(Path absolutePath, String fileArgument, Identifier location) {
        try {
            String markdown = Files.readString(absolutePath, StandardCharsets.UTF_8);
            return this.parser.parseDocument(location, markdown).getTitle(fileArgument);
        } catch (Exception ignored) {
            return this.previewTitleFor(fileArgument);
        }
    }

    private void appendPreviewDirectoryLabels(List<LabelEntry> target, PreviewDirectoryNode directory) {
        if (directory.indexDocument != null) {
            target.add(this.toPreviewLabel(directory.indexDocument, 1));
        } else {
            target.add(new LabelEntry(null, null, 1, Component.literal(this.previewDirectoryTitle(directory.name)), false));
        }

        directory.documents.sort(Comparator.comparing(PreviewDocument::fileArgument));
        for (PreviewDocument document : directory.documents) {
            target.add(this.toPreviewLabel(document, 2));
        }

        for (PreviewDirectoryNode childDirectory : directory.children.values()) {
            if (childDirectory.indexDocument != null) {
                target.add(this.toPreviewLabel(childDirectory.indexDocument, 2));
            }
        }
    }

    private LabelEntry toPreviewLabel(PreviewDocument document, int level) {
        return new LabelEntry(document.fileArgument, document.location, level, Component.literal(document.title), true);
    }

    private String previewTitleFor(String fileArgument) {
        int slash = fileArgument.lastIndexOf('/');
        String name = slash >= 0 ? fileArgument.substring(slash + 1) : fileArgument;
        if (AgeratumConstants.Guide.INDEX_FILE.equalsIgnoreCase(name)) {
            String directory = slash >= 0 ? fileArgument.substring(0, slash) : AgeratumConstants.Guide.INDEX_FILE;
            int dirSlash = directory.lastIndexOf('/');
            String dirName = dirSlash >= 0 ? directory.substring(dirSlash + 1) : directory;
            return this.previewDirectoryTitle(dirName);
        }
        return this.previewDirectoryTitle(name);
    }

    private String previewDirectoryTitle(String name) {
        String normalized = name.replace('_', ' ').replace('-', ' ').trim();
        if (normalized.isBlank()) {
            return "INDEX";
        }
        String[] split = normalized.split("\\s+");
        StringBuilder builder = new StringBuilder(normalized.length());
        for (int i = 0; i < split.length; i++) {
            String part = split[i];
            if (part.isEmpty()) {
                continue;
            }
            if (i > 0 && !builder.isEmpty()) {
                builder.append(' ');
            }
            builder.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                builder.append(part.substring(1));
            }
        }
        return builder.toString();
    }

    private void appendDirectoryLabels(List<LabelEntry> target, GuideDocumentCache.NavigationDirectory directory) {
        if (this.panelView != null) { this.appendLayoutDirectory(target, directory, 1); return; }
        GuideDocumentCache.NavigationDocument indexDocument = directory.indexDocument();
        if (indexDocument != null) {
            target.add(new LabelEntry(
                indexDocument.fileArgument(),
                indexDocument.location(),
                1,
                Component.literal(indexDocument.title()),
                true,
                parseHexColor(indexDocument.color())
            ));
        } else {
            String name = directory.name();
            MutableComponent component = Component.translatableWithFallback(
                directory.namespace() + "ageratum.directory" + name.toLowerCase(
                    Locale.ROOT) + ".label", name.toUpperCase(Locale.ROOT)
            );
            target.add(new LabelEntry(null, null, 1, component, false));
        }

        for (GuideDocumentCache.NavigationDocument document : directory.documents()) {
            target.add(new LabelEntry(
                document.fileArgument(),
                document.location(),
                2,
                Component.literal(document.title()),
                true,
                parseHexColor(document.color())
            ));
        }

        // 仅展开到二级：子目录只在其含 index.md 时显示为二级可点击项。
        for (GuideDocumentCache.NavigationDirectory childDirectory : directory.children()) {
            GuideDocumentCache.NavigationDocument childIndex = childDirectory.indexDocument();
            if (childIndex != null) {
                target.add(new LabelEntry(
                    childIndex.fileArgument(),
                    childIndex.location(),
                    2,
                    Component.literal(childIndex.title()),
                    true,
                    parseHexColor(childIndex.color())
                ));
            }
        }
    }

    private void appendLayoutDirectory(List<LabelEntry> target, GuideDocumentCache.NavigationDirectory directory, int depth) {
        var index = directory.indexDocument();
        target.add(index == null ? new LabelEntry(null, null, depth, Component.literal(directory.name()), false)
            : new LabelEntry(index.fileArgument(), index.location(), depth, Component.literal(index.title()), true, parseHexColor(index.color())));
        for (var document : directory.documents()) {
            if (index != null && document.location().equals(index.location())) continue;
            target.add(new LabelEntry(document.fileArgument(), document.location(), depth + 1,
                Component.literal(document.title()), true, parseHexColor(document.color())));
        }
        for (var child : directory.children()) this.appendLayoutDirectory(target, child, depth + 1);
    }

    private boolean tryOpenLabelAt(double mouseX, double mouseY) {
        int relMouseX = (int) Math.floor(mouseX - this.leftPos);
        if (relMouseX >= this.getContentStartX()) return false;
        int relMouseY = (int) Math.floor(mouseY - this.topPos);
        int start = this.labelScrollRows;
        int end = Math.min(this.getVisibleLabelCount(), start + this.getLabelVisibleRows());
        for (int index = start; index < end; index++) {
            int row = index - start;
            int entryIndexInFull = this.visibleLabelIndices.get(index);
            LabelEntry entry = this.labelEntries.get(entryIndexInFull);
            int originX = this.getLabelBaseX() + (entry.level == 2 ? LABEL_LEVEL2_INDENT : 0);
            int originY = this.getLabelStartY() + row * this.getLabelRowOffset();
            if (this.mouseInRange(originX, originY, this.labelWidth, this.labelHeight, relMouseX, relMouseY)) {
                // Shift+左键 → 切换父标签折叠状态
                if (hasShiftDown() && entry.level == 1 && this.labelGroupHasChildren(entryIndexInFull)) {
                    this.toggleLabelGroup(entryIndexInFull);
                    return true;
                }
                // 普通左键 → 跳转页面
                if (!entry.clickable || entry.location == null) {
                    return false;
                }
                List<Identifier> breadCrumbs = this.breadCrumbs;
                if (AgeratumClient.CONFIG.breadCrumbsHasLabel && !entry.location.equals(this.documentLocation)) {
                    breadCrumbs = new ArrayList<>(this.breadCrumbs);
                    breadCrumbs.add(this.documentLocation);
                    breadCrumbs = List.copyOf(breadCrumbs);
                }
                // GitHub 远程指南标签：从本地仓库文件打开
                if (dev.anvilcraft.resource.ageratum.client.feat.github.GitHubAssetResolver.isGitHubLocation(entry.location)) {
                    return this.openGitHubLabel(entry.location, breadCrumbs);
                }
                return AgeratumClient.openGuideOnClient(entry.location, breadCrumbs);
            }
        }
        return false;
    }

    /**
     * 将侧边标签栏滚动到当前文档对应的标签位置。
     *
     * <p>如果当前文档所属的父标签组处于折叠状态，会自动展开该组。</p>
     */
    boolean openLayoutLabel(int index, boolean fold) {
        LabelEntry entry = this.labelEntries.get(index);
        if (this.labelGroupHasChildren(index) && (fold || hasShiftDown() || !entry.clickable)) {
            this.toggleLabelGroup(index);
            return true;
        }
        if (!entry.clickable || entry.location == null) return false;
        List<Identifier> history = this.breadCrumbs;
        if (AgeratumClient.CONFIG.breadCrumbsHasLabel && !entry.location.equals(this.documentLocation)) {
            history = new ArrayList<>(history); history.add(this.documentLocation); history = List.copyOf(history);
        }
        if (dev.anvilcraft.resource.ageratum.client.feat.github.GitHubAssetResolver.isGitHubLocation(entry.location))
            return this.openGitHubLabel(entry.location, history);
        return AgeratumClient.openGuideOnClient(entry.location, history);
    }

    private void scrollLabelToCurrentDocument() {
        int fullIndex = this.findCurrentDocumentLabelIndex();
        if (fullIndex < 0) {
            return;
        }
        // Expand all ancestors for a nested panel tree.
        if (this.panelView != null) {
            for (int ancestor = this.findParentGroupIndex(fullIndex); ancestor >= 0; ancestor = this.findParentGroupIndex(ancestor))
                this.collapsedLabelGroups.remove(ancestor);
            this.rebuildVisibleLabelIndices();
            this.maxLabelScrollRows = Math.max(0, this.getVisibleLabelCount() - this.getLabelVisibleRows());
        }
        // 如果父组被折叠，先展开
        int parentIndex = this.findParentGroupIndex(fullIndex);
        if (parentIndex >= 0 && this.collapsedLabelGroups.contains(parentIndex)) {
            this.collapsedLabelGroups.remove(parentIndex);
            this.rebuildVisibleLabelIndices();
            this.maxLabelScrollRows = Math.max(0, this.getVisibleLabelCount() - this.getLabelVisibleRows());
        }
        // 找到当前文档在可见列表中的位置
        int visibleIndex = this.visibleLabelIndices.indexOf(fullIndex);
        if (visibleIndex < 0) {
            return;
        }
        // 滚动使当前标签可见（尽量放在可视区域中间偏上位置）
        int visibleRows = this.getLabelVisibleRows();
        int targetScroll = Math.max(0, visibleIndex - visibleRows / 3);
        this.labelScrollRows = Math.clamp(targetScroll, 0, this.maxLabelScrollRows);
    }

    /**
     * 在 labelEntries 中查找当前文档对应的标签索引。
     */
    private int findCurrentDocumentLabelIndex() {
        String currentFile = this.getCurrentFileArgument();
        for (int i = 0; i < this.labelEntries.size(); i++) {
            LabelEntry entry = this.labelEntries.get(i);
            if (entry.fileArgument != null && entry.fileArgument.equals(currentFile)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * 查找给定标签索引所属的父标签组（level==1）索引。
     */
    private int findParentGroupIndex(int childIndex) {
        if (this.panelView != null) {
            int level = this.labelEntries.get(childIndex).level;
            for (int i = childIndex - 1; i >= 0; i--) if (this.labelEntries.get(i).level < level) return i;
            return -1;
        }
        // 如果 childIndex 本身是 level==1，则无父组
        if (this.labelEntries.get(childIndex).level == 1) {
            return -1;
        }
        for (int i = childIndex - 1; i >= 0; i--) {
            if (this.labelEntries.get(i).level == 1) {
                return i;
            }
        }
        return -1;
    }

    /**
     * 查找需要固定在顶部的父标签索引。
     *
     * <p>当当前页面是 level==2 的子标签，且其父标签已滚出可视范围时，
     * 返回父标签在 labelEntries 中的索引；否则返回 -1。</p>
     */
    int findPinnedParentIndex() {
        if (this.panelView != null) {
            int active = this.findCurrentDocumentLabelIndex();
            if (active < 0) return -1;
            int parent = this.findParentGroupIndex(active);
            int visible = this.visibleLabelIndices.indexOf(parent);
            return parent >= 0 && visible >= 0 && visible < this.labelScrollRows ? parent : -1;
        }
        String currentFile = this.getCurrentFileArgument();
        int activeIndex = -1;
        for (int i = 0; i < this.labelEntries.size(); i++) {
            LabelEntry entry = this.labelEntries.get(i);
            if (entry.fileArgument != null && entry.fileArgument.equals(currentFile)) {
                activeIndex = i;
                break;
            }
        }
        if (activeIndex < 0) {
            return -1;
        }
        LabelEntry activeEntry = this.labelEntries.get(activeIndex);
        if (activeEntry.level != 2) {
            return -1;
        }
        int parentIndex = -1;
        for (int i = activeIndex - 1; i >= 0; i--) {
            if (this.labelEntries.get(i).level == 1) {
                parentIndex = i;
                break;
            }
        }
        if (parentIndex < 0) {
            return -1;
        }
        if (this.visibleLabelIndices.contains(parentIndex)) {
            int visiblePos = this.visibleLabelIndices.indexOf(parentIndex);
            if (visiblePos >= this.labelScrollRows
                && visiblePos < this.labelScrollRows + this.getLabelVisibleRows()) {
                return -1;
            }
        }
        return parentIndex;
    }

    String getCurrentFileArgument() {
        if (AgeratumClient.isPreviewLocation(this.documentLocation)) {
            String path = this.documentLocation.getPath();
            if (path.endsWith(AgeratumConstants.Guide.MARKDOWN_EXTENSION)) {
                path = path.substring(0, path.length() - AgeratumConstants.Guide.MARKDOWN_EXTENSION.length());
            }
            return path;
        }
        if (dev.anvilcraft.resource.ageratum.client.feat.github.GitHubAssetResolver.isGitHubLocation(this.documentLocation)) {
            // 格式：<user>/<repo>/<root>/ageratum/<lang>/<file>.md → 返回 <file>（相对 ageratum/<lang>）
            String path = this.documentLocation.getPath();
            int ageratumIndex = path.indexOf("/ageratum/");
            if (ageratumIndex < 0) {
                return "";
            }
            String relative = path.substring(ageratumIndex + "/ageratum/".length());
            int languageSlash = relative.indexOf('/');
            if (languageSlash >= 0) {
                relative = relative.substring(languageSlash + 1);
            }
            if (relative.endsWith(AgeratumConstants.Guide.MARKDOWN_EXTENSION)) {
                relative = relative.substring(0, relative.length() - AgeratumConstants.Guide.MARKDOWN_EXTENSION.length());
            }
            return relative;
        }
        String normalizedLanguage = this.currentLanguageCode.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        String expectedPrefix = AgeratumConstants.Guide.ROOT_FOLDER + "/" + normalizedLanguage + "/";
        String path = this.documentLocation.getPath();
        if (!path.startsWith(expectedPrefix)) {
            return "";
        }
        String relative = path.substring(expectedPrefix.length());
        if (relative.endsWith(AgeratumConstants.Guide.MARKDOWN_EXTENSION)) {
            relative = relative.substring(0, relative.length() - AgeratumConstants.Guide.MARKDOWN_EXTENSION.length());
        }
        return relative;
    }

    private boolean tryOpenLinkedGuide(@Nullable String rawTarget) {
        if (rawTarget == null || rawTarget.isBlank()) {
            return false;
        }
        String target = rawTarget.trim();
        String anchor = null;
        int anchorIndex = target.indexOf('#');
        if (anchorIndex >= 0) {
            anchor = target.substring(anchorIndex + 1).trim();
            target = target.substring(0, anchorIndex).trim();
        }

        // 仅锚点（如 #section）直接在当前页面内定位。
        if (target.isEmpty()) {
            return anchor != null && this.tryScrollToAnchor(anchor);
        }

        // GitHub 远程指南：解析为本地仓库文件
        if (dev.anvilcraft.resource.ageratum.client.feat.github.GitHubAssetResolver.isGitHubLocation(this.documentLocation)) {
            return this.tryOpenGitHubLinkedGuide(target, anchor);
        }

        String lowerTarget = target.toLowerCase(Locale.ROOT);
        //noinspection HttpUrlsUsage
        if (lowerTarget.startsWith("http://") || lowerTarget.startsWith("https://") || lowerTarget.startsWith("mailto:")) {
            return false;
        }

        ResourceManager resourceManager = this.minecraft.getResourceManager();
        Identifier parsed = Identifier.tryParse(target);
        if (target.contains(":") && parsed == null) {
            return false;
        }

        Optional<Identifier> resolved;
        if (parsed != null && target.contains(":")) {
            if (AgeratumClient.isPreviewLocation(parsed)) {
                resolved = this.resolvePreviewLocation(parsed.getPath(), false);
            } else {
                // 显式 namespace: 优先视为文档 fileArgument；若是完整资源路径则直接打开。
                if (parsed.getPath().startsWith(AgeratumConstants.Guide.ROOT_FOLDER + "/") && parsed.getPath()
                    .endsWith(AgeratumConstants.Guide.MARKDOWN_EXTENSION)) {
                    List<Identifier> breadCrumbs = this.breadCrumbs;
                    if (!parsed.equals(this.documentLocation)) {
                        breadCrumbs = new ArrayList<>(this.breadCrumbs);
                        breadCrumbs.add(this.documentLocation);
                        breadCrumbs = List.copyOf(breadCrumbs);
                    }
                    return AgeratumClient.openGuideOnClient(parsed, anchor, breadCrumbs);
                }
                resolved = GuideDocumentLoader.resolveExistingLocation(
                    resourceManager,
                    parsed.getNamespace(),
                    this.currentLanguageCode,
                    parsed.getPath()
                );
            }
        } else {
            resolved = this.resolveLocationWithoutNamespace(resourceManager, target);
        }

        ArrayList<Identifier> breadCrumbs = new ArrayList<>(this.breadCrumbs);
        breadCrumbs.add(this.documentLocation);
        if (resolved.isPresent() && resolved.get().equals(this.documentLocation)) {
            return anchor == null || this.tryScrollToAnchor(anchor);
        }
        return resolved.isPresent() && AgeratumClient.openGuideOnClient(
            resolved.get(),
            anchor,
            resolved.get().equals(this.documentLocation) ? this.breadCrumbs : List.copyOf(breadCrumbs)
        );
    }

    /**
     * 打开 GitHub 远程指南中的链接目标（相对路径或 {@code namespace:path}）。
     *
     * <p>若目标指向 {@code .md} 文档则读取并打开；否则尝试作为资源解析，
     * 解析失败返回 {@code false}。</p>
     */
    private boolean tryOpenGitHubLinkedGuide(String target, @Nullable String anchor) {
        var state = dev.anvilcraft.resource.ageratum.client.feat.github.GitHubRepoCache.getActiveState(this.documentLocation);
        if (state == null) {
            return false;
        }

        // 1) 先按文档解析：目标可能是相对文档路径（含/不含 .md 后缀）
        Path documentFile = dev.anvilcraft.resource.ageratum.client.feat.github.GitHubAssetResolver.resolveDocument(
            state,
            this.documentLocation,
            target
        );
        if (documentFile != null) {
            return this.openGitHubDocument(state, documentFile, target, anchor);
        }

        // 2) 按资源解析（图片等）：存在则返回 true（不打开新页面）
        Path assetFile = dev.anvilcraft.resource.ageratum.client.feat.github.GitHubAssetResolver.resolve(
            state,
            this.documentLocation,
            target
        );
        return assetFile != null;
    }

    private boolean openGitHubDocument(
        dev.anvilcraft.resource.ageratum.client.feat.github.GitHubRepoCache.RepoState state,
        Path documentFile,
        String target,
        @Nullable String anchor
    ) {
        try {
            String markdown = java.nio.file.Files.readString(documentFile, StandardCharsets.UTF_8);
            // 目标文档位置：github:<user>/<repo>/<root>/<relative to resourceRoot>（小写化展示）
            String relativeToRoot;
            try {
                relativeToRoot = state.resourceRoot().relativize(documentFile).toString().replace('\\', '/');
            } catch (Exception exception) {
                relativeToRoot = target;
            }
            Identifier targetLocation = dev.anvilcraft.resource.ageratum.client.feat.github.GitHubGuideSource.toDisplayLocation(
                this.githubUri(),
                relativeToRoot
            );
            dev.anvilcraft.resource.ageratum.client.feat.github.GitHubRepoCache.registerActiveState(targetLocation, state);
            MDDocument parsed = new MarkdownParser().parseDocument(targetLocation, markdown);
            List<Identifier> breadCrumbs = new ArrayList<>(this.breadCrumbs);
            breadCrumbs.add(this.documentLocation);
            GuideScreen screen = new GuideScreen(targetLocation, parsed, List.copyOf(breadCrumbs), false);
            screen.setAnchor(anchor);
            this.minecraft.gui.setScreen(screen);
            return true;
        } catch (Exception exception) {
            return false;
        }
    }

    /**
     * 打开 GitHub 远程指南的侧边标签目标文档。
     */
    private boolean openGitHubLabel(Identifier targetLocation, List<Identifier> breadCrumbs) {
        var state = dev.anvilcraft.resource.ageratum.client.feat.github.GitHubRepoCache.getActiveState(this.documentLocation);
        if (state == null) {
            return false;
        }
        String path = targetLocation.getPath();
        int ageratumIndex = path.indexOf("/ageratum/");
        if (ageratumIndex >= 0) {
            path = path.substring(ageratumIndex + "/ageratum/".length());
        }
        // path 形如 <lang>/<file>.md：去掉语言前缀，交给 resolveDocument 做语言回退
        String fileArgument = path;
        int languageSlash = path.indexOf('/');
        if (languageSlash >= 0) {
            fileArgument = path.substring(languageSlash + 1);
        }
        Path documentFile = dev.anvilcraft.resource.ageratum.client.feat.github.GitHubAssetResolver.resolveDocument(
            state,
            targetLocation,
            fileArgument
        );
        if (documentFile == null) {
            return false;
        }
        return this.openGitHubDocument(state, documentFile, fileArgument, null);
    }

    /**
     * 从活动状态重建当前 github 源文档的 URI。
     */
    @Nullable
    private GitHubDocUri githubUri() {
        var state = dev.anvilcraft.resource.ageratum.client.feat.github.GitHubRepoCache.getActiveState(this.documentLocation);
        if (state == null) {
            return null;
        }
        String rootRelative = state.resourceRoot().equals(state.root())
                              ? ""
                              : dev.anvilcraft.resource.ageratum.client.feat.github.GitHubRepoCache
                                  .relativizeRoot(state);
        return new GitHubDocUri(
            state.user(),
            state.repo(),
            rootRelative,
            state.commit()
        );
    }

    /**
     * 若当前页面带有待处理锚点，则在初始化阶段滚动到目标标题。
     */
    private void tryScrollToPendingAnchor() {
        if (this.pendingAnchor == null || this.pendingAnchor.isBlank()) {
            return;
        }
        String anchor = this.pendingAnchor;
        this.pendingAnchor = null;
        this.tryScrollToAnchor(anchor);
    }

    /**
     * 将内容滚动到给定锚点对应的标题位置。
     *
     * @return 找到锚点并完成滚动时返回 {@code true}
     */
    private boolean tryScrollToAnchor(String anchor) {
        int targetOrdinal = HeadingAnchor.ordinal(anchor);
        String normalizedAnchor = HeadingAnchor.fromFragment(anchor);
        if (normalizedAnchor.isEmpty()) {
            return false;
        }

        int ordinal = 0;
        for (MDComponentEntry entry : this.componentEntries) {
            if (entry.component instanceof MDHeaderComponent header) {
                String headingText = header.getText().getString(Component.STRING_SIZE_LIMIT);
                boolean sourceHeading = header.isSourceHeading() && !headingText.trim().isEmpty();
                if (sourceHeading) ordinal++;
                boolean matches = targetOrdinal == 0
                    ? this.matchesAnchor(normalizedAnchor, headingText) : sourceHeading && ordinal == targetOrdinal;
                if (matches) {
                    this.contentScroll = Math.clamp(entry.top, 0.0f, this.maxContentScroll);
                    return true;
                }
            }
        }
        return false;
    }

    private boolean matchesAnchor(String normalizedAnchor, String headingText) {
        if (headingText.isBlank()) {
            return false;
        }
        String normalizedHeading = HeadingAnchor.fromTitle(headingText);
        if (normalizedAnchor.equals(normalizedHeading)) {
            return true;
        }
        return normalizedAnchor.equals(headingText.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * 省略 namespace 时的文档解析顺序：
     * 1) 当前文档同目录
     * 2) 当前 namespace 根目录
     * 3) ageratum namespace 根目录
     */
    private Optional<Identifier> resolveLocationWithoutNamespace(ResourceManager resourceManager, String rawTarget) {
        if (AgeratumClient.isPreviewLocation(this.documentLocation)) {
            Optional<Identifier> previewResolved = this.resolvePreviewLocation(rawTarget, true);
            if (previewResolved.isPresent()) {
                return previewResolved;
            }
        }

        String normalizedTarget = rawTarget.replace('\\', '/').trim();
        if (normalizedTarget.isEmpty()) {
            return Optional.empty();
        }

        String currentDir = this.getCurrentDirectoryPath();
        String inCurrentDir = RelativePathResolver.resolveWithinBase(currentDir, normalizedTarget);
        Optional<Identifier> currentDirResolved = GuideDocumentLoader.resolveExistingLocation(
            resourceManager,
            this.documentLocation.getNamespace(),
            this.currentLanguageCode,
            inCurrentDir
        );
        if (currentDirResolved.isPresent()) {
            return currentDirResolved;
        }

        String inNamespaceRoot = RelativePathResolver.resolveWithinBase("", normalizedTarget);
        Optional<Identifier> namespaceRootResolved = GuideDocumentLoader.resolveExistingLocation(
            resourceManager,
            this.documentLocation.getNamespace(),
            this.currentLanguageCode,
            inNamespaceRoot
        );
        if (namespaceRootResolved.isPresent()) {
            return namespaceRootResolved;
        }

        return GuideDocumentLoader.resolveExistingLocation(resourceManager, Ageratum.MOD_ID, this.currentLanguageCode, inNamespaceRoot);
    }

    private Optional<Identifier> resolvePreviewLocation(String rawTarget, boolean resolveRelative) {
        String normalizedTarget = rawTarget.replace('\\', '/').trim();
        if (normalizedTarget.isEmpty()) {
            return Optional.empty();
        }

        if (resolveRelative) {
            String currentDir = this.getCurrentDirectoryPath();
            String inCurrentDir = RelativePathResolver.resolveWithinBase(currentDir, normalizedTarget);
            Optional<Identifier> inCurrentDirLocation = this.tryResolvePreviewDocument(inCurrentDir);
            if (inCurrentDirLocation.isPresent()) {
                return inCurrentDirLocation;
            }
        }

        String inRoot = RelativePathResolver.resolveWithinBase("", normalizedTarget);
        return this.tryResolvePreviewDocument(inRoot);
    }

    private Optional<Identifier> tryResolvePreviewDocument(String candidate) {
        Identifier direct = AgeratumClient.toPreviewLocation(candidate);
        if (Files.isRegularFile(AgeratumClient.resolvePreviewDocumentPath(direct))) {
            return Optional.of(direct);
        }
        Identifier index = AgeratumClient.toPreviewLocation(candidate + "/index");
        if (Files.isRegularFile(AgeratumClient.resolvePreviewDocumentPath(index))) {
            return Optional.of(index);
        }
        return Optional.empty();
    }

    private String getCurrentDirectoryPath() {
        String currentFile = this.getCurrentFileArgument();
        int slash = currentFile.lastIndexOf('/');
        if (slash < 0) {
            return "";
        }
        return currentFile.substring(0, slash);
    }

    private String getClientLanguageCode(Minecraft minecraft) {
        try {
            return minecraft.getLanguageManager().getSelected();
        } catch (RuntimeException exception) {
            return GuideDocumentLoader.DEFAULT_LANGUAGE_CODE;
        }
    }

    /**
     * 判断鼠标是否在指定矩形范围内。
     *
     * @param originX 矩形左边 X
     * @param originY 矩形上边 Y
     * @param width   矩形宽度
     * @param height  矩形高度
     * @param mouseX  鼠标 X
     * @param mouseY  鼠标 Y
     * @return 在范围内返回 {@code true}
     */
    private boolean mouseInRange(int originX, int originY, int width, int height, int mouseX, int mouseY) {
        return mouseX >= originX && mouseX <= originX + width && mouseY >= originY && mouseY <= originY + height;
    }

    /**
     * 绘制 Markdown 内容区域，使用 scissor 裁剪防止内容溢出书页边界。
     *
     * <p>流程：
     * <ol>
     *   <li>更新最大滚动量并约束当前滚动量</li>
     *   <li>开启 scissor 裁剪</li>
     *   <li>对每个 {@link MDComponent} 依次偏移并渲染</li>
     *   <li>关闭 scissor</li>
     * </ol>
     * </p>
     *
     * @param guiGraphics 绘制上下文
     * @param mouseX      相对于页面左上角的鼠标 X
     * @param mouseY      相对于页面左上角的鼠标 Y
     */
    private void extractContentRenderState(GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        this.updateScrollBounds();
        if (!this.pageMounted) {
            return;
        }
        if (this.contentScrollbar.contains(mouseX, mouseY) || this.contentScrollbar.dragging()) {
            mouseX = HIDDEN_POINTER;
            mouseY = HIDDEN_POINTER;
        }
        int contentX = this.getContentStartX();
        int contentY = this.getContentStartY();
        int contentWidth = this.getContentWidth();
        guiGraphics.enableScissor(contentX, contentY, contentX + contentWidth, contentY + this.getContentHeight());
        Matrix3x2fStack pose = guiGraphics.pose();
        pose.pushMatrix();
        float contentTop = contentY - this.contentScroll;
        MDRenderContext rootContext = new MDRenderContext(
            null,
            this.minecraft,
            guiGraphics,
            new ArrayList<>(),
            this.width,
            this.height,
            this.width,
            Integer.MAX_VALUE,
            Math.round(mouseX),
            Math.round(mouseY),
            contentX,
            Math.round(contentTop),
            1.0f,
            this.leftPos,
            this.topPos,
            new ArrayList<>(),
            this.layout
        );
        String nearestAnchor = null;
        int nearestAnchorOffsetY = Integer.MAX_VALUE;
        try {
            for (MDComponentEntry entry : this.componentEntries) {
                if (!entry.attached) {
                    break;
                }
                float entryY = contentTop + entry.top;
                int absOffsetY = Math.abs(Math.round(entryY));
                if (entry.component instanceof MDHeaderComponent header && absOffsetY < nearestAnchorOffsetY) {
                    nearestAnchorOffsetY = absOffsetY;
                    nearestAnchor = header.getText().getString(Component.STRING_SIZE_LIMIT);
                }
                boolean legacy = entry.interactive == null;
                pose.pushMatrix();
                try {
                    pose.translate(contentX, entryY);
                    entry.extractRenderState(rootContext.child(
                        entry.width,
                        legacy ? Integer.MAX_VALUE : entry.height,
                        (float) ((legacy ? Math.round(mouseX) : mouseX) - contentX),
                        (float) ((legacy ? Math.round(mouseY) : mouseY) - entryY),
                        contentX,
                        Math.round(entryY),
                        (float) this.scale
                    ));
                } finally {
                    pose.popMatrix();
                }
            }
        } finally {
            pose.popMatrix();
            guiGraphics.disableScissor();
        }
        if (this.pageMounted) {
            this.theNearestAnchor = nearestAnchor;
            rootContext.extractTooltipRenderState();
            rootContext.onEnd(this);
        }
    }

    public void onShare() {
        StringBuilder path = new StringBuilder();
        String[] split = this.documentLocation.getPath().split("/");
        for (int i = 2; i < split.length; i++) {
            if (i != 2) {
                path.append("/");
            }
            path.append(split[i]);
        }
        Identifier location = Identifier.fromNamespaceAndPath(this.documentLocation.getNamespace(), path.toString());
        ClientPacketDistributor.sendToServer(new ShareGuidePayload(
            location,
            Objects.requireNonNullElse(this.theNearestAnchor, ""),
            AgeratumClient.CONFIG.shareGuideOnlyInTeam
        ));
    }

    public float getBgImageScale() {
        return (float) this.imageWidth / GUIDE_IMAGE_WIDTH;
    }

    public float getLabelImageScale() {
        return (float) this.labelWidth / LABEL_IMAGE_WIDTH;
    }

    public int getLabelVisibleRows() {
        if (this.layoutGeometry != null) return this.panelView.treeRows();
        int rows = (int) Math.floor((double) (this.getContentHeight() + MIN_LABEL_ROW_MARGIN) / (this.labelHeight + MIN_LABEL_ROW_MARGIN));
        return Math.max(1, rows);
    }

    public int getLabelRowSpacing() {
        int spacing = (int) Math.floor(((double) this.getContentHeight() / this.getLabelVisibleRows()) - this.labelHeight);
        return Math.max(0, spacing);
    }

    public int getLabelRowOffset() {
        return this.labelHeight + this.getLabelRowSpacing();
    }

    public int getContentWidth() {
        int width = this.getContentViewportWidth();
        return this.layout.bool("content.scrollbar.enabled", true)
            ? LayoutScrollbar.contentWidth(width, this.layout.integer("content.scrollbar.width", 6),
                this.layout.integer("content.scrollbar.hit_width", 12)) : width;
    }

    protected int getContentViewportWidth() {
        if (this.layoutGeometry != null) return this.layoutGeometry.content().width();
        return Math.max(1, this.imageWidth - this.getContentStartX() - (int) Math.ceil(this.layout.integer("content.padding.right", 15) * this.getBgImageScale()));
    }

    public int getContentHeight() {
        if (this.layoutGeometry != null) return this.layoutGeometry.content().height();
        return Math.max(1, this.imageHeight - this.getContentStartY() - (int) Math.ceil(this.layout.integer("content.padding.bottom", 18) * this.getBgImageScale()));
    }

    public int getContentStartX() {
        if (this.layoutGeometry != null) return this.layoutGeometry.content().x();
        return (int) Math.ceil(this.layout.integer("content.padding.left", 15) * this.getBgImageScale());
    }

    public int getContentStartY() {
        if (this.layoutGeometry != null) return this.layoutGeometry.content().y();
        return (int) Math.ceil(this.layout.integer("content.padding.top", 18) * this.getBgImageScale());
    }

    /**
     * 重新计算内容总高度并更新 {@link #maxContentScroll}。
     *
     * <p>同时将 {@link #contentScroll} 约束在 [0, maxContentScroll] 范围内，
     * 防止窗口改变大小或内容变化后滚动量越界。</p>
     */
    private void updateScrollBounds() {
        this.syncComponentEntries();
        int top = 0;
        int width = this.getContentWidth();
        int viewportHeight = this.getContentHeight();
        int margin = this.rowsMargin();
        for (MDComponentEntry entry : this.componentEntries) {
            if (!entry.attached) {
                return;
            }
            top += entry.measure(this.minecraft, width, viewportHeight, top) + margin;
            if (!entry.attached) {
                return;
            }
        }
        // 超出可见高度的部分即为最大滚动量
        this.maxContentScroll = Math.max(0, top - viewportHeight);
        this.contentScroll = Math.clamp(this.contentScroll, 0.0f, this.maxContentScroll);
        this.contentScrollbar.update(new LayoutGeometry.Rect(this.getContentStartX(), this.getContentStartY(),
                this.getContentViewportWidth(), viewportHeight),
            this.layout.integer("content.scrollbar.width", 6), this.layout.integer("content.scrollbar.hit_width", 12),
            this.layout.integer("content.scrollbar.min_thumb_height", 12),
            this.layout.bool("content.scrollbar.enabled", true) ? this.maxContentScroll : 0, this.contentScroll);
    }

    private int totalContentHeight() {
        if (this.componentEntries.isEmpty()) {
            return 0;
        }
        MDComponentEntry last = this.componentEntries.getLast();
        return last.top + last.height + this.rowsMargin();
    }

    private void syncComponentEntries() {
        if (!this.pageMounted || this.unmountingComponents) {
            return;
        }
        boolean matches = this.componentEntries.size() == this.parsedComponents.size();
        for (int i = 0; matches && i < this.parsedComponents.size(); i++) {
            matches = this.componentEntries.get(i).component == this.parsedComponents.get(i);
        }
        if (matches) {
            return;
        }
        this.unmountComponents();
        if (!this.pageMounted) {
            return;
        }
        List<MDComponentEntry> entries = new ArrayList<>(this.parsedComponents.size());
        for (int i = 0; i < this.parsedComponents.size(); i++) {
            entries.add(new MDComponentEntry(this, this.parsedComponents.get(i), i));
        }
        this.componentEntries = List.copyOf(entries);
        for (MDComponentEntry entry : entries) {
            if (!entry.attached) {
                break;
            }
            entry.mount();
        }
    }

    private void unmountComponents() {
        if (this.unmountingComponents) {
            return;
        }
        List<MDComponentEntry> previous = this.componentEntries;
        this.componentEntries = List.of();
        this.unmountingComponents = true;
        try {
            for (MDComponentEntry entry : previous) {
                entry.attached = false;
            }
            this.scrollGesture.reset();
            this.hoveredEntry = null;
            this.cancelMouseCapture();
            this.setComponentFocus(null);
            for (MDComponentEntry entry : previous) {
                entry.remove();
            }
        } finally {
            this.unmountingComponents = false;
        }
    }

    private void cancelMouseCapture() {
        MDComponentEntry previous = this.activeMouseEntry;
        this.activeMouseEntry = null;
        this.activeMouseButton = -1;
        if (previous != null && previous.interactive != null) {
            previous.cleanup(previous.interactive::mouseCaptureLost);
        }
    }

    private void extractScrollbarRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        float opacity = this.contentScrollbar.opacity(mouseX, mouseY,
            this.layout.number("content.scrollbar.fade_distance", 48), this.layout.bool("content.scrollbar.auto_hide", true));
        if (opacity <= 0) return;
        this.drawScrollbarPart(graphics, "scrollbar_track", this.contentScrollbar.track(), opacity);
        this.drawScrollbarPart(graphics, "scrollbar_thumb", this.contentScrollbar.thumb(), opacity);
    }

    private void drawScrollbarPart(GuiGraphicsExtractor graphics, String name, LayoutGeometry.Rect bounds, float opacity) {
        LayoutTexture fallback = new LayoutTexture(Identifier.parse("ageratum:textures/gui/guide/light/" + name + ".png"),
            6, 6, 6, 6, 2, 2, 2, 2, name.equals("scrollbar_thumb") ? 0xFF8B7355 : -1);
        this.layout.texture("textures." + name, fallback).draw(graphics,
            bounds.x(), bounds.y(), bounds.width(), bounds.height(), false, opacity);
    }

    @Override
    public void removed() {
        this.pageMounted = false;
        this.unmountComponents();
        this.structureGuiPreview.clear();
        this.contentScrollbar.cancel();
        this.zoomSlider.cancel();
        GuideZoomStore.instance().flush();
        super.removed();
    }

    /**
     * 按给定偏移滚动内容并自动约束到合法范围。
     *
     * @param delta 正值向下滚动，负值向上滚动
     */
    private void scrollBy(float delta) {
        this.contentScroll = Math.clamp(this.contentScroll + delta, 0.0f, this.maxContentScroll);
    }

    /**
     * 判断鼠标是否位于卷轴纸面（屏幕绝对坐标）。
     *
     * @param mouseX 鼠标屏幕 X
     * @param mouseY 鼠标屏幕 Y
     * @return 在内容区域内返回 {@code true}
     */
    private boolean mouseInPageRange(double mouseX, double mouseY) {
        if (this.layoutGeometry != null) {
            return this.layoutGeometry.contentBackground().contains(mouseX - this.leftPos, mouseY - this.topPos);
        }
        return mouseX >= this.leftPos && mouseX <= this.leftPos + this.imageWidth
            && mouseY >= this.topPos && mouseY <= this.topPos + this.imageHeight;
    }

    /** 正文视口的命中区域。 */
    private boolean mouseInContentRange(double mouseX, double mouseY) {
        int contentLeft = this.leftPos + this.getContentStartX();
        int contentTop = this.topPos + this.getContentStartY();
        int contentRight = contentLeft + this.getContentViewportWidth();
        int contentBottom = contentTop + this.getContentHeight();
        return mouseX >= contentLeft && mouseX <= contentRight && mouseY >= contentTop && mouseY <= contentBottom;
    }

    private boolean mouseInLabelRange(double mouseX, double mouseY) {
        if (this.layoutGeometry != null) return this.layoutGeometry.section("tree").contains(mouseX - this.leftPos, mouseY - this.topPos);
        int labelLeft = this.leftPos + this.getLabelBaseX() - LABEL_HOVER_SHIFT;
        int labelRight = this.leftPos + this.getLabelBaseX() + LABEL_LEVEL2_INDENT + this.labelWidth;
        int labelTop = this.topPos + this.getArrowUpY();
        int labelBottom = this.topPos + this.getArrowDownY() + this.labelHeight;
        return mouseX >= labelLeft && mouseX <= labelRight && mouseY >= labelTop && mouseY <= labelBottom;
    }

    private String fitLabelTitle(Component title) {
        String text = title.getString();
        int maxWidth = Math.max(1, this.labelWidth - AgeratumConstants.GuideScreenUI.Positions.LABEL_TEXT_MAX_WIDTH_PADDING);
        if (GuideFont.get().width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int ellipsisWidth = GuideFont.get().width(ellipsis);
        if (ellipsisWidth >= maxWidth) {
            return GuideFont.get().plainSubstrByWidth(text, maxWidth);
        }
        return GuideFont.get().plainSubstrByWidth(text, maxWidth - ellipsisWidth) + ellipsis;
    }

    /**
     * 获取指定组件中某个 Markdown 坐标对应的文本样式。
     *
     * @param component Markdown 组件
     * @param minecraft Minecraft 客户端实例
     * @param mouseX    相对于组件的 X 坐标（Markdown 坐标系）
     * @param mouseY    相对于组件的 Y 坐标（Markdown 坐标系）
     * @return 命中的文本样式；若未命中则返回 {@code null}
     */
    @Nullable
    private Style getStyleAtComponentPosition(MDComponent component, Minecraft minecraft, double mouseX, double mouseY) {
        return component.getStyleAtPosition(minecraft, mouseX, mouseY, this.getContentWidth());
    }

    protected record LabelEntry(
        @Nullable String fileArgument,
        @Nullable Identifier location,
        int level,
        Component title,
        boolean clickable,
        @Nullable Integer color
    ) {
        public LabelEntry(
            @Nullable String fileArgument,
            @Nullable Identifier location,
            int level,
            Component title,
            boolean clickable
        ) {
            this(fileArgument, location, level, title, clickable, null);
        }
    }

    private record ComponentMouseHit(MDComponentEntry entry, double mouseX, double mouseY) {
        MouseButtonEvent localEvent(MouseButtonEvent source) {
            return new MouseButtonEvent(this.mouseX, this.mouseY, source.buttonInfo());
        }
    }

    private static final class PreviewDirectoryNode {
        private final String name;
        private final TreeMap<String, PreviewDirectoryNode> children = new TreeMap<>();
        private final List<PreviewDocument> documents = new ArrayList<>();
        private @Nullable PreviewDocument indexDocument;

        private PreviewDirectoryNode(String name) {
            this.name = name;
        }
    }

    private record PreviewDocument(String fileArgument, String title, Identifier location) {
    }

    private static final class GitHubLabelNode {
        private final String name;
        private final java.util.TreeMap<String, GitHubLabelNode> children = new java.util.TreeMap<>();
        private final List<GitHubLabelDocument> documents = new ArrayList<>();
        private @Nullable GitHubLabelDocument indexDocument;

        private GitHubLabelNode(String name) {
            this.name = name;
        }
    }

    private record GitHubLabelDocument(String fileArgument, String title, Identifier location) {
    }

    /**
     * 将 {@code #RRGGBB} 格式的颜色字符串解析为整数颜色值。
     *
     * @return 颜色值，无效输入时返回 {@code null}
     */
    @Nullable
    private static Integer parseHexColor(@Nullable String color) {
        if (color == null || color.isBlank()) {
            return null;
        }
        String hex = color.trim();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        if (hex.length() != 6) {
            return null;
        }
        try {
            return 0xFF000000 | Integer.parseInt(hex, 16);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /**
     * 折叠所有父标签组（level==1 的标签）。
     */
    private void collapseAllLabelGroups() {
        this.collapsedLabelGroups.clear();
        for (int i = 0; i < this.labelEntries.size(); i++) {
            if (this.labelGroupHasChildren(i)) {
                this.collapsedLabelGroups.add(i);
            }
        }
        this.rebuildVisibleLabelIndices();
    }

    /**
     * 切换指定父标签组的折叠状态。
     */
    void toggleLabelGroup(int groupIndex) {
        if (this.collapsedLabelGroups.remove(groupIndex)) {
            // 已折叠 → 展开
        } else {
            this.collapsedLabelGroups.add(groupIndex);
        }
        this.rebuildVisibleLabelIndices();
        this.calculateLayoutGeometry();
        // 折叠/展开后重新约束滚动范围
        int visibleRows = this.getLabelVisibleRows();
        this.maxLabelScrollRows = Math.max(0, this.visibleLabelIndices.size() - visibleRows);
        this.labelScrollRows = Math.clamp(this.labelScrollRows, 0, this.maxLabelScrollRows);
    }

    /**
     * 根据折叠状态重建可见标签索引列表。
     *
     * <p>规则：level==1 始终可见；level==2 条目仅在其所属父组
     * （前一个最近的 level==1 条目）未被折叠时可见。</p>
     */
    private void rebuildVisibleLabelIndices() {
        if (this.panelView != null) {
            List<Integer> visible = new ArrayList<>();
            int collapsedDepth = Integer.MAX_VALUE;
            for (int index = 0; index < this.labelEntries.size(); index++) {
                int level = this.labelEntries.get(index).level;
                if (level > collapsedDepth) continue;
                visible.add(index);
                collapsedDepth = this.collapsedLabelGroups.contains(index) ? level : Integer.MAX_VALUE;
            }
            this.visibleLabelIndices = List.copyOf(visible);
            return;
        }
        List<Integer> indices = new ArrayList<>();
        boolean currentGroupCollapsed = false;
        for (int i = 0; i < this.labelEntries.size(); i++) {
            LabelEntry entry = this.labelEntries.get(i);
            if (entry.level == 1) {
                currentGroupCollapsed = this.collapsedLabelGroups.contains(i);
                indices.add(i); // level==1 始终可见
            } else if (!currentGroupCollapsed) {
                indices.add(i);
            }
        }
        this.visibleLabelIndices = List.copyOf(indices);
    }

    /**
     * 获取可见标签数量。
     */
    private int getVisibleLabelCount() {
        return this.visibleLabelIndices.size();
    }

    /**
     * 判断 labelEntries 中位于 groupIndex 的 level==1 标签是否拥有子标签。
     */
    boolean labelGroupHasChildren(int groupIndex) {
        if (this.panelView != null) return groupIndex + 1 < this.labelEntries.size()
            && this.labelEntries.get(groupIndex + 1).level > this.labelEntries.get(groupIndex).level;
        if (this.labelEntries.get(groupIndex).level != 1) {
            return false;
        }
        for (int i = groupIndex + 1; i < this.labelEntries.size(); i++) {
            LabelEntry entry = this.labelEntries.get(i);
            if (entry.level == 1) {
                return false; // 遇到下一个 level==1，说明没有子标签
            }
            return true; // 找到 level==2
        }
        return false;
    }

    /**
     * 设置待定位锚点，init() 时会尝试定位。
     */
    public void setAnchor(@Nullable String anchor) {
        this.pendingAnchor = anchor;
    }
}
