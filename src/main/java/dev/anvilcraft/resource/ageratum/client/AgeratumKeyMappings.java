package dev.anvilcraft.resource.ageratum.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.anvilcraft.resource.ageratum.Ageratum;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

import java.util.function.IntPredicate;
import javax.annotation.Nullable;

@EventBusSubscriber(modid = Ageratum.MOD_ID, value = Dist.CLIENT)
public class AgeratumKeyMappings {
    public static final KeyMapping W_KEY_MAPPING = new KeyMapping("key.ageratum.more_info", GLFW.GLFW_KEY_W, "key.categories.ageratum");

    public static final KeyMapping LAYER_UP_KEY = new KeyMapping(
        "key.ageratum.structure_projection.layer_up",
        GLFW.GLFW_KEY_PAGE_UP,
        "key.categories.ageratum"
    );
    public static final KeyMapping LAYER_DOWN_KEY = new KeyMapping(
        "key.ageratum.structure_projection.layer_down",
        GLFW.GLFW_KEY_PAGE_DOWN,
        "key.categories.ageratum"
    );
    public static final KeyMapping REMOVE_KEY = new KeyMapping(
        "key.ageratum.structure_projection.remove",
        GLFW.GLFW_KEY_END,
        "key.categories.ageratum"
    );

    @SubscribeEvent
    public static void onKetReg(RegisterKeyMappingsEvent event) {
        event.register(W_KEY_MAPPING);
        event.register(LAYER_UP_KEY);
        event.register(LAYER_DOWN_KEY);
        event.register(REMOVE_KEY);
    }

    /**
     * 查询指定按键绑定在当前 GLFW 窗口中是否处于按下状态。
     *
     * <p>未绑定、无效键码以及无法直接通过 GLFW 轮询的扫描码绑定会直接返回 {@code false}，
     * 避免向 GLFW 传入非法键码（如 {@code -1}）触发 {@code GLFW_INVALID_ENUM} 错误日志。</p>
     */
    public static boolean isDown(long window, KeyMapping keyMapping) {
        if (window == 0L) {
            return false;
        }
        return isDown(
            keyMapping,
            keyCode -> InputConstants.isKeyDown(window, keyCode),
            button -> GLFW.glfwGetMouseButton(window, button) == GLFW.GLFW_PRESS
        );
    }

    static boolean isDown(KeyMapping keyMapping, IntPredicate keyDownPoller, IntPredicate mouseButtonDownPoller) {
        if (keyMapping.isUnbound()) {
            return false;
        }
        InputConstants.Key key = keyMapping.getKey();
        int value = key.getValue();
        boolean pressed = switch (key.getType()) {
            case KEYSYM -> isValidKeysym(value) && keyDownPoller.test(value);
            case MOUSE -> isValidMouseButton(value) && mouseButtonDownPoller.test(value);
            case SCANCODE -> false;
        };
        return pressed && isModifierActive(keyMapping, keyDownPoller);
    }

    /**
     * 判断一次键盘按下事件是否匹配指定按键绑定及其修饰键。
     */
    public static boolean matchesKey(KeyMapping keyMapping, int keyCode, int scanCode, int modifiers) {
        if (keyMapping.isUnbound() || !keyMapping.matches(keyCode, scanCode)) {
            return false;
        }
        return isModifierActive(keyMapping, modifiers);
    }

    private static boolean isValidKeysym(int value) {
        return value >= GLFW.GLFW_KEY_SPACE && value <= GLFW.GLFW_KEY_LAST;
    }

    private static boolean isValidMouseButton(int value) {
        return value >= GLFW.GLFW_MOUSE_BUTTON_1 && value <= GLFW.GLFW_MOUSE_BUTTON_LAST;
    }

    private static boolean isModifierActive(KeyMapping keyMapping, IntPredicate keyDownPoller) {
        KeyModifier modifier = keyMapping.getKeyModifier();
        if (modifier == KeyModifier.NONE) {
            IKeyConflictContext conflictContext = keyMapping.getKeyConflictContext();
            if (conflictContext != null && !conflictContext.conflicts(KeyConflictContext.IN_GAME)) {
                InputConstants.Key boundKey = keyMapping.getKey();
                for (KeyModifier other : KeyModifier.MODIFIER_VALUES) {
                    if (!other.matches(boundKey) && isAnyKeyDown(other.codes(), keyDownPoller)) {
                        return false;
                    }
                }
            }
            return true;
        }
        return isAnyKeyDown(modifier.codes(), keyDownPoller);
    }

    private static boolean isAnyKeyDown(@Nullable InputConstants.Key[] keys, IntPredicate keyDownPoller) {
        if (keys == null) {
            return false;
        }
        for (InputConstants.Key key : keys) {
            int value = key.getValue();
            if (key.getType() == InputConstants.Type.KEYSYM && isValidKeysym(value) && keyDownPoller.test(value)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isModifierActive(KeyMapping keyMapping, int modifiers) {
        int controlBit = Minecraft.ON_OSX ? GLFW.GLFW_MOD_SUPER : GLFW.GLFW_MOD_CONTROL;
        return switch (keyMapping.getKeyModifier()) {
            case CONTROL -> (modifiers & controlBit) != 0;
            case SHIFT -> (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
            case ALT -> (modifiers & GLFW.GLFW_MOD_ALT) != 0;
            case NONE -> {
                IKeyConflictContext conflictContext = keyMapping.getKeyConflictContext();
                if (conflictContext != null && !conflictContext.conflicts(KeyConflictContext.IN_GAME)) {
                    InputConstants.Key boundKey = keyMapping.getKey();
                    int disallowedMask = 0;
                    if (!KeyModifier.SHIFT.matches(boundKey)) {
                        disallowedMask |= GLFW.GLFW_MOD_SHIFT;
                    }
                    if (!KeyModifier.CONTROL.matches(boundKey)) {
                        disallowedMask |= controlBit;
                    }
                    if (!KeyModifier.ALT.matches(boundKey)) {
                        disallowedMask |= GLFW.GLFW_MOD_ALT;
                    }
                    yield (modifiers & disallowedMask) == 0;
                }
                yield true;
            }
        };
    }
}
