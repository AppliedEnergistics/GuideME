package guideme.internal;

import guideme.Guide;
import guideme.PageAnchor;
import guideme.color.LightDarkMode;
import guideme.fabric.FabricClientConfig;
import guideme.fabric.FabricGuideClientCommand;
import guideme.fabric.GuideItemModelPlugin;
import guideme.internal.command.StructureCommands;
import guideme.internal.hotkey.OpenGuideHotkey;
import guideme.internal.network.OpenGuideRequest;
import guideme.internal.screen.GlobalInMemoryHistory;
import guideme.internal.screen.GuideNavigation;
import guideme.internal.search.GuideSearch;
import guideme.render.GuiAssets;
import guideme.scene.GuidebookLevelRenderer;
import java.util.Objects;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.sounds.SoundEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fabric version of the NeoForge client mod class. The public methods are the same; the NeoForge events are replaced by
 * Fabric API callbacks and the mixins in {@code guideme.fabric.mixin}.
 */
public class GuideMEClient implements ClientModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger(GuideMEClient.class);

    private static GuideMEClient INSTANCE;

    public static final ResourceLocation GUIDE_CLICK_ID = GuideME.makeId("guide.click");
    public static SoundEvent GUIDE_CLICK_EVENT = GuideME.GUIDE_CLICK_SOUND;

    private final GuideSearch search = new GuideSearch();

    private FabricClientConfig clientConfig;

    @Override
    public void onInitializeClient() {
        INSTANCE = this;
        GuideME.PROXY = new GuideMEClientProxy();

        clientConfig = new FabricClientConfig(FabricLoader.getInstance().getConfigDir().resolve("guideme.toml"));

        KeyBindingHelper.registerKeyBinding(OpenGuideHotkey.getHotkey());

        ClientCommandRegistrationCallback.EVENT
                .register((dispatcher, buildContext) -> FabricGuideClientCommand.register(dispatcher));
        // These are meant for command blocks only usable in single player (registered on the integrated server)
        CommandRegistrationCallback.EVENT
                .register((dispatcher, registryAccess, environment) -> StructureCommands.register(dispatcher));

        OpenGuideHotkey.init();

        PreparableModelLoadingPlugin.register(GuideItemModelPlugin::loadGuideItemModels, new GuideItemModelPlugin());

        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new FabricReloadListener());

        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            search.processWork();
            processDevWatchers();
            GuidebookLevelRenderer.freeUnusedMeshCaches();
        });
        // GuidebookLevelRenderer.freeMeshCaches() after model baking and GuiAssets.resetSprites() after the GUI atlas
        // was stitched are called by mixins (ModelManagerMixin, TextureAtlasMixin)

        ClientPlayNetworking.registerGlobalReceiver(OpenGuideRequest.TYPE, (payload, context) -> {
            var anchor = payload.pageAnchor().orElse(null);
            if (anchor != null) {
                GuideMEProxy.instance().openGuide(context.player(), payload.guideId(), anchor);
            } else {
                GuideMEProxy.instance().openGuide(context.player(), payload.guideId());
            }
        });

        GuideOnStartup.init();
    }

    private void processDevWatchers() {
        for (var guide : GuideRegistry.getAll()) {
            guide.tick();
        }
    }

    public static LightDarkMode currentLightDarkMode() {
        return LightDarkMode.LIGHT_MODE;
    }

    /**
     * Called by TextureAtlasMixin after an atlas was stitched (NeoForge: TextureAtlasStitchedEvent).
     */
    public static void onAtlasStitched(ResourceLocation atlas) {
        if (atlas.equals(GuiAssets.GUI_SPRITE_ATLAS)) {
            GuiAssets.resetSprites();
        }
    }

    public static GuideMEClient instance() {
        return Objects.requireNonNull(INSTANCE, "Mod is not initialized");
    }

    public boolean isShowDebugGuiOverlays() {
        return clientConfig.showDebugGuiOverlays.getAsBoolean();
    }

    public boolean isAdaptiveScalingEnabled() {
        return clientConfig.adaptiveScaling.getAsBoolean();
    }

    public boolean isIgnoreTranslatedGuides() {
        return clientConfig.ignoreTranslatedGuides.getAsBoolean();
    }

    public boolean isHideMissingRecipeErrors() {
        return clientConfig.hideMissingRecipeErrors.getAsBoolean();
    }

    public boolean isFullWidthLayout() {
        return clientConfig.fullWidthLayout.getAsBoolean();
    }

    public void setFullWidthLayout(boolean fullWidth) {
        if (fullWidth != isFullWidthLayout()) {
            clientConfig.fullWidthLayout.set(fullWidth);
            clientConfig.save();
            var minecraft = Minecraft.getInstance();
            var screen = minecraft.screen;
            if (screen != null) {
                var window = minecraft.getWindow();
                screen.resize(minecraft, window.getGuiScaledWidth(), window.getGuiScaledHeight());
            }
        }
    }

    public static boolean openGuideAtPreviousPage(Guide guide, ResourceLocation initialPage) {
        try {
            var history = GlobalInMemoryHistory.get(guide);
            var historyPage = history.current();
            if (historyPage.isPresent()) {
                GuideNavigation.navigateTo(guide, historyPage.get());
            } else {
                GuideNavigation.navigateTo(guide, PageAnchor.page(initialPage));
            }
            return true;
        } catch (Exception e) {
            LOG.error("Failed to open guide.", e);
            return false;
        }
    }

    public static boolean openGuideAtAnchor(Guide guide, PageAnchor anchor) {
        try {
            GuideNavigation.navigateTo(guide, anchor);
            return true;
        } catch (Exception e) {
            LOG.error("Failed to open guide at {}.", anchor, e);
            return false;
        }
    }

    public GuideSearch getSearch() {
        return search;
    }

    /**
     * The guide reload listener with the id Fabric needs (it is package-private, so it is subclassed here).
     */
    private static class FabricReloadListener extends GuideReloadListener
            implements IdentifiableResourceReloadListener {
        @Override
        public ResourceLocation getFabricId() {
            return GuideME.makeId("guides");
        }
    }
}
