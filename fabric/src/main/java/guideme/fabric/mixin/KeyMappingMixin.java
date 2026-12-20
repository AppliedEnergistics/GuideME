package guideme.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps the guide hotkey out of vanilla's map from keys to key mappings, which holds one mapping per key in 1.21.1: the
 * guide hotkey would take the key from another mod's in-game mapping bound to the same key. NeoForge avoids this with
 * the GUI key conflict context, which Fabric does not have. GuideME reads the key itself (InputConstants.isKeyDown) and
 * needs the mapping only for the controls screen.
 */
@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
    private static final String GUIDE_HOTKEY_NAME = "key.guideme.guide";

    @Shadow
    @Final
    private static Map<InputConstants.Key, KeyMapping> MAP;

    @WrapOperation(method = "<init>(Ljava/lang/String;Lcom/mojang/blaze3d/platform/InputConstants$Type;ILjava/lang/String;)V", at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object guideme$skipGuideHotkeyOnCreation(Map<Object, Object> map, Object key, Object value,
            Operation<Object> original) {
        return guideme$put(map, key, value, original);
    }

    @WrapOperation(method = "resetMapping", at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object guideme$skipGuideHotkeyOnReset(Map<Object, Object> map, Object key, Object value,
            Operation<Object> original) {
        return guideme$put(map, key, value, original);
    }

    private static Object guideme$put(Map<Object, Object> map, Object key, Object value, Operation<Object> original) {
        if ((Object) map == MAP && value instanceof KeyMapping mapping && GUIDE_HOTKEY_NAME.equals(mapping.getName())) {
            return null;
        }
        return original.call(map, key, value);
    }
}
