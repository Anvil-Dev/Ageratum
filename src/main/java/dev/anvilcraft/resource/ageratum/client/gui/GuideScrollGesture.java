package dev.anvilcraft.resource.ageratum.client.gui;

import java.util.function.DoublePredicate;
import org.jspecify.annotations.Nullable;

/** 连续滚轮输入始终交给首次接收它的区域，停顿后才重新命中测试。 */
public final class GuideScrollGesture {
    private static final long IDLE_NANOS = 500_000_000L;
    private @Nullable Target target;
    private long lastScroll;
    private long revision;

    public boolean continueScroll(double delta, long now) {
        return this.continueScroll(new ScrollInput(0, 0, 0, delta), now);
    }

    boolean continueScroll(ScrollInput input, long now) {
        if (input.isEmpty()) return false;
        if (this.target == null || now - this.lastScroll >= IDLE_NANOS) {
            this.reset();
            return false;
        }
        this.lastScroll = now;
        this.target.scroll(input);
        return true;
    }

    public boolean begin(double delta, long now, DoublePredicate target) {
        return this.beginVertical(new ScrollInput(0, 0, 0, delta), now, target);
    }

    boolean beginVertical(ScrollInput input, long now, DoublePredicate target) {
        return this.begin(input, now, event -> event.scrollY() != 0 && target.test(event.scrollY()));
    }

    boolean begin(ScrollInput input, long now, Target target) {
        long before = this.revision;
        if (input.isEmpty() || !target.scroll(input)) return false;
        if (this.revision == before) {
            this.target = target;
            this.lastScroll = now;
        }
        return true;
    }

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
