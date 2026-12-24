package com.voidless.mixin;

import com.voidless.feature.ViewModelFeature;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Unique
    private boolean voidless$pushedViewModel = false;

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void voidless$pushViewModel(
        AbstractClientPlayerEntity player,
        float tickProgress,
        float pitch,
        Hand hand,
        float swingProgress,
        ItemStack item,
        float equipProgress,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int light,
        CallbackInfo ci
    ) {
        if (ViewModelFeature.isEnabled() && !item.isEmpty()) {
            matrices.push();
            ViewModelFeature.applyTransform(matrices, hand, player.getMainArm());
            this.voidless$pushedViewModel = true;
        } else {
            this.voidless$pushedViewModel = false;
        }
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void voidless$popViewModel(
        AbstractClientPlayerEntity player,
        float tickProgress,
        float pitch,
        Hand hand,
        float swingProgress,
        ItemStack item,
        float equipProgress,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int light,
        CallbackInfo ci
    ) {
        if (this.voidless$pushedViewModel) {
            matrices.pop();
            this.voidless$pushedViewModel = false;
        }
    }
}
