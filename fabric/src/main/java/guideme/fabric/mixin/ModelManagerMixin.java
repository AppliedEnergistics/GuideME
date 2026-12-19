package guideme.fabric.mixin;

import guideme.scene.GuidebookLevelRenderer;
import net.minecraft.client.resources.model.ModelManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drops the cached scene geometry once new models are in use (NeoForge: ModelEvent.BakingCompleted).
 */
@Mixin(ModelManager.class)
public abstract class ModelManagerMixin {
    @Inject(method = "apply", at = @At("TAIL"))
    private void guideme$freeMeshCaches(CallbackInfo ci) {
        GuidebookLevelRenderer.freeMeshCaches();
    }
}
