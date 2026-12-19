package guideme.fabric.extension;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.Optional;
import net.minecraft.client.renderer.ShaderDefines;

/**
 * The method NeoForge adds to {@link RenderPipeline} that the shared sources use, injected into RenderPipeline on
 * Fabric (Loom interface injection, see fabric.mod.json; implemented by
 * {@code guideme.fabric.mixin.RenderPipelineMixin}). Same behavior as NeoForge's version, without the stencil test (a
 * NeoForge addition).
 */
public interface RenderPipelineExtension {
    /**
     * Creates a {@link RenderPipeline.Builder} from this pipeline to build a new, modified pipeline from it.
     */
    default RenderPipeline.Builder toBuilder() {
        var self = (RenderPipeline) this;
        var builder = new RenderPipeline.Builder();
        builder.location = Optional.of(self.getLocation());
        builder.fragmentShader = Optional.of(self.getFragmentShader());
        builder.vertexShader = Optional.of(self.getVertexShader());
        var shaderDefines = self.getShaderDefines();
        if (!shaderDefines.isEmpty()) {
            var defBuilder = ShaderDefines.builder();
            for (var entry : shaderDefines.values().entrySet()) {
                defBuilder.define(entry.getKey(), entry.getValue());
            }
            for (var flag : shaderDefines.flags()) {
                defBuilder.define(flag);
            }
            builder.definesBuilder = Optional.of(defBuilder);
        }
        if (!self.getSamplers().isEmpty()) {
            builder.samplers = Optional.of(new ArrayList<>(self.getSamplers()));
        }
        if (!self.getUniforms().isEmpty()) {
            builder.uniforms = Optional.of(new ArrayList<>(self.getUniforms()));
        }
        builder.depthTestFunction = Optional.of(self.getDepthTestFunction());
        builder.polygonMode = Optional.of(self.getPolygonMode());
        builder.cull = Optional.of(self.isCull());
        builder.writeColor = Optional.of(self.isWriteColor());
        builder.writeAlpha = Optional.of(self.isWriteAlpha());
        builder.writeDepth = Optional.of(self.isWriteDepth());
        builder.colorLogic = Optional.of(self.getColorLogic());
        builder.blendFunction = self.getBlendFunction();
        builder.vertexFormat = Optional.of(self.getVertexFormat());
        builder.vertexFormatMode = Optional.of(self.getVertexFormatMode());
        builder.depthBiasScaleFactor = self.getDepthBiasScaleFactor();
        builder.depthBiasConstant = self.getDepthBiasConstant();
        return builder;
    }
}
