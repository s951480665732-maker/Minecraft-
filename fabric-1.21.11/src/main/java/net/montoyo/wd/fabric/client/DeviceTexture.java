package net.montoyo.wd.fabric.client;

import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.renderer.texture.AbstractTexture;

/** Lets the renderer use the texture of a browser. The browser owns it, so it is never closed here. */
final class DeviceTexture extends AbstractTexture {
    void point(GpuTexture texture, GpuTextureView view, GpuSampler sampler) {
        this.texture = texture;
        this.textureView = view;
        this.sampler = sampler;
    }

    @Override
    public void close() {
        texture = null;
        textureView = null;
    }
}
