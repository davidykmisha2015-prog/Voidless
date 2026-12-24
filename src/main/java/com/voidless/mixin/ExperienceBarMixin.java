package com.voidless.mixin;

import com.voidless.feature.ModernUiFeature;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.bar.ExperienceBar;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ExperienceBar.class)
public abstract class ExperienceBarMixin {
    @Inject(method = "renderBar", at = @At("HEAD"), cancellable = true)
    private void voidless$cancelVanillaXpBar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (ModernUiFeature.isHotbarActive()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderAddons", at = @At("HEAD"), cancellable = true)
    private void voidless$cancelVanillaXpAddons(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (ModernUiFeature.isHotbarActive()) {
            ci.cancel();
        }
    }
}
