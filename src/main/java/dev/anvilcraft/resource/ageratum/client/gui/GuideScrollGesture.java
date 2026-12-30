package dev.anvilcraft.resource.ageratum.client.gui;

import java.util.function.DoublePredicate;
import javax.annotation.Nullable;

/**
 * 将连续滚轮输入交给首次接收它的区域，停顿后重新命中测试。
 */
public final class GuideScrollGesture {
    private static final long IDLE_NANOS = 500_000_000L;
    @Nullable
    private Target target;
    private long lastScroll;
    private long revision;

    /**
     * 将垂直滚动量交给当前手势的接收者。
     *
     * @param delta 垂直滚动量
     * @param now   单调时钟的当前纳秒数
     * @return 非零滚动量已交给尚未超时的接收者时返回 {@code true}
     */
    public boolean continueScroll(double delta, long now) {
        return this.continueScroll(new ScrollInput(0, 0, 0, delta), now);
    }

    boolean continueScroll(ScrollInput input, long now) {
        if (input.isEmpty()) {
            return false;
        }
        if (this.target == null || now - this.lastScroll >= IDLE_NANOS) {
            this.reset();
            return false;
        }
        this.lastScroll = now;
        this.target.scroll(input);
        return true;
    }

    /**
     * 尝试开始垂直滚动手势，接收者处理首次输入后才会锁定。
     *
     * @param delta  首次垂直滚动量
     * @param now    单调时钟的当前纳秒数
     * @param target 尝试处理垂直滚动量并返回是否消费的回调
     * @return 首次输入被消费时返回 {@code true}
     */
    public boolean begin(double delta, long now, DoublePredicate target) {
        return this.beginVertical(new ScrollInput(0, 0, 0, delta), now, target);
    }

    boolean begin(ScrollInput input, long now, Target target) {
        long before = this.revision;
        if (input.isEmpty() || !target.scroll(input)) {
            return false;
        }
        if (this.revision == before) {
            this.target = target;
            this.lastScroll = now;
        }
        return true;
    }

    boolean beginVertical(ScrollInput input, long now, DoublePredicate target) {
        return this.begin(input, now, event -> event.scrollY() != 0 && target.test(event.scrollY()));
    }

    /**
     * 结束当前手势，阻止执行中的回调在返回时重新锁定接收者。
     */
    public void reset() {
        this.revision++;
        this.target = null;
    }

    record ScrollInput(double mouseX, double mouseY, double scrollX, double scrollY) {
        boolean isEmpty() {
            return this.scrollX == 0 && this.scrollY == 0;
        }
    }

    @FunctionalInterface
    interface Target {
        boolean scroll(ScrollInput input);
    }
}
