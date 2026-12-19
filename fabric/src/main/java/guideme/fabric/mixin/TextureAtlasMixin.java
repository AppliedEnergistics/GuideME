package guideme.fabric.mixin;

import guideme.internal.GuideMEClient;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells GuideME that an atlas was stitched (NeoForge: TextureAtlasStitchedEvent).
 */
@Mixin(TextureAtlas.class)
public abstract class TextureAtlasMixin {
    @Inject(method = "upload", at = @At("TAIL"))
    private void guideme$atlasStitched(CallbackInfo ci) {
        GuideMEClient.onAtlasStitched(((TextureAtlas) (Object) this).location());
    }
}
