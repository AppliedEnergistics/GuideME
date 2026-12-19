package guideme.internal;

import guideme.internal.command.GuideCommand;
import guideme.internal.command.GuideIdArgument;
import guideme.internal.command.PageAnchorArgument;
import guideme.internal.item.GuideItem;
import guideme.internal.network.OpenGuideRequest;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.ArgumentTypeRegistry;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import net.minecraft.commands.synchronization.SingletonArgumentInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * Fabric version of the NeoForge mod class: registers the guide item, its data component, the command argument types,
 * the network payload, the server commands and the recipes synchronized to the client.
 */
public class GuideME implements ModInitializer {
    static GuideMEProxy PROXY = new GuideMEServerProxy();

    public static final String MOD_ID = "guideme";

    private static GuideItem guideItem;

    public static final Supplier<GuideItem> GUIDE_ITEM = () -> Objects.requireNonNull(guideItem,
            "GuideME is not initialized");

    /**
     * Attaches the guide ID to a generic guide item.
     */
    public static final DataComponentType<Identifier> GUIDE_ID_COMPONENT = DataComponentType
            .<Identifier>builder()
            .networkSynchronized(Identifier.STREAM_CODEC)
            .persistent(Identifier.CODEC)
            .build();

    /**
     * The click sound of the guide. Registered on both sides (NeoForge registers it on the client only): Fabric syncs
     * the sound event registry, so client and server must agree on it.
     */
    static final SoundEvent GUIDE_CLICK_SOUND = SoundEvent.createVariableRangeEvent(makeId("guide.click"));

    /**
     * The recipe types for which GuideME has default handlers (as on NeoForge). A method, not a constant: the tests use
     * this class without a bootstrapped game.
     */
    static List<RecipeType<?>> synchronizedRecipeTypes() {
        return List.of(
                RecipeType.CRAFTING,
                RecipeType.BLASTING,
                RecipeType.SMELTING,
                RecipeType.SMITHING);
    }

    /**
     * The vanilla serializers of the recipes of {@link #synchronizedRecipeTypes()}. Fabric API synchronizes recipes by
     * serializer (NeoForge: by type), so the recipes of other mods' serializers reach the client only when those mods
     * synchronize them with {@link RecipeSynchronization}.
     */
    private static List<RecipeSerializer<?>> synchronizedRecipeSerializers() {
        return List.of(
                RecipeSerializer.SHAPED_RECIPE,
                RecipeSerializer.SHAPELESS_RECIPE,
                RecipeSerializer.TRANSMUTE,
                RecipeSerializer.ARMOR_DYE,
                RecipeSerializer.BOOK_CLONING,
                RecipeSerializer.MAP_CLONING,
                RecipeSerializer.MAP_EXTENDING,
                RecipeSerializer.FIREWORK_ROCKET,
                RecipeSerializer.FIREWORK_STAR,
                RecipeSerializer.FIREWORK_STAR_FADE,
                RecipeSerializer.TIPPED_ARROW,
                RecipeSerializer.BANNER_DUPLICATE,
                RecipeSerializer.SHIELD_DECORATION,
                RecipeSerializer.REPAIR_ITEM,
                RecipeSerializer.DECORATED_POT_RECIPE,
                RecipeSerializer.BLASTING_RECIPE,
                RecipeSerializer.SMELTING_RECIPE,
                RecipeSerializer.SMITHING_TRANSFORM,
                RecipeSerializer.SMITHING_TRIM);
    }

    @Override
    public void onInitialize() {
        ArgumentTypeRegistry.registerArgumentType(makeId("guide_id"), GuideIdArgument.class,
                SingletonArgumentInfo.contextFree(GuideIdArgument::argument));
        ArgumentTypeRegistry.registerArgumentType(makeId("page_anchor"), PageAnchorArgument.class,
                SingletonArgumentInfo.contextFree(PageAnchorArgument::argument));

        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, makeId("guide_id"), GUIDE_ID_COMPONENT);
        guideItem = (GuideItem) Items.registerItem(ResourceKey.create(Registries.ITEM, makeId("guide")),
                GuideItem::new, GuideItem.PROPERTIES);
        Registry.register(BuiltInRegistries.SOUND_EVENT, GUIDE_CLICK_SOUND.location(), GUIDE_CLICK_SOUND);

        PayloadTypeRegistry.playS2C().register(OpenGuideRequest.TYPE, OpenGuideRequest.STREAM_CODEC);

        CommandRegistrationCallback.EVENT
                .register((dispatcher, registryAccess, environment) -> GuideCommand.register(dispatcher));

        synchronizedRecipeSerializers().forEach(RecipeSynchronization::synchronizeRecipeSerializer);
    }

    public static Identifier makeId(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
