package guideme.fabric.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import guideme.fabric.extension.RenderPipelineExtension;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Makes {@link RenderPipeline} implement {@link RenderPipelineExtension} at runtime (the interface is injected at
 * compile time by Loom).
 */
@Mixin(RenderPipeline.class)
public abstract class RenderPipelineMixin implements RenderPipelineExtension {
}
