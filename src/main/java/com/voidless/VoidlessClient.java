package com.voidless;

import com.voidless.config.VoidlessConfig;
import com.voidless.feature.MarkFeature;
import com.voidless.ui.menu.VoidlessHubScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class VoidlessClient implements ClientModInitializer {
    public static final String MOD_ID = "voidless";
    public static final String CLIENT_NAME = "voidless";
    public static final String CLIENT_VERSION = "0.1.0";
    public static final Logger LOGGER = LoggerFactory.getLogger(CLIENT_NAME);

    public static final Style UI_FONT_STYLE = Style.EMPTY.withFont(
        new StyleSpriteSource.Font(id("ui"))
    );
    public static final Style SEMIBOLD_FONT_STYLE = Style.EMPTY.withFont(
        new StyleSpriteSource.Font(id("semibold"))
    );
    public static final Style UI_NATIVE_STYLE = Style.EMPTY.withFont(
        new StyleSpriteSource.Font(id("ui_native"))
    );
    public static final Style SEMIBOLD_NATIVE_STYLE = Style.EMPTY.withFont(
        new StyleSpriteSource.Font(id("semibold_native"))
    );
    public static final Style MONO_NATIVE_STYLE = Style.EMPTY.withFont(
        new StyleSpriteSource.Font(id("mono"))
    );

    public static final KeyBinding.Category KEY_CATEGORY = KeyBinding.Category.create(id("client"));

    private static KeyBinding openMenuKey;
    private static KeyBinding markKey;

    @Override
    public void onInitializeClient() {
        VoidlessConfig.load();

        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.voidless.open_menu",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_RIGHT_SHIFT,
            KEY_CATEGORY
        ));

        markKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.voidless.mark",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            KEY_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenuKey.wasPressed()) {
                if (client.currentScreen == null && client.world != null) {
                    client.setScreen(new VoidlessHubScreen());
                }
            }
            while (markKey.wasPressed()) {
                if (client.currentScreen == null && client.world != null) {
                    MarkFeature.triggerMark(client);
                }
            }
        });

        LOGGER.info("Initialized {} PvE Client v{}", CLIENT_NAME, CLIENT_VERSION);
    }

    public static KeyBinding getMarkKey() {
        return markKey;
    }

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    public static MutableText uiText(String literal) {
        return Text.literal(literal).setStyle(UI_FONT_STYLE);
    }

    public static MutableText uiTranslatable(String key) {
        return Text.translatable(key).setStyle(UI_FONT_STYLE);
    }

    public static MutableText semiboldText(String literal) {
        return Text.literal(literal).setStyle(SEMIBOLD_FONT_STYLE);
    }

    public static MutableText semiboldTranslatable(String key) {
        return Text.translatable(key).setStyle(SEMIBOLD_FONT_STYLE);
    }

    public static MutableText uiNativeText(String literal) {
        return Text.literal(literal).setStyle(UI_NATIVE_STYLE);
    }

    public static MutableText uiNativeTranslatable(String key) {
        return Text.translatable(key).setStyle(UI_NATIVE_STYLE);
    }

    public static MutableText semiboldNativeText(String literal) {
        return Text.literal(literal).setStyle(SEMIBOLD_NATIVE_STYLE);
    }

    public static MutableText semiboldNativeTranslatable(String key) {
        return Text.translatable(key).setStyle(SEMIBOLD_NATIVE_STYLE);
    }

    public static MutableText monoNativeText(String literal) {
        return Text.literal(literal).setStyle(MONO_NATIVE_STYLE);
    }
}
