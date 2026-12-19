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
        if (!self.getBindGroupLayouts().isEmpty()) {
            builder.bindGroupLayouts = Optional.of(new ArrayList<>(self.getBindGroupLayouts()));
        }
        builder.depthStencilState = Optional.ofNullable(self.getDepthStencilState());
        builder.polygonMode = Optional.of(self.getPolygonMode());
        builder.cull = Optional.of(self.isCull());
        // Like NeoForge: the color target states are copied, their count is not (the builder counts the ones set on it)
        var colorTargetStates = self.getColorTargetStates();
        System.arraycopy(colorTargetStates, 0, builder.colorTargetStates, 0, colorTargetStates.length);
        var vertexFormats = self.getVertexFormatBindings();
        System.arraycopy(vertexFormats, 0, builder.vertexFormatPerBuffer, 0, vertexFormats.length);
        builder.primitiveTopology = Optional.of(self.getPrimitiveTopology());
        return builder;
    }
}
