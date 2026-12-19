package guideme.fabric.extension;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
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
        builder.shaders.putAll(self.getShaders());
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
            builder.bindGroupLayouts = Optional.of(new ObjectOpenHashSet<>(self.getBindGroupLayouts()));
        }
        builder.depthStencilState = Optional.ofNullable(self.getDepthStencilState());
        builder.polygonMode = Optional.of(self.getPolygonMode());
        builder.cull = Optional.of(self.isCull());
        var colorTargetStates = self.getColorTargetStates();
        for (int i = 0; i < builder.colorTargetStates.length && i < colorTargetStates.size(); i++) {
            builder.colorTargetStates[i] = colorTargetStates.get(i);
        }
        for (int i = 0; i < colorTargetStates.size(); i++) {
            if (colorTargetStates.get(i) != null) {
                builder.activeColorTargetStateCount = i + 1;
            }
        }
        var vertexFormats = self.getVertexFormatBindings();
        for (int i = 0; i < builder.vertexFormatPerBuffer.length && i < vertexFormats.size(); i++) {
            builder.vertexFormatPerBuffer[i] = vertexFormats.get(i);
        }
        builder.primitiveTopology = Optional.of(self.getPrimitiveTopology());
        builder.pushConstantSize = self.pushConstantSize();
        return builder;
    }
}
