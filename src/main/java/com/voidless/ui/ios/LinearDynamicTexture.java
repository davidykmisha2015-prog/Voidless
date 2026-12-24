package com.voidless.ui.ios;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;

import java.util.function.Supplier;

/**
 * Dynamic texture backed by a hardware GL_LINEAR + CLAMP_TO_EDGE GPU sampler
 * (instead of Minecraft's default GL_NEAREST pixel-art sampler) so analytical
 * vector SDF circles and icons remain razor-sharp and smooth at any DPI and zoom.
 */
public final class LinearDynamicTexture extends NativeImageBackedTexture {
    public LinearDynamicTexture(Supplier<String> nameSupplier, NativeImage image) {
        super(nameSupplier, image);
        this.sampler = linearClampSampler();
    }

    @Override
    public GpuSampler getSampler() {
        return linearClampSampler();
    }

    private static GpuSampler linearClampSampler() {
        return RenderSystem.getSamplerCache().get(
            AddressMode.CLAMP_TO_EDGE,
            AddressMode.CLAMP_TO_EDGE,
            FilterMode.LINEAR,
            FilterMode.LINEAR,
            false
        );
    }
}
