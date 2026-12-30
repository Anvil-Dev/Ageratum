package dev.anvilcraft.resource.ageratum.client.feat.markdown.component;

import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;

/**
 * 手册中单个顶层 Markdown 组件的交互实例。
 *
 * <p>鼠标位置相对于组件左上角，位置和拖动增量均以手册逻辑像素计。滚轮增量保持原值。
 * 实例在页面重排时保留，卸载后不再接收输入。</p>
 */
public interface MDInteractiveComponent extends GuiEventListener, Renderable {
    /**
     * 按宿主分配的宽度测量组件高度。所需高度改变后调用 {@link MDComponentHost#invalidateLayout()}。
     *
     * @param availableWidth 宿主分配的实际宽度
     * @param viewportHeight 正文视口高度
     * @return 组件所需的完整高度，可超过视口高度
     */
    int getHeight(int availableWidth, int viewportHeight);

    /**
     * 在测量高度之前请求组件宽度。
     *
     * @param availableWidth 正文区域的可用宽度
     * @param viewportHeight 正文视口高度
     * @return 期望宽度，非正值或超过可用宽度时使用全部可用宽度
     */
    default int getPreferredWidth(int availableWidth, int viewportHeight) {
        return availableWidth;
    }

    /**
     * 页面每个客户端刻调用一次，用于更新实例状态。
     */
    default void tick() {
    }

    /**
     * 按键释放前宿主取消鼠标捕获时调用，组件应在此结束拖动等操作。
     */
    default void mouseCaptureLost() {
    }

    /**
     * 实例从页面卸载时调用一次，用于释放资源。
     */
    default void removed() {
    }
}
