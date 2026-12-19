package guideme.fabric.extension;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.gui.render.state.pip.PictureInPictureRenderState;
import org.jetbrains.annotations.Nullable;

/**
 * The methods NeoForge adds to {@link GuiGraphics} that the shared sources use, injected into GuiGraphics on Fabric
 * (Loom interface injection, see fabric.mod.json; implemented by {@code guideme.fabric.mixin.GuiGraphicsMixin}). Same
 * behavior as NeoForge's versions.
 */
public interface GuiGraphicsExtension {
    private GuiGraphics guideme$self() {
        return (GuiGraphics) this;
    }

    /**
     * Submits a custom {@link GuiElementRenderState} for rendering.
     */
    default void submitGuiElementRenderState(GuiElementRenderState renderState) {
        guideme$self().guiRenderState.submitGuiElement(renderState);
    }

    /**
     * Submits a custom {@link PictureInPictureRenderState} for rendering (its renderer is registered with Fabric API's
     * SpecialGuiElementRegistry).
     */
    default void submitPictureInPictureRenderState(PictureInPictureRenderState renderState) {
        guideme$self().guiRenderState.submitPicturesInPictureState(renderState);
    }

    /**
     * The top-most scissor rectangle, if any.
     */
    @Nullable
    default ScreenRectangle peekScissorStack() {
        return guideme$self().scissorStack.peek();
    }
}
