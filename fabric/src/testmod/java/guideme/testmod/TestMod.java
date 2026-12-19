package guideme.testmod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/**
 * Fabric version of the test mod class: registers the recipe serializer of the test recipe. Fabric API synchronizes
 * recipes by serializer, so the test mod also synchronizes its own (as mods with own recipes in their guides have to).
 */
public class TestMod implements ModInitializer {
    public static final String MOD_ID = "testmod";

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Identifier.fromNamespaceAndPath(MOD_ID, "stick_bucket"),
                StickBucketRecipe.SERIALIZER);
        RecipeSynchronization.synchronizeRecipeSerializer(StickBucketRecipe.SERIALIZER);
    }
}
