package dev.anvilcraft.resource.ageratum.client.feat.markdown.component;

import com.mojang.blaze3d.platform.NativeImage;
import dev.anvilcraft.resource.ageratum.client.AgeratumClient;
import dev.anvilcraft.resource.ageratum.client.constants.AgeratumConstants;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.MDRenderContext;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import javax.annotation.Nullable;

/**
 * 图片组件。
 *
 * <p>支持独占一行的 Markdown 图片语法，图片资源会被映射到
 * {@code textures/} 目录下并按可用区域等比缩放。</p>
 */
@Getter
@Slf4j
public class MDImageComponent extends MDComponent {
    private static final Map<Identifier, Size> IMAGE_SIZE_CACHE = new HashMap<>();
    private static final Map<Identifier, PreviewImageState> PREVIEW_IMAGE_CACHE = new HashMap<>();
    protected final Identifier imageLocation;
    protected final boolean shouldScaleUp;
    protected final boolean enableAlignCenter;
    protected float scale = 1.0f;

    /**
     * 创建图片组件。
     */
    public MDImageComponent(Identifier imageLocation) {
        this(imageLocation, false);
    }

    /**
     * 创建图片组件。
     */
    public MDImageComponent(Identifier imageLocation, boolean shouldScaleUp) {
        this(imageLocation, shouldScaleUp, false);
    }

    /**
     * 创建图片组件。
     */
    public MDImageComponent(Identifier imageLocation, boolean shouldScaleUp, boolean enableAlignCenter) {
        super(FormattedText.EMPTY);
        this.imageLocation = imageLocation;
        this.shouldScaleUp = shouldScaleUp;
        this.enableAlignCenter = enableAlignCenter;
    }

    /**
     * 尝试将一行文本解析为图片组件。
     */
    public static @Nullable MDImageComponent parse(Identifier sourceLocation, String text) {
        Matcher matcher = AgeratumConstants.Patterns.IMAGE_PATTERN.matcher(text);
        if (!matcher.matches()) {
            return MDImageComponent.fallbackParse(sourceLocation, text);
        }
        String namespace = matcher.group(1);
        String file = matcher.group(2).trim().replace('\\', '/');
        while (file.startsWith("/")) {
            file = file.substring(1);
        }
        try {
            if (dev.anvilcraft.resource.ageratum.client.feat.github.GitHubAssetResolver.isGitHubLocation(sourceLocation)) {
                return GitHubImageComponent.of(sourceLocation, file);
            }
            Identifier imageLocation = Identifier.fromNamespaceAndPath(namespace, file).withPrefix("textures/");
            return new MDImageComponent(imageLocation);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    public static @Nullable MDImageComponent fallbackParse(Identifier sourceLocation, String text) {
        Matcher matcher = AgeratumConstants.Patterns.FALLBACK_IMAGE_PATTERN.matcher(text);
        if (!matcher.matches()) {
            return null;
        }
        try {
            // GitHub 源：把原始目标交给解析器做相对/命名空间解析（display path 不可用作目录）
            if (dev.anvilcraft.resource.ageratum.client.feat.github.GitHubAssetResolver.isGitHubLocation(sourceLocation)) {
                return GitHubImageComponent.of(sourceLocation, matcher.group(1));
            }
            String path = getParsedPath(sourceLocation, matcher.group(1));
            return new MDImageComponent(sourceLocation.withPath(path));
        } catch (RuntimeException exception) {
            log.debug(exception.getLocalizedMessage(), exception);
            return null;
        }
    }

    private static String getParsedPath(Identifier sourceLocation, String path) {
        String[] splitPath = path.split("/");
        String locationPath = sourceLocation.getPath();
        LinkedList<String> splitLocationPathList = new LinkedList<>(List.of(locationPath.split("/")));
        splitLocationPathList.pollLast();
        for (String pat : splitPath) {
            if (".".equals(pat)) continue;
            if ("..".equals(pat)) {
                splitLocationPathList.pollLast();
                continue;
            }
            splitLocationPathList.add(pat);
        }
        StringBuilder pathBuilder = new StringBuilder();
        splitLocationPathList.forEach(str -> {
            pathBuilder.append(str);
            pathBuilder.append("/");
        });
        pathBuilder.deleteCharAt(pathBuilder.length() - 1);
        return pathBuilder.toString();
    }

    /**
     * 按缩放后的尺寸渲染图片。
     */
    @Override
    public void extractRenderState(
        MDRenderContext context
    ) {
        Minecraft minecraft = context.minecraft();
        int maxX = context.maxX();
        int maxY = context.maxY();
        float mouseX = context.mouseX();
        float mouseY = context.mouseY();
        GuiGraphicsExtractor guiGraphics = context.graphics();
        Size size = this.resolveSize(minecraft);
        Size renderSize = this.computeRenderSize(size, maxX, maxY);
        if (renderSize.width() <= 0 || renderSize.height() <= 0) {
            return;
        }
        Matrix3x2fStack pose = guiGraphics.pose();
        pose.pushMatrix();
        if (this.enableAlignCenter) {
            float translateX = (maxX - renderSize.width()) / 2.0f;
            pose.translate(translateX, 0);
            mouseX -= translateX;
        }
        pose.scale(renderSize.scale(), renderSize.scale());
        this.extractContentRenderState(context, size, mouseX / renderSize.scale(), mouseY / renderSize.scale());
        pose.popMatrix();
    }

    protected void extractContentRenderState(MDRenderContext context, Size size, float mouseX, float mouseY) {
        GuiGraphicsExtractor guiGraphics = context.graphics();
        Identifier image = this.getImageLocation();
        String prefix = "textures/gui/component/";
        if (image.getNamespace().equals("ageratum") && image.getPath().startsWith(prefix)
            && image.getPath().endsWith(".png")) {
            String name = image.getPath().substring(prefix.length(), image.getPath().length() - 4);
            context.layout().componentTexture(Identifier.fromNamespaceAndPath("ageratum", "recipe_" + name),
                dev.anvilcraft.resource.ageratum.client.layout.LayoutTexture.of(
                    image, size.width(), size.height(), size.width(), size.height()))
                .draw(guiGraphics, 0, 0, size.width(), size.height(), false);
            return;
        }
        this.innerBlit(guiGraphics, this.getImageLocation(), size.width(), size.height(), size.width(), size.height());
    }

    private static final java.util.Map<Identifier, TextureResources> DYNAMIC_TEXTURES = new java.util.concurrent.ConcurrentHashMap<>();

    public static void registerDynamicTexture(Minecraft minecraft, Identifier location, String label, NativeImage image) {
        TextureResources resources = TextureResources.from2dImage(() -> label, image);
        minecraft.getTextureManager().registerProvider(location, new ExternalTextureProvider(resources));
        TextureResources previous = DYNAMIC_TEXTURES.put(location, resources);
        if (previous != null) {
            previous.close();
        }
    }

    protected void innerBlit(
        GuiGraphicsExtractor guiGraphics,
        Identifier atlasLocation,
        int width,
        int height,
        int textureWidth,
        int textureHeight
    ) {
        TextureHandle texture = Minecraft.getInstance().getTextureManager().getTexture(atlasLocation);
        float minU = ((float) 0.0 + 0.0F) / (float) textureWidth;
        float maxU = ((float) 0.0 + (float) width) / (float) textureWidth;
        float minV = (0.0F + 0.0F) / (float) textureHeight;
        float maxV = (0.0F + (float) height) / (float) textureHeight;
        guiGraphics.submitGuiElementRenderState(new BlitRenderState(
            GuiPipeline.TEXTURED,
            TextureSetup.singleTexture(texture.textureView(), texture.sampler()),
            new Matrix3x2f(guiGraphics.pose()),
            0,
            0,
            width,
            height,
            minU,
            maxU,
            minV,
            maxV,
            0xFFFFFFFF,
            guiGraphics.peekScissorStack()
        ));
//        RenderSystem.enableBlend();
//        RenderSystem.setShaderTexture(0, atlasLocation);
//        RenderSystem.setShader(GameRenderer::getPositionTexShader);
//        Matrix4f matrix4f = guiGraphics.pose().last().pose();
//        BufferBuilder bufferbuilder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
//        bufferbuilder.addVertex(matrix4f, (float) 0, (float) 0, (float) 0).setUv(minU, minV);
//        bufferbuilder.addVertex(matrix4f, (float) 0, (float) height, (float) 0).setUv(minU, maxV);
//        bufferbuilder.addVertex(matrix4f, (float) width, (float) height, (float) 0).setUv(maxU, maxV);
//        bufferbuilder.addVertex(matrix4f, (float) width, (float) 0, (float) 0).setUv(maxU, minV);
//        BufferUploader.drawWithShader(bufferbuilder.buildOrThrow());
//        RenderSystem.disableBlend();
    }

    @Override
    public int getPreferredWidth(Minecraft minecraft, int maxX, int maxY) {
        Size size = this.resolveSize(minecraft);
        return this.computeRenderSize(size, maxX, maxY).width();
    }

    /**
     * 返回图片在目标区域中的渲染高度。
     */
    @Override
    public int getHeight(Minecraft minecraft, int maxX, int maxY) {
        Size size = this.resolveSize(minecraft);
        return this.computeRenderSize(size, maxX, maxY).height();
    }

    protected boolean shouldScaleUp() {
        return this.shouldScaleUp;
    }

    /**
     * 在可用宽高约束下计算等比缩放后的尺寸。
     */
    protected Size computeRenderSize(Size source, int maxX, int maxY) {
        float scale = computeScale(source, maxX, maxY);
        this.scale = scale;
        int width = Math.max(1, Math.round(source.width() * scale));
        int height = Math.max(1, Math.round(source.height() * scale));
        return new Size(width, height, scale);
    }

    protected float computeScale(Size source, int maxX, int maxY) {
        int availableWidth = Math.max(1, maxX);
        // maxY <= 0 means "unbounded" (no vertical constraint).
        int availableHeight = maxY <= 0 ? Integer.MAX_VALUE : maxY;
        float scale = Math.min((float) availableWidth / source.width(), (float) availableHeight / source.height());
        if (!this.shouldScaleUp()) scale = Math.min(1.0f, scale);
        return scale;
    }

    protected float getScaleInRender() {
        return this.scale;
    }

    /**
     * 获取图片原始尺寸，缺失时使用缓存或回退默认值。
     */
    protected Size resolveSize(Minecraft minecraft) {
        if (AgeratumClient.isPreviewLocation(this.getImageLocation())) {
            return this.resolvePreviewSize(minecraft);
        }

        Size cachedSize = IMAGE_SIZE_CACHE.get(this.getImageLocation());
        if (cachedSize != null) {
            return cachedSize;
        }
        Size size = new Size(AgeratumConstants.Image.DEFAULT_PLACEHOLDER_WIDTH, AgeratumConstants.Image.DEFAULT_PLACEHOLDER_HEIGHT, 1.0f);
        try {
            Resource resource = minecraft.getResourceManager().getResource(this.getImageLocation()).orElse(null);
            if (resource != null) {
                try (NativeImage image = NativeImage.read(resource.open())) {
                    size = new Size(Math.max(1, image.getWidth()), Math.max(1, image.getHeight()), 1.0f);
                }
            }
        } catch (IOException ignored) {
            // Missing or invalid textures fall back to a tiny placeholder size.
        }
        IMAGE_SIZE_CACHE.put(this.getImageLocation(), size);
        return size;
    }

    private Size resolvePreviewSize(Minecraft minecraft) {
        Path imagePath = AgeratumClient.resolvePreviewAssetPath(this.getImageLocation().getPath());
        if (!Files.isRegularFile(imagePath)) {
            return new Size(AgeratumConstants.Image.DEFAULT_PLACEHOLDER_WIDTH, AgeratumConstants.Image.DEFAULT_PLACEHOLDER_HEIGHT, 1.0f);
        }

        long modifiedMillis;
        long fileSize;
        try {
            modifiedMillis = Files.getLastModifiedTime(imagePath).toMillis();
            fileSize = Files.size(imagePath);
        } catch (IOException ignored) {
            return new Size(AgeratumConstants.Image.DEFAULT_PLACEHOLDER_WIDTH, AgeratumConstants.Image.DEFAULT_PLACEHOLDER_HEIGHT, 1.0f);
        }

        PreviewImageState cached = PREVIEW_IMAGE_CACHE.get(this.getImageLocation());
        if (cached != null && cached.modifiedMillis() == modifiedMillis && cached.fileSize() == fileSize) {
            return cached.size();
        }

        try (var inputStream = Files.newInputStream(imagePath); NativeImage image = NativeImage.read(inputStream)) {
            Size size = new Size(Math.max(1, image.getWidth()), Math.max(1, image.getHeight()), 1.0f);
            registerDynamicTexture(minecraft, this.getImageLocation(), "ageratum_image", image);
            PREVIEW_IMAGE_CACHE.put(this.getImageLocation(), new PreviewImageState(modifiedMillis, fileSize, size));
            return size;
        } catch (IOException exception) {
            log.debug("Failed to load preview image: {}", imagePath, exception);
            return new Size(AgeratumConstants.Image.DEFAULT_PLACEHOLDER_WIDTH, AgeratumConstants.Image.DEFAULT_PLACEHOLDER_HEIGHT, 1.0f);
        }
    }

    /**
     * 简单尺寸值对象。
     */
    public record Size(int width, int height, float scale) {
    }

    private record PreviewImageState(long modifiedMillis, long fileSize, Size size) {
    }
}

