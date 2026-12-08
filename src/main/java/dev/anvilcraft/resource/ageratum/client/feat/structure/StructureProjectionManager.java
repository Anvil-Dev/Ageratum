package dev.anvilcraft.resource.ageratum.client.feat.structure;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.anvilcraft.lib.v2.rendering.integration.IrisSupport;
import dev.anvilcraft.lib.v2.rendering.projection.ProjectionScene;
import dev.anvilcraft.lib.v2.rendering.projection.ProjectionRenderer;
import dev.anvilcraft.resource.ageratum.Ageratum;
import dev.anvilcraft.resource.ageratum.client.AgeratumKeyMappings;
import dev.anvilcraft.resource.ageratum.client.gui.GuideScreen;
import dev.anvilcraft.lib.v2.rendering.preview.level.SandboxRenderLevel;
import dev.anvilcraft.lib.v2.rendering.preview.level.StructureSandboxFactory;
import dev.anvilcraft.resource.ageratum.init.AgeratumItems;
import dev.anvilcraft.resource.ageratum.util.ReferenceHolder;
import net.minecraft.client.Minecraft;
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
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Objects;
import java.util.Set;

/**
 * 管理客户端仅允许存在一个的结构投影实例。
 */
@EventBusSubscriber(modid = Ageratum.MOD_ID, value = Dist.CLIENT)
public final class StructureProjectionManager {
    private static final float PROJECTION_ALPHA = 0.45f;
    private static final ReferenceHolder<Set<Item>> DEFAULT_SCROLL_ITEMS = ReferenceHolder.create(() -> Set.of(AgeratumItems.DEFAULT_GUIDE_ITEM.get()));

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
        if (activeProjection != null) activeProjection.renderer.close();
        activeProjection = null;
    }

    public static boolean hasActiveProjection() {
        return activeProjection != null;
    }

    public static boolean handleMouseScroll(double scrollDeltaY) {
        ActiveProjection projection = activeProjection;
        Minecraft minecraft = Minecraft.getInstance();
        if (projection == null || scrollDeltaY == 0.0d || minecraft.player == null || minecraft.level == null) {
            return false;
        }
        if (minecraft.gui.screen() != null || !GuideScreen.hasControlDown() || projection.isNotInLevel(minecraft.level)) {
            return false;
        }
        if (!projection.canMoveWith(minecraft.player.getMainHandItem(), minecraft.player.getOffhandItem())) {
            return false;
        }

        projection.moveAlongView(minecraft.player.getViewVector(1.0f), scrollDeltaY > 0.0d ? 1 : -1);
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
        if (minecraft.gui.screen() != null) {
            return;
        }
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
        if (minecraft.gui.screen() != null) {
            return;
        }

        // 浮动模式：投影跟随玩家视线
        if (projection.floating && minecraft.player != null) {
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
    public static void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        if (!IrisSupport.isShaderEnabled()) {
            renderProjection(event);
        }
    }

    @SubscribeEvent
    public static void onRenderAfterLevel(RenderLevelStageEvent.AfterLevel event) {
        if (activeProjection == null || !IrisSupport.isShaderEnabled()) {
            return;
        }
        var matrices = RenderSystem.getModelViewStack();
        matrices.pushMatrix().set(event.getModelViewMatrix());
        try {
            renderProjection(event);
        } finally {
            matrices.popMatrix();
        }
    }

    private static void renderProjection(RenderLevelStageEvent event) {
        ActiveProjection projection = activeProjection;
        Minecraft minecraft = Minecraft.getInstance();
        if (projection == null || minecraft.level == null || projection.isNotInLevel(minecraft.level)) {
            return;
        }
        PoseStack poseStack = event.getPoseStack();
        projection.ensureMesh();
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        poseStack.pushPose();
        try {
            poseStack.translate(projection.origin.getX() - camera.x, projection.origin.getY() - camera.y,
                projection.origin.getZ() - camera.z);
            projection.renderer.render(poseStack, event.getLevelRenderState().cameraRenderState);
        } finally {
            poseStack.popPose();
        }
    }

    private static final class ActiveProjection {
        private final SandboxRenderLevel level;
        private final ProjectionRenderer renderer = new ProjectionRenderer();
        private int bakedLayers = -1;
        private final ResourceKey<Level> dimension;
        private final ClientLevel sourceLevel = Minecraft.getInstance().level;
        private final Set<Item> moveControlItems;
        private BlockPos origin;
        private final int visibleMinY;
        private final int totalLayerCount;
        private int visibleLayerCount;
        private boolean floating;

        private ActiveProjection(
            SandboxRenderLevel level,
            BlockPos origin,
            ResourceKey<Level> dimension,
            Set<Item> moveControlItems,
            int visibleMinY,
            int totalLayerCount,
            boolean floating
        ) {
            this.level = level;
            this.origin = origin.immutable();
            this.dimension = dimension;
            this.moveControlItems = moveControlItems.isEmpty() ? DEFAULT_SCROLL_ITEMS.get() : moveControlItems;
            this.visibleMinY = visibleMinY;
            this.totalLayerCount = totalLayerCount;
            this.visibleLayerCount = totalLayerCount;
            this.floating = floating;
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
            return new ActiveProjection(level, origin, dimension, moveControlItems, minY, totalLayerCount, false);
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
            return new ActiveProjection(level, origin, dimension, moveControlItems, minY, totalLayerCount, true);
        }

        private boolean isNotInLevel(Level level) {
            return level != this.sourceLevel || !Objects.equals(level.dimension(), this.dimension);
        }

        private void ensureMesh() {
            if (this.renderer.isValid() && this.bakedLayers == this.visibleLayerCount) return;
            var scene = new ProjectionScene(this.sourceLevel, BlockPos.ZERO);
            int maxY = this.visibleMinY + this.visibleLayerCount;
            this.level.getFilledBlocks().filter(pos -> pos.getY() >= this.visibleMinY && pos.getY() < maxY)
                .forEach(pos -> scene.put(pos, this.level.getBlockState(pos), this.level.getBlockEntity(pos)));
            for (var entity : this.level.getEntitiesForRendering()) {
                if (entity.getBoundingBox().maxY > this.visibleMinY && entity.getBoundingBox().minY < maxY) scene.addEntity(entity);
            }
            this.renderer.rebuild(scene, Math.round(PROJECTION_ALPHA * 255));
            this.bakedLayers = this.visibleLayerCount;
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
}

