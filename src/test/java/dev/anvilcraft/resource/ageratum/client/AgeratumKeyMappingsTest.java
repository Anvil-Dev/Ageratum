package dev.anvilcraft.resource.ageratum.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWErrorCallback;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgeratumKeyMappingsTest {
    private static KeyMapping newMapping(String suffix, InputConstants.Key key) {
        return new KeyMapping("key.ageratum.test." + suffix, KeyConflictContext.UNIVERSAL, KeyModifier.NONE, key, "key.categories.ageratum");
    }

    @Test
    void unboundKeyReturnsFalseWithoutPollingGlfw() {
        KeyMapping mapping = newMapping("unbound", InputConstants.UNKNOWN);
        AtomicInteger keyCalls = new AtomicInteger();
        AtomicInteger mouseCalls = new AtomicInteger();

        assertFalse(AgeratumKeyMappings.isDown(
            mapping,
            code -> {
                keyCalls.incrementAndGet();
                return true;
            },
            button -> {
                mouseCalls.incrementAndGet();
                return true;
            }
        ));
        assertEquals(0, keyCalls.get());
        assertEquals(0, mouseCalls.get());
        assertFalse(AgeratumKeyMappings.isDown(0L, newMapping("zero_window", InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_W))));
    }

    @Test
    void keysymBindingPollsKeyboardAndRejectsOutOfRangeKeys() {
        KeyMapping wMapping = newMapping("keysym_w", InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_W));
        List<Integer> polledKeys = new ArrayList<>();
        AtomicInteger mouseCalls = new AtomicInteger();

        assertTrue(AgeratumKeyMappings.isDown(
            wMapping,
            code -> {
                polledKeys.add(code);
                return code == GLFW.GLFW_KEY_W;
            },
            button -> {
                mouseCalls.incrementAndGet();
                return true;
            }
        ));
        assertEquals(List.of(GLFW.GLFW_KEY_W), polledKeys);
        assertEquals(0, mouseCalls.get());

        assertFalse(AgeratumKeyMappings.isDown(wMapping, code -> false, button -> true));

        for (int invalid : new int[]{InputConstants.UNKNOWN.getValue(), 0, GLFW.GLFW_KEY_SPACE - 1, GLFW.GLFW_KEY_LAST + 1}) {
            KeyMapping invalidMapping = newMapping("invalid_keysym_" + invalid, InputConstants.Type.KEYSYM.getOrCreate(invalid));
            AtomicInteger calls = new AtomicInteger();
            assertFalse(AgeratumKeyMappings.isDown(
                invalidMapping,
                code -> {
                    calls.incrementAndGet();
                    return true;
                },
                button -> {
                    calls.incrementAndGet();
                    return true;
                }
            ));
            assertEquals(0, calls.get());
        }
    }

    @Test
    void mouseBindingPollsMouseButtonInsteadOfKeyboard() {
        KeyMapping mouse4 = newMapping("mouse4", InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_4));
        AtomicInteger keyCalls = new AtomicInteger();
        List<Integer> polledButtons = new ArrayList<>();

        assertTrue(AgeratumKeyMappings.isDown(
            mouse4,
            code -> {
                keyCalls.incrementAndGet();
                return true;
            },
            button -> {
                polledButtons.add(button);
                return button == GLFW.GLFW_MOUSE_BUTTON_4;
            }
        ));
        assertEquals(0, keyCalls.get());
        assertEquals(List.of(GLFW.GLFW_MOUSE_BUTTON_4), polledButtons);
        assertFalse(AgeratumKeyMappings.isDown(mouse4, code -> true, button -> false));

        for (int invalid : new int[]{-1, GLFW.GLFW_MOUSE_BUTTON_LAST + 1}) {
            KeyMapping invalidMouse = newMapping("invalid_mouse_" + invalid, InputConstants.Type.MOUSE.getOrCreate(invalid));
            AtomicInteger calls = new AtomicInteger();
            assertFalse(AgeratumKeyMappings.isDown(
                invalidMouse,
                code -> {
                    calls.incrementAndGet();
                    return true;
                },
                button -> {
                    calls.incrementAndGet();
                    return true;
                }
            ));
            assertEquals(0, calls.get());
        }
    }

    @Test
    void scancodeBindingReturnsFalseWithoutPollingGlfw() {
        KeyMapping scancodeMapping = newMapping("scancode", InputConstants.Type.SCANCODE.getOrCreate(17));
        AtomicInteger keyCalls = new AtomicInteger();
        AtomicInteger mouseCalls = new AtomicInteger();

        assertFalse(AgeratumKeyMappings.isDown(
            scancodeMapping,
            code -> {
                keyCalls.incrementAndGet();
                return true;
            },
            button -> {
                mouseCalls.incrementAndGet();
                return true;
            }
        ));
        assertEquals(0, keyCalls.get());
        assertEquals(0, mouseCalls.get());
    }

    @Test
    void keyModifiersAreRespectedWhenPolling() {
        KeyMapping shiftW = new KeyMapping(
            "key.ageratum.test.shift_w",
            KeyConflictContext.UNIVERSAL,
            KeyModifier.SHIFT,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_W,
            "key.categories.ageratum"
        );
        assertFalse(AgeratumKeyMappings.isDown(shiftW, Set.of(GLFW.GLFW_KEY_W)::contains, button -> false));
        assertTrue(AgeratumKeyMappings.isDown(shiftW, Set.of(GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_LEFT_SHIFT)::contains, button -> false));
        assertTrue(AgeratumKeyMappings.isDown(shiftW, Set.of(GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_RIGHT_SHIFT)::contains, button -> false));

        int controlKey = Minecraft.ON_OSX ? GLFW.GLFW_KEY_LEFT_SUPER : GLFW.GLFW_KEY_LEFT_CONTROL;
        KeyMapping ctrlMouse4 = new KeyMapping(
            "key.ageratum.test.ctrl_mouse4",
            KeyConflictContext.UNIVERSAL,
            KeyModifier.CONTROL,
            InputConstants.Type.MOUSE,
            GLFW.GLFW_MOUSE_BUTTON_4,
            "key.categories.ageratum"
        );
        assertFalse(AgeratumKeyMappings.isDown(ctrlMouse4, code -> false, Set.of(GLFW.GLFW_MOUSE_BUTTON_4)::contains));
        assertTrue(AgeratumKeyMappings.isDown(ctrlMouse4, Set.of(controlKey)::contains, Set.of(GLFW.GLFW_MOUSE_BUTTON_4)::contains));

        KeyMapping guiPlainW = new KeyMapping(
            "key.ageratum.test.gui_plain_w",
            KeyConflictContext.GUI,
            KeyModifier.NONE,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_W,
            "key.categories.ageratum"
        );
        assertTrue(AgeratumKeyMappings.isDown(guiPlainW, Set.of(GLFW.GLFW_KEY_W)::contains, button -> false));
        assertFalse(AgeratumKeyMappings.isDown(guiPlainW, Set.of(GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_LEFT_SHIFT)::contains, button -> false));
    }

    @Test
    void matchesKeyRejectsUnboundMouseAndMismatchedModifiers() {
        KeyMapping unbound = newMapping("match_unbound", InputConstants.UNKNOWN);
        assertFalse(AgeratumKeyMappings.matchesKey(unbound, GLFW.GLFW_KEY_UNKNOWN, 0, 0));
        assertFalse(AgeratumKeyMappings.matchesKey(unbound, GLFW.GLFW_KEY_W, 17, 0));

        KeyMapping plainW = newMapping("match_w", InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_W));
        assertTrue(AgeratumKeyMappings.matchesKey(plainW, GLFW.GLFW_KEY_W, 17, 0));
        assertFalse(AgeratumKeyMappings.matchesKey(plainW, GLFW.GLFW_KEY_A, 30, 0));
        assertFalse(AgeratumKeyMappings.matchesKey(plainW, GLFW.GLFW_KEY_UNKNOWN, 17, 0));

        KeyMapping shiftW = new KeyMapping(
            "key.ageratum.test.match_shift_w",
            KeyConflictContext.UNIVERSAL,
            KeyModifier.SHIFT,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_W,
            "key.categories.ageratum"
        );
        assertFalse(AgeratumKeyMappings.matchesKey(shiftW, GLFW.GLFW_KEY_W, 17, 0));
        assertTrue(AgeratumKeyMappings.matchesKey(shiftW, GLFW.GLFW_KEY_W, 17, GLFW.GLFW_MOD_SHIFT));

        KeyMapping mouse4 = newMapping("match_mouse4", InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_4));
        assertFalse(AgeratumKeyMappings.matchesKey(mouse4, GLFW.GLFW_MOUSE_BUTTON_4, 0, 0));

        KeyMapping scancode = newMapping("match_scancode", InputConstants.Type.SCANCODE.getOrCreate(42));
        assertTrue(AgeratumKeyMappings.matchesKey(scancode, GLFW.GLFW_KEY_UNKNOWN, 42, 0));
        assertFalse(AgeratumKeyMappings.matchesKey(scancode, 42, 0, 0));
    }

    @Test
    void moreInfoKeyMappingHandlesUnboundAndReboundStates() {
        InputConstants.Key originalKey = AgeratumKeyMappings.W_KEY_MAPPING.getKey();
        KeyModifier originalModifier = AgeratumKeyMappings.W_KEY_MAPPING.getKeyModifier();
        try {
            AgeratumKeyMappings.W_KEY_MAPPING.setKeyModifierAndCode(KeyModifier.NONE, InputConstants.UNKNOWN);
            AtomicInteger calls = new AtomicInteger();
            assertFalse(AgeratumKeyMappings.isDown(
                AgeratumKeyMappings.W_KEY_MAPPING,
                code -> {
                    calls.incrementAndGet();
                    return true;
                },
                button -> {
                    calls.incrementAndGet();
                    return true;
                }
            ));
            assertEquals(0, calls.get());
            assertFalse(AgeratumKeyMappings.matchesKey(AgeratumKeyMappings.W_KEY_MAPPING, GLFW.GLFW_KEY_UNKNOWN, 0, 0));

            AgeratumKeyMappings.W_KEY_MAPPING.setKeyModifierAndCode(
                KeyModifier.NONE,
                InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_MIDDLE)
            );
            assertTrue(AgeratumKeyMappings.isDown(
                AgeratumKeyMappings.W_KEY_MAPPING,
                code -> {
                    calls.incrementAndGet();
                    return false;
                },
                button -> button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE
            ));
            assertEquals(0, calls.get());
        } finally {
            AgeratumKeyMappings.W_KEY_MAPPING.setKeyModifierAndCode(originalModifier, originalKey);
        }
    }

    @Test
    void glfwPollingProducesZeroErrorsForUnboundMouseAndScancodeBindings() {
        List<String> glfwErrors = new ArrayList<>();
        GLFWErrorCallback callback = GLFWErrorCallback.create((error, description) ->
            glfwErrors.add(error + ": " + GLFWErrorCallback.getDescription(description))
        );
        GLFWErrorCallback previous = GLFW.glfwSetErrorCallback(callback);
        boolean initialized = false;
        long window = 0L;
        InputConstants.Key originalKey = AgeratumKeyMappings.W_KEY_MAPPING.getKey();
        KeyModifier originalModifier = AgeratumKeyMappings.W_KEY_MAPPING.getKeyModifier();
        try {
            initialized = GLFW.glfwInit();
            Assumptions.assumeTrue(initialized, "GLFW could not initialize in this environment");

            GLFW.glfwDefaultWindowHints();
            GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
            window = GLFW.glfwCreateWindow(1, 1, "ageratum-key-test", 0L, 0L);
            Assumptions.assumeTrue(window != 0L, "GLFW hidden window could not be created in this environment");

            // Confirm pre-fix calls to InputConstants.isKeyDown with unbound (-1) or mouse button (3) trigger 65539.
            glfwErrors.clear();
            assertFalse(InputConstants.isKeyDown(window, InputConstants.UNKNOWN.getValue()));
            assertEquals(1, glfwErrors.size());
            assertTrue(glfwErrors.getFirst().contains(GLFW.GLFW_INVALID_ENUM + ": Invalid key -1"), glfwErrors.toString());

            glfwErrors.clear();
            assertFalse(InputConstants.isKeyDown(window, InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_4).getValue()));
            assertEquals(1, glfwErrors.size());
            assertTrue(glfwErrors.getFirst().contains(GLFW.GLFW_INVALID_ENUM + ": Invalid key 3"), glfwErrors.toString());

            // Post-fix: AgeratumKeyMappings.isDown must never trigger any GLFW error for any binding type or modifier.
            glfwErrors.clear();
            AgeratumKeyMappings.W_KEY_MAPPING.setKeyModifierAndCode(KeyModifier.NONE, InputConstants.UNKNOWN);
            assertFalse(AgeratumKeyMappings.isDown(window, AgeratumKeyMappings.W_KEY_MAPPING));

            AgeratumKeyMappings.W_KEY_MAPPING.setKeyModifierAndCode(
                KeyModifier.SHIFT,
                InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_W)
            );
            assertFalse(AgeratumKeyMappings.isDown(window, AgeratumKeyMappings.W_KEY_MAPPING));

            AgeratumKeyMappings.W_KEY_MAPPING.setKeyModifierAndCode(
                KeyModifier.CONTROL,
                InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_4)
            );
            assertFalse(AgeratumKeyMappings.isDown(window, AgeratumKeyMappings.W_KEY_MAPPING));

            List<KeyMapping> cases = List.of(
                newMapping("glfw_unbound", InputConstants.UNKNOWN),
                newMapping("glfw_w", InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_W)),
                newMapping("glfw_space", InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_SPACE)),
                newMapping("glfw_unassigned_in_range", InputConstants.Type.KEYSYM.getOrCreate(100)),
                newMapping("glfw_last", InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_LAST)),
                newMapping("glfw_bad_low", InputConstants.Type.KEYSYM.getOrCreate(0)),
                newMapping("glfw_bad_high", InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_LAST + 1)),
                newMapping("glfw_mouse_left", InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_LEFT)),
                newMapping("glfw_mouse_4", InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_4)),
                newMapping("glfw_mouse_last", InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_LAST)),
                newMapping("glfw_mouse_bad", InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_LAST + 1)),
                newMapping("glfw_scancode", InputConstants.Type.SCANCODE.getOrCreate(17))
            );
            for (KeyMapping mapping : cases) {
                AgeratumKeyMappings.isDown(window, mapping);
            }
            assertTrue(glfwErrors.isEmpty(), "Expected zero GLFW errors, got: " + glfwErrors);
        } finally {
            AgeratumKeyMappings.W_KEY_MAPPING.setKeyModifierAndCode(originalModifier, originalKey);
            if (window != 0L) {
                GLFW.glfwDestroyWindow(window);
            }
            if (initialized) {
                GLFW.glfwTerminate();
            }
            GLFW.glfwSetErrorCallback(previous);
            callback.free();
        }
    }
}
