package com.voidless.mixin;

import com.voidless.config.VoidlessConfig;
import com.voidless.ui.hello.VoidlessHelloScreen;
import com.voidless.ui.menu.VoidlessTitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.world.ClientWorld;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Shadow
    @Nullable
    public ClientWorld world;

    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private @Nullable Screen voidless$replaceTitleScreen(@Nullable Screen screen) {
        if (screen instanceof TitleScreen || (screen == null && this.world == null)) {
            if (VoidlessConfig.isShowHelloOnLaunch() && !VoidlessHelloScreen.hasShownThisSession()) {
                return new VoidlessHelloScreen();
            }
            return new VoidlessTitleScreen();
        }
        return screen;
    }
}
