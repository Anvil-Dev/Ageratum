package dev.anvilcraft.resource.ageratum.client.feat.markdown.component;

import dev.anvilcraft.resource.ageratum.client.feat.markdown.MDRenderContext;

/**
 * 为打开的手册页面中的单个交互实例提供布局、坐标转换和焦点管理。
 *
 * <p>局部坐标以组件左上角为原点，使用手册的逻辑像素。每个实例独占一个宿主。</p>
 */
public interface MDComponentHost {
    /**
     * 获取正文区域可供组件使用的宽度。
     *
     * @return 正文宽度，单位为逻辑像素
     */
    int getContentWidth();

    /**
     * 获取正文视口的可见高度。
     *
     * @return 视口高度，单位为逻辑像素
     */
    int getContentHeight();

    /**
     * 获取本次渲染时的上下文。
     *
     * @return 当前实例的渲染上下文
     * @throws IllegalStateException 在该实例的 {@code render} 回调之外调用时抛出
     */
    MDRenderContext renderContext();

    /**
     * 将组件局部坐标转换为 Minecraft GUI 坐标，转换时计入页面缩放和滚动偏移。
     *
     * @param localX 局部横坐标
     * @param localY 局部纵坐标
     * @return 转换后的坐标，可位于视口之外
     */
    ScreenPoint toScreen(double localX, double localY);

    /**
     * 判断组件内的指定位置是否落在正文视口内。
     *
     * @param localX 局部横坐标
     * @param localY 局部纵坐标
     * @return 该位置在正文裁剪范围内时返回 {@code true}
     */
    boolean isInsideViewport(double localX, double localY);

    /**
     * 标记当前实例，在下一次布局时重新测量尺寸。
     */
    void invalidateLayout();

    /**
     * 请求将键盘与字符输入事件交给当前实例。
     */
    void requestFocus();

    /**
     * 释放当前实例持有的输入焦点，保留其他实例的焦点。
     */
    void clearFocus();

    /**
     * Minecraft GUI 坐标系中的位置。
     *
     * @param x 相对于屏幕左边缘的横坐标
     * @param y 相对于屏幕上边缘的纵坐标
     */
    record ScreenPoint(double x, double y) {
    }
}
