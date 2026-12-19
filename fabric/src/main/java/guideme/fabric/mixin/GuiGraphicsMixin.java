package guideme.fabric.mixin;

import guideme.fabric.extension.GuiGraphicsExtension;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Makes {@link GuiGraphics} implement {@link GuiGraphicsExtension} at runtime (the interface is injected at compile
 * time by Loom).
 */
@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsMixin implements GuiGraphicsExtension {
}
