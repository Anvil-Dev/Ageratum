package dev.anvilcraft.resource.ageratum.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.Window;
import dev.anvilcraft.resource.ageratum.client.feat.item.BoundItemGuideNavigator;
import dev.anvilcraft.resource.ageratum.client.gui.GuideScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

@Mixin(GuiGraphicsExtractor.class)
public class GuiGraphicsExtractorMixin {
    @Shadow
    private ItemStack tooltipStack;

    @Shadow
    @Nullable
    private Runnable deferredTooltip;

    // Nested scissors are intersected in window GUI coordinates after applying the guide's zoom.
    @WrapOperation(
        method = "<init>",
        at = @At(value = "NEW", target = "(IIII)Lnet/minecraft/client/gui/navigation/ScreenRectangle;")
    )
    private ScreenRectangle ageratum$windowScissorBounds(int x, int y, int width, int height, Operation<ScreenRectangle> original) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() instanceof GuideScreen) {
            Window window = minecraft.getWindow();
            return original.call(x, y, window.getGuiScaledWidth(), window.getGuiScaledHeight());
        }
        return original.call(x, y, width, height);
    }

    @WrapOperation(
        method = "guiWidth",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;getGuiScaledWidth()I")
    )
    public int guiWidth(Window instance, Operation<Integer> original) {
        int call = original.call(instance);
        if (Minecraft.getInstance().gui.screen() instanceof GuideScreen guideScreen) {
            call = guideScreen.width;
        }
        return call;
    }

    @WrapOperation(
        method = "guiHeight",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;getGuiScaledHeight()I")
    )
    public int guiHeight(Window instance, Operation<Integer> original) {
        int call = original.call(instance);
        if (Minecraft.getInstance().gui.screen() instanceof GuideScreen guideScreen) {
            call = guideScreen.height;
        }
        return call;
    }

    @WrapOperation(
        method = "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;"
            + "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;IIZLnet/minecraft/resources/Identifier;I)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;setTooltipForNextFrameInternal("
                + "Lnet/minecraft/client/gui/Font;Ljava/util/List;II"
                + "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;"
                + "Lnet/minecraft/resources/Identifier;ZI)V"
        )
    )
    private void ageratum$appendBoundItemTooltip(
        GuiGraphicsExtractor instance,
        Font font,
        List<ClientTooltipComponent> lines,
        int xo,
        int yo,
        ClientTooltipPositioner positioner,
        @Nullable Identifier style,
        boolean replaceExisting,
        int linesBeforeExtraSpace,
        Operation<Void> original
    ) {
        List<ClientTooltipComponent> resolvedLines = lines;
        if (!lines.isEmpty() && (this.deferredTooltip == null || replaceExisting)) {
            Component tooltipLine = BoundItemGuideNavigator.resolveBoundTooltipLine(this.tooltipStack);
            if (tooltipLine != null) {
                resolvedLines = lines instanceof ArrayList<ClientTooltipComponent> ? lines : new ArrayList<>(lines);
                resolvedLines.add(ClientTooltipComponent.create(tooltipLine.getVisualOrderText()));
            }
        }
        original.call(instance, font, resolvedLines, xo, yo, positioner, style, replaceExisting, linesBeforeExtraSpace);
    }
}
