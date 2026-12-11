package guideme.scene.export;

import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.nio.ByteBuffer;
import java.util.Objects;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector4i;

/**
 * Captured rendering data.
 *
 * @param indexBuffer Can be null if sequential indices are to be used.
 */
record Mesh(MeshData.DrawState drawState,
        ByteBuffer vertexBuffer,
        @Nullable ByteBuffer indexBuffer,
        RenderType renderType) {

    /**
     * Checks if the mesh contains any texture atlases that are animated.
     */
    public Stream<TextureAtlasSprite> getSprites() {

        var textureManager = Minecraft.getInstance().getTextureManager();

        // We only implement this for quads since standard block vertex-format
        // uses BakedQuads
        if (drawState.primitiveTopology() != PrimitiveTopology.QUADS) {
            return Stream.of();
        }

        // Get texture bound to sampler 0
        var samplers = RenderTypeIntrospection.getSamplers(renderType);
        if (samplers.isEmpty()) {
            return Stream.of(); // No textures
        }
        var samplerTextureId = samplers.get(0).texture();
        var foundAtlas = new TextureAtlas[1];
        Minecraft.getInstance().getAtlasManager().forEach((id, atlas) -> {
            if (atlas.location().equals(samplerTextureId)) {
                foundAtlas[0] = atlas;
            }
        });
        var textureAtlas = foundAtlas[0];
        if (textureAtlas == null) {
            return Stream.of(); // Only atlases can have sprites
        }

        var offset = 0;
        VertexFormatElement uvElement = null;
        for (var element : renderType.format().getElements()) {
            if ("UV0".equals(element.name()) && element.format().componentCount() == 2) {
                uvElement = element;
                break;
            }
            offset += element.format().blockSize();
        }

        if (uvElement == null) {
            return Stream.of(); // No UV coordinates
        }

        var uvSupplier = getUvSupplier(offset, uvElement);
        // TODO: Should cache this...
        var spriteFinder = new SpriteFinder(textureAtlas.getTextures(), textureAtlas);

        return streamQuadMidpoints(uvSupplier)
                .map(uvPos -> spriteFinder.find(uvPos.x, uvPos.y))
                .filter(Objects::nonNull);
    }

    private Stream<Vector2f> streamQuadMidpoints(IntFunction<Vector2f> uvSupplier) {
        return streamIndices().map(indices -> getQuadMidpoint(indices.x, indices.y, indices.z, indices.w, uvSupplier));
    }

    private Stream<Vector4i> streamIndices() {
        if (indexBuffer == null) {
            var quadCount = drawState.vertexCount() / 4;
            return IntStream.range(0, quadCount)
                    .mapToObj(quadIdx -> new Vector4i(quadIdx * 4, quadIdx * 4 + 1, quadIdx * 4 + 2, quadIdx * 4 + 3));
        } else if (drawState.indexType() == IndexType.INT) {
            var quadCount = drawState.indexCount() / 4;
            return IntStream.range(0, quadCount)
                    .mapToObj(quadIdx -> new Vector4i(
                            indexBuffer.getInt(quadIdx * 4 * 4),
                            indexBuffer.getInt(quadIdx * 4 * 4 + 4),
                            indexBuffer.getInt(quadIdx * 4 * 4 + 8),
                            indexBuffer.getInt(quadIdx * 4 * 4 + 12)));
        } else if (drawState.indexType() == IndexType.SHORT) {
            var quadCount = drawState.indexCount() / 4;
            return IntStream.range(0, quadCount)
                    .mapToObj(quadIdx -> new Vector4i(
                            indexBuffer.getShort(quadIdx * 4 * 2),
                            indexBuffer.getShort(quadIdx * 4 * 2 + 2),
                            indexBuffer.getShort(quadIdx * 4 * 2 + 4),
                            indexBuffer.getShort(quadIdx * 4 * 2 + 6)));
        } else {
            throw new IllegalArgumentException("Unsupported index type: " + drawState.indexType());
        }
    }

    private IntFunction<Vector2f> getUvSupplier(int offset, VertexFormatElement uvElement) {
        return idx -> getUV(idx, offset, uvElement);
    }

    private Vector2f getQuadMidpoint(int i1, int i2, int i3, int i4, IntFunction<Vector2f> uvSupplier) {
        var uv1 = uvSupplier.apply(i1);
        var uv2 = uvSupplier.apply(i2);
        var uv3 = uvSupplier.apply(i3);
        var uv4 = uvSupplier.apply(i4);
        // We're making the assumption that a rectangle of the texture is used since
        // all atlas-entries are rectangular
        var avgX = (uv1.x + uv2.x + uv3.x + uv4.x) / 4f;
        var avgY = (uv1.y + uv2.y + uv3.y + uv4.y) / 4f;
        return new Vector2f(avgX, avgY);
    }

    private Vector2f getUV(int index, int offset, VertexFormatElement uvElement) {
        var stride = renderType.format().getVertexSize();
        var dataStart = index * stride + offset;
        return new Vector2f(
                readFloat(uvElement.format(), dataStart),
                readFloat(uvElement.format(), dataStart + uvElement.format().componentType().byteSize()));
    }

    private float readFloat(GpuFormat format, int offset) {
        return switch (format.componentType()) {
            case FLOAT_32 -> vertexBuffer.getFloat(offset);
            case UINT_8 -> ((int) vertexBuffer.get(offset)) & 0xFF;
            case SINT_8 -> vertexBuffer.get(offset);
            case UINT_16 -> ((int) vertexBuffer.getShort(offset)) & 0xFFFF;
            case SINT_16 -> vertexBuffer.getShort(offset);
            case UINT_32, SINT_32 -> vertexBuffer.getInt(offset);
            case UNORM_8 -> (((int) vertexBuffer.get(offset)) & 0xFF) / 255f;
            case SNORM_8 -> Math.max(vertexBuffer.get(offset) / 127f, -1f);
            case UNORM_16 -> (((int) vertexBuffer.getShort(offset)) & 0xFFFF) / 65535f;
            case SNORM_16 -> Math.max(vertexBuffer.getShort(offset) / 32767f, -1f);
            case FLOAT_16 -> Float.float16ToFloat(vertexBuffer.getShort(offset));
            // Opaque formats have no defined numeric interpretation
            case OPAQUE_8, OPAQUE_16, OPAQUE_32, OPAQUE_64 -> throw new IllegalArgumentException(
                    "Unsupported component type: " + format.componentType());
        };
    }
}
