package guideme.fabric.mixin;

import guideme.internal.GuideOnStartup;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Lets {@link GuideOnStartup} replace the title screen by the guide (NeoForge: ScreenEvent.Opening#setNewScreen).
 */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private @Nullable Screen guideme$replaceOpeningScreen(@Nullable Screen screen) {
        return GuideOnStartup.onScreenOpening(screen);
    }
}
