package guideme.fabric.extension;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.jetbrains.annotations.Nullable;

/**
 * The methods NeoForge adds to {@link GuiGraphicsExtractor} that the shared sources use, injected into
 * GuiGraphicsExtractor on Fabric (Loom interface injection, see fabric.mod.json; implemented by
 * {@code guideme.fabric.mixin.GuiGraphicsMixin}). Same behavior as NeoForge's versions.
 */
public interface GuiGraphicsExtension {
    private GuiGraphicsExtractor guideme$self() {
        return (GuiGraphicsExtractor) this;
    }

    /**
     * Submits a custom {@link GuiElementRenderState} for rendering.
     */
    default void submitGuiElementRenderState(GuiElementRenderState renderState) {
        guideme$self().guiRenderState.addGuiElement(renderState);
    }

    /**
     * Submits a custom {@link PictureInPictureRenderState} for rendering (its renderer is registered with Fabric API's
     * PictureInPictureRendererRegistry).
     */
    default void submitPictureInPictureRenderState(PictureInPictureRenderState renderState) {
        guideme$self().guiRenderState.addPicturesInPictureState(renderState);
    }

    /**
     * The top-most scissor rectangle, if any.
     */
    @Nullable
    default ScreenRectangle peekScissorStack() {
        return guideme$self().scissorStack.peek();
    }
}
