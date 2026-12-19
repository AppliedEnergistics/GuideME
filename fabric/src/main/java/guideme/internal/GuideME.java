package guideme.internal;

import guideme.internal.command.GuideCommand;
import guideme.internal.command.GuideIdArgument;
import guideme.internal.command.PageAnchorArgument;
import guideme.internal.item.GuideItem;
import guideme.internal.network.OpenGuideRequest;
import java.util.Objects;
import java.util.function.Supplier;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.ArgumentTypeRegistry;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.commands.synchronization.SingletonArgumentInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/**
 * Fabric version of the NeoForge mod class: registers the guide item, its data component, the command argument types,
 * the network payload and the server commands.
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
    public static final DataComponentType<ResourceLocation> GUIDE_ID_COMPONENT = DataComponentType
            .<ResourceLocation>builder()
            .networkSynchronized(ResourceLocation.STREAM_CODEC)
            .persistent(ResourceLocation.CODEC)
            .build();

    /**
     * The click sound of the guide. Registered on both sides (NeoForge registers it on the client only): Fabric syncs
     * the sound event registry, so client and server must agree on it.
     */
    static final SoundEvent GUIDE_CLICK_SOUND = SoundEvent.createVariableRangeEvent(makeId("guide.click"));

    @Override
    public void onInitialize() {
        ArgumentTypeRegistry.registerArgumentType(makeId("guide_id"), GuideIdArgument.class,
                SingletonArgumentInfo.contextFree(GuideIdArgument::argument));
        ArgumentTypeRegistry.registerArgumentType(makeId("page_anchor"), PageAnchorArgument.class,
                SingletonArgumentInfo.contextFree(PageAnchorArgument::argument));

        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, makeId("guide_id"), GUIDE_ID_COMPONENT);
        guideItem = Registry.register(BuiltInRegistries.ITEM, makeId("guide"), new GuideItem(GuideItem.PROPERTIES));
        Registry.register(BuiltInRegistries.SOUND_EVENT, GUIDE_CLICK_SOUND.getLocation(), GUIDE_CLICK_SOUND);

        PayloadTypeRegistry.playS2C().register(OpenGuideRequest.TYPE, OpenGuideRequest.STREAM_CODEC);

        CommandRegistrationCallback.EVENT
                .register((dispatcher, registryAccess, environment) -> GuideCommand.register(dispatcher));
    }

    public static ResourceLocation makeId(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
