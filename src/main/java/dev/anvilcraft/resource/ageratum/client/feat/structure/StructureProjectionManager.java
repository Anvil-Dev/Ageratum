package dev.anvilcraft.resource.ageratum.client.feat.structure;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.anvilcraft.lib.v2.rendering.projection.ProjectionRenderer;
import dev.anvilcraft.lib.v2.rendering.projection.ProjectionScene;
import dev.anvilcraft.resource.ageratum.Ageratum;
import dev.anvilcraft.resource.ageratum.client.AgeratumKeyMappings;
import dev.anvilcraft.lib.v2.rendering.preview.level.SandboxRenderLevel;
import dev.anvilcraft.lib.v2.rendering.preview.level.StructureSandboxFactory;
import dev.anvilcraft.resource.ageratum.util.ReferenceHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Objects;
import java.util.Set;

/**
 * 管理客户端仅允许存在一个的结构投影实例。
 */
@EventBusSubscriber(modid = Ageratum.MOD_ID, value = Dist.CLIENT)
public final class StructureProjectionManager {
    private static final float PROJECTION_ALPHA = 0.45f;
    private static final ReferenceHolder<Set<Item>> DEFAULT_SCROLL_ITEMS = ReferenceHolder.create(() -> Set.of(Ageratum.DEFAULT_GUIDE_ITEM.get()));

    private static @Nullable ActiveProjection activeProjection;

    private StructureProjectionManager() {
    }

    /**
     * 显示结构投影，并指定允许 Ctrl+滚轮移动时手持的物品集合。
     */
    public static boolean showProjection(StructureTemplate template, BlockPos origin, Collection<Item> moveControlItems) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel clientLevel = minecraft.level;
        if (moveControlItems.isEmpty()) moveControlItems = DEFAULT_SCROLL_ITEMS.get();
        if (clientLevel == null) {
            return false;
        }

        SandboxRenderLevel previewLevel = StructureSandboxFactory.create(clientLevel, template, BlockPos.ZERO);
        if (previewLevel == null || !previewLevel.hasContent()) {
            return false;
        }

        clearProjection();
        activeProjection = ActiveProjection.create(previewLevel, origin, clientLevel.dimension(), Set.copyOf(moveControlItems));
        return true;
    }

    /**
     * 显示浮动结构投影：投影会跟随玩家视线移动，直到玩家右键固定。
     */
    public static boolean showFloatingProjection(StructureTemplate template, BlockPos origin, Collection<Item> moveControlItems) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel clientLevel = minecraft.level;
        if (moveControlItems.isEmpty()) moveControlItems = DEFAULT_SCROLL_ITEMS.get();
        if (clientLevel == null) {
            return false;
        }

        SandboxRenderLevel previewLevel = StructureSandboxFactory.create(clientLevel, template, BlockPos.ZERO);
        if (previewLevel == null || !previewLevel.hasContent()) {
            return false;
        }

        clearProjection();
        activeProjection = ActiveProjection.createFloating(previewLevel, origin, clientLevel.dimension(), Set.copyOf(moveControlItems));
        return true;
    }

    public static void clearProjection() {
        if (activeProjection != null) {
            activeProjection.renderer.close();
        }
        activeProjection = null;
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) {
            clearProjection();
        }
    }

    public static boolean hasActiveProjection() {
        return activeProjection != null;
    }

    public static boolean handleMouseScroll(double scrollY) {
        ActiveProjection projection = activeProjection;
        Minecraft minecraft = Minecraft.getInstance();
        if (projection == null || scrollY == 0.0d || minecraft.player == null || minecraft.level == null) {
            return false;
        }
        if (minecraft.screen != null || !Screen.hasControlDown() || projection.isNotInLevel(minecraft.level)) {
            return false;
        }
        if (!projection.canMoveWith(minecraft.player.getMainHandItem(), minecraft.player.getOffhandItem())) {
            return false;
        }

        projection.moveAlongView(minecraft.player.getViewVector(1.0f), scrollY > 0.0d ? 1 : -1);
        return true;
    }

    /**
     * 拦截鼠标滚轮事件：当 Ctrl 按住且手持指定物品时，消费滚轮并移动投影，
     * 阻止默认的快捷栏切换行为。
     */
    @SubscribeEvent
    public static void onMouseScrolling(InputEvent.MouseScrollingEvent event) {
        if (handleMouseScroll(event.getScrollDeltaY())) {
            event.setCanceled(true);
        }
    }

    /**
     * 拦截右键事件：当浮动投影存在时，固定投影而非触发物品的右键行为。
     */
    @SubscribeEvent
    public static void onInteractionKeyMappingTriggered(InputEvent.InteractionKeyMappingTriggered event) {
        if (activeProjection == null || !activeProjection.floating) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null) {
            return;
        }
        // 仅拦截 USE（右键）键
        if (!event.isUseItem() && !event.isAttack()) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        activeProjection.floating = false;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            clearProjection();
            return;
        }

        ActiveProjection projection = activeProjection;
        if (projection == null) {
            return;
        }
        if (projection.isNotInLevel(minecraft.level)) {
            clearProjection();
            return;
        }
        if (minecraft.screen != null) {
            return;
        }

        // 浮动模式：投影跟随玩家视线
        if (projection.floating && minecraft.player != null) {
            // 跟随玩家视线（距离玩家 5 格）
            Vec3 eyePos = minecraft.player.getEyePosition(1.0f);
            Vec3 look = minecraft.player.getViewVector(1.0f);
            BlockPos targetPos = BlockPos.containing(eyePos.add(look.scale(5.0)));
            projection.origin = targetPos;
        }

        if (AgeratumKeyMappings.REMOVE_KEY.consumeClick()) {
            clearProjection();
            return;
        }
        while (AgeratumKeyMappings.LAYER_UP_KEY.consumeClick()) {
            projection.expandVisibleLayers();
        }
        while (AgeratumKeyMappings.LAYER_DOWN_KEY.consumeClick()) {
            projection.shrinkVisibleLayers();
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        ActiveProjection projection = activeProjection;
        Minecraft minecraft = Minecraft.getInstance();
        if (projection == null || minecraft.level == null || projection.isNotInLevel(minecraft.level)) {
            return;
        }
        if (IrisHooks.isRenderingShadows()) {
            return;
        }
        boolean shaders = IrisHooks.isShaderEnabled();
        var stage = shaders
            ? RenderLevelStageEvent.Stage.AFTER_LEVEL
            : RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS;
        if (event.getStage() != stage) {
            return;
        }

        if (shaders) {
            var matrices = RenderSystem.getModelViewStack();
            matrices.pushMatrix().set(event.getModelViewMatrix());
            RenderSystem.applyModelViewMatrix();
            try {
                renderProjection(event, minecraft, projection);
            } finally {
                matrices.popMatrix();
                RenderSystem.applyModelViewMatrix();
            }
        } else {
            renderProjection(event, minecraft, projection);
        }
    }

    private static void renderProjection(
        RenderLevelStageEvent event,
        Minecraft minecraft,
        ActiveProjection projection
    ) {
        PoseStack poseStack = event.getPoseStack();
        projection.ensureMesh();
        Vec3 cameraPos = event.getCamera().getPosition();
        poseStack.pushPose();
        try {
            poseStack.translate(projection.origin.getX() - cameraPos.x,
                projection.origin.getY() - cameraPos.y, projection.origin.getZ() - cameraPos.z);
            projection.renderer.render(poseStack, event.getProjectionMatrix(), minecraft.renderBuffers().bufferSource());
        } finally {
            poseStack.popPose();
        }
    }

    private static final class ActiveProjection {
        private final SandboxRenderLevel level;
        private final ProjectionRenderer renderer = new ProjectionRenderer();
        private int bakedLayerCount = -1;
        private final ResourceKey<Level> dimension;
        private final Set<Item> moveControlItems;
        private boolean floating;
        private BlockPos origin;
        private final int visibleMinY;
        private final int totalLayerCount;
        private int visibleLayerCount;

        private ActiveProjection(
            SandboxRenderLevel level,
            BlockPos origin,
            ResourceKey<Level> dimension,
            Set<Item> moveControlItems,
            int visibleMinY,
            int totalLayerCount
        ) {
            this.level = level;
            this.origin = origin.immutable();
            this.dimension = dimension;
            this.moveControlItems = moveControlItems.isEmpty() ? DEFAULT_SCROLL_ITEMS.get() : moveControlItems;
            this.visibleMinY = visibleMinY;
            this.totalLayerCount = totalLayerCount;
            this.visibleLayerCount = totalLayerCount;
            this.floating = false;
        }

        private static ActiveProjection create(
            SandboxRenderLevel level,
            BlockPos origin,
            ResourceKey<Level> dimension,
            Set<Item> moveControlItems
        ) {
            SandboxRenderLevel.Bounds bounds = level.getBounds();
            int minY = bounds.min().getY();
            int maxYExclusive = Math.max(minY + 1, bounds.max().getY());
            int totalLayerCount = Math.max(1, maxYExclusive - minY);
            return new ActiveProjection(level, origin, dimension, moveControlItems, minY, totalLayerCount);
        }

        private static ActiveProjection createFloating(
            SandboxRenderLevel level,
            BlockPos origin,
            ResourceKey<Level> dimension,
            Set<Item> moveControlItems
        ) {
            SandboxRenderLevel.Bounds bounds = level.getBounds();
            int minY = bounds.min().getY();
            int maxYExclusive = Math.max(minY + 1, bounds.max().getY());
            int totalLayerCount = Math.max(1, maxYExclusive - minY);
            ActiveProjection projection = new ActiveProjection(level, origin, dimension, moveControlItems, minY, totalLayerCount);
            projection.floating = true;
            return projection;
        }

        private boolean isNotInLevel(Level level) {
            return !Objects.equals(level.dimension(), this.dimension);
        }

        private void ensureMesh() {
            if (this.renderer.isValid() && this.bakedLayerCount == this.visibleLayerCount) {
                return;
            }
            ProjectionScene scene = new ProjectionScene(this.level, BlockPos.ZERO);
            int maxYExclusive = this.visibleMinY + this.visibleLayerCount;
            this.level.getFilledBlocks()
                .filter(pos -> pos.getY() >= this.visibleMinY && pos.getY() < maxYExclusive)
                .forEach(pos -> scene.put(pos, this.level.getBlockState(pos), this.level.getBlockEntity(pos)));
            for (var entity : this.level.getEntitiesForRendering()) {
                if (entity.getBoundingBox().maxY > this.visibleMinY && entity.getBoundingBox().minY < maxYExclusive) {
                    scene.addEntity(entity);
                }
            }
            this.renderer.rebuild(scene, Math.round(PROJECTION_ALPHA * 255));
            this.bakedLayerCount = this.visibleLayerCount;
        }

        private boolean canMoveWith(ItemStack mainHandItem, ItemStack offhandItem) {
            return this.moveControlItems.contains(mainHandItem.getItem()) || this.moveControlItems.contains(offhandItem.getItem());
        }

        private void expandVisibleLayers() {
            this.visibleLayerCount = Math.min(this.totalLayerCount, this.visibleLayerCount + 1);
        }

        private void shrinkVisibleLayers() {
            this.visibleLayerCount = Math.max(1, this.visibleLayerCount - 1);
        }

        private void moveAlongView(Vec3 look, int scrollDirection) {
            AxisStep axisStep = AxisStep.fromLook(look);
            this.origin = this.origin.relative(axisStep.direction, scrollDirection);
        }
    }

    private record AxisStep(Direction direction) {
        private static AxisStep fromLook(Vec3 look) {
            double absX = Math.abs(look.x());
            double absY = Math.abs(look.y());
            double absZ = Math.abs(look.z());
            if (absY >= absX && absY >= absZ) {
                return new AxisStep(look.y() >= 0.0d ? Direction.UP : Direction.DOWN);
            }
            if (absX >= absZ) {
                return new AxisStep(look.x() >= 0.0d ? Direction.EAST : Direction.WEST);
            }
            return new AxisStep(look.z() >= 0.0d ? Direction.SOUTH : Direction.NORTH);
        }
    }

    private static final class IrisHooks {
        private static final @Nullable Object API;
        private static final @Nullable Method IS_SHADER_PACK_IN_USE;
        private static final @Nullable Method IS_RENDERING_SHADOW_PASS;

        static {
            Object api = null;
            Method isShaderPackInUse = null;
            Method isRenderingShadowPass = null;
            if (ModList.get().isLoaded("iris") || ModList.get().isLoaded("oculus")) {
                try {
                    Class<?> irisApiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                    api = irisApiClass.getMethod("getInstance").invoke(null);
                    isShaderPackInUse = irisApiClass.getMethod("isShaderPackInUse");
                    isRenderingShadowPass = irisApiClass.getMethod("isRenderingShadowPass");
                } catch (Throwable ignored) {
                    api = null;
                    isShaderPackInUse = null;
                    isRenderingShadowPass = null;
                }
            }
            API = api;
            IS_SHADER_PACK_IN_USE = isShaderPackInUse;
            IS_RENDERING_SHADOW_PASS = isRenderingShadowPass;
        }

        private static boolean isShaderEnabled() {
            return invokeFlag(IS_SHADER_PACK_IN_USE);
        }

        private static boolean isRenderingShadows() {
            return invokeFlag(IS_RENDERING_SHADOW_PASS);
        }

        private static boolean invokeFlag(@Nullable Method method) {
            if (API == null || method == null) {
                return false;
            }
            try {
                return Boolean.TRUE.equals(method.invoke(API));
            } catch (Throwable ignored) {
                return false;
            }
        }
    }
}

