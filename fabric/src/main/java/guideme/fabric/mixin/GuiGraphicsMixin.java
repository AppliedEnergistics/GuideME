package guideme.fabric.mixin;

import guideme.fabric.extension.GuiGraphicsExtension;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Makes {@link GuiGraphicsExtractor} implement {@link GuiGraphicsExtension} at runtime (the interface is injected at
 * compile time by Loom).
 */
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsMixin implements GuiGraphicsExtension {
}
