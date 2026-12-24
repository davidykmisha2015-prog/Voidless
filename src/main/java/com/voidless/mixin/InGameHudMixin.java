package com.voidless.mixin;

import com.voidless.feature.ModernUiFeature;
import com.voidless.feature.PotionHudFeature;
import com.voidless.feature.RenderFeature;
import com.voidless.ui.hud.HudWidgetsRenderer;
import com.voidless.ui.hud.MarkRenderer;
import com.voidless.ui.modern.ModernHudRenderer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.hud.bar.Bar;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void voidless$cancelVanillaHotbar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (ModernUiFeature.isHotbarActive()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderStatusBars", at = @At("HEAD"), cancellable = true)
    private void voidless$cancelVanillaStatusBars(DrawContext context, CallbackInfo ci) {
        if (ModernUiFeature.isAnyStatusBarActive()) {
            ci.cancel();
        }
    }

    @Redirect(
        method = "renderMainHud",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/hud/bar/Bar;drawExperienceLevel(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/font/TextRenderer;I)V"
        ),
        require = 0
    )
    private void voidless$hideVanillaXpLevel(DrawContext context, TextRenderer textRenderer, int level) {
        if (!ModernUiFeature.isHotbarActive()) {
            Bar.drawExperienceLevel(context, textRenderer, level);
        }
    }

    @Inject(
        method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/scoreboard/ScoreboardObjective;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void voidless$hideScoreboard(DrawContext context, ScoreboardObjective objective, CallbackInfo ci) {
        if (RenderFeature.shouldHideScoreboard()) {
            ci.cancel();
        }
    }

    @Inject(
        method = "renderStatusEffectOverlay(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void voidless$hideStatusEffects(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (RenderFeature.shouldHideStatusEffects() || PotionHudFeature.shouldHideVanilla()) {
            ci.cancel();
        }
    }

    @Inject(
        method = "renderOverlay(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/util/Identifier;F)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void voidless$hidePumpkinOverlay(DrawContext context, Identifier texture, float opacity, CallbackInfo ci) {
        if (RenderFeature.shouldHidePumpkin() && texture != null && texture.getPath().contains("pumpkinblur")) {
            ci.cancel();
        }
    }

    @Inject(
        method = "renderPortalOverlay(Lnet/minecraft/client/gui/DrawContext;F)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void voidless$hidePortalOverlay(DrawContext context, float nauseaStrength, CallbackInfo ci) {
        if (RenderFeature.shouldHidePortal()) {
            ci.cancel();
        }
    }

    @Inject(
        method = "renderVignetteOverlay(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/entity/Entity;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void voidless$hideVignetteOverlay(DrawContext context, Entity entity, CallbackInfo ci) {
        if (RenderFeature.shouldHideVignette()) {
            ci.cancel();
        }
    }

    @Inject(
        method = "renderCrosshair(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void voidless$hideCrosshair(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (RenderFeature.shouldHideCrosshair()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderMainHud", at = @At("TAIL"))
    private void voidless$renderModernHud(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        MarkRenderer.render(context);
        if (ModernUiFeature.isEnabled()) {
            ModernHudRenderer.render(context);
        }
        HudWidgetsRenderer.renderLive(context);
    }
}
