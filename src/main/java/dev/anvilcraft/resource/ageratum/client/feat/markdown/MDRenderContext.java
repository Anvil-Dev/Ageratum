package dev.anvilcraft.resource.ageratum.client.feat.markdown;

import dev.anvilcraft.resource.ageratum.client.gui.GuideScreen;
import dev.anvilcraft.resource.ageratum.client.layout.GuideLayout;
import dev.anvilcraft.resource.ageratum.client.layout.GuideLayoutManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.ClientHooks;

import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;

public record MDRenderContext(
    @Nullable MDRenderContext parent,
    Minecraft minecraft,
    GuiGraphicsExtractor graphics,
    List<Tooltip> tooltips,
    int screenWidth,
    int screenHeight,
    int maxX,
    int maxY,
    float mouseX,
    float mouseY,
    int offsetX,
    int offsetY,
    float scale,
    int leftPos,
    int topPos,
    List<BiConsumer<GuideScreen, MDRenderContext>> onEnd,
    GuideLayout layout
) {

    /** Compatibility constructor for third-party components. Child contexts inherit the theme. */
    public MDRenderContext(MDRenderContext parent, Minecraft minecraft, GuiGraphicsExtractor graphics,
        List<Tooltip> tooltips, int screenWidth, int screenHeight, int maxX, int maxY,
        float mouseX, float mouseY, int offsetX, int offsetY, float scale, int leftPos, int topPos,
        List<BiConsumer<GuideScreen, MDRenderContext>> onEnd) {
        this(parent, minecraft, graphics, tooltips, screenWidth, screenHeight, maxX, maxY, mouseX, mouseY,
            offsetX, offsetY, scale, leftPos, topPos, onEnd,
            parent != null ? parent.layout() : minecraft.gui.screen() instanceof GuideScreen guide ? guide.getLayout() : GuideLayoutManager.defaults());
    }

    public MDRenderContext child() {
        return this.child(this.maxX, this.maxY, this.mouseX, this.mouseY, this.scale);
    }

    public MDRenderContext child(int maxX, int maxY, float mouseX, float mouseY, float scale) {
        return this.child(maxX, maxY, mouseX, mouseY, this.offsetX, this.offsetY, scale);
    }

    public MDRenderContext child(int maxX, int maxY, float mouseX, float mouseY, int offsetX, int offsetY, float scale) {
        return new MDRenderContext(
            this,
            this.minecraft,
            this.graphics,
            this.tooltips,
            this.screenWidth,
            this.screenHeight,
            maxX,
            maxY,
            mouseX,
            mouseY,
            offsetX,
            offsetY,
            scale,
            this.leftPos,
            this.topPos,
            this.onEnd,
            this.layout
        );
    }

    public void addTooltip(ItemStack stack) {
        this.tooltips.add(new Tooltip(Screen.getTooltipFromItem(Minecraft.getInstance(), stack), stack.getTooltipImage(), stack));
    }

    public void addTooltip(Component text) {
        this.tooltips.add(new Tooltip(List.of(text), Optional.empty(), ItemStack.EMPTY));
    }

    public record Tooltip(
        List<Component> tooltipLines,
        Optional<TooltipComponent> visualTooltipComponent,
        ItemStack stack
    ) {
        public Tooltip(List<Component> tooltipLines, Optional<TooltipComponent> visualTooltipComponent) {
            this(tooltipLines, visualTooltipComponent, ItemStack.EMPTY);
        }
    }

    public void enableScissor(int minX, int minY, int maxX, int maxY) {
        this.graphics().enableScissor(minX, minY, maxX, maxY);
    }

    public void disableScissor() {
        this.graphics().disableScissor();
    }

    public void onEnd(BiConsumer<GuideScreen, MDRenderContext> consumer) {
        this.onEnd().add(consumer);
    }

    public void extractTooltipRenderState() {
        // 提示定位器使用整个手册视口；撤销书页平移，同时保留手册缩放。
        this.graphics().pose().pushMatrix();
        this.graphics().pose().translate(-this.leftPos(), -this.topPos());
        try {
            int mouseX = Math.round(this.mouseX()) + this.leftPos();
            int mouseY = Math.round(this.mouseY()) + this.topPos();
            for (MDRenderContext.Tooltip tooltip : this.tooltips()) {
                ItemStack stack = tooltip.stack();
                List<ClientTooltipComponent> list = ClientHooks.gatherTooltipComponents(
                    stack,
                    tooltip.tooltipLines(),
                    tooltip.visualTooltipComponent(),
                    mouseX,
                    this.screenWidth(),
                    this.screenHeight(),
                    this.minecraft().font
                );
                if (list.isEmpty()) {
                    continue;
                }
                this.graphics().tooltip(
                    this.minecraft().font,
                    list,
                    mouseX,
                    mouseY,
                    DefaultTooltipPositioner.INSTANCE,
                    stack.get(DataComponents.TOOLTIP_STYLE),
                    1,
                    stack
                );
            }
        } finally {
            this.graphics().pose().popMatrix();
        }
    }

    public void onEnd(GuideScreen screen) {
        for (BiConsumer<GuideScreen, MDRenderContext> consumer : this.onEnd()) {
            consumer.accept(screen, this);
        }
        this.onEnd().clear();
    }
}
