package guideme.internal;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableMultimap;
import guideme.Guide;
import guideme.PageAnchor;
import guideme.color.LightDarkMode;
import guideme.fabric.FabricClientConfig;
import guideme.fabric.FabricGuideClientCommand;
import guideme.internal.command.StructureCommands;
import guideme.internal.hotkey.OpenGuideHotkey;
import guideme.internal.item.GuideItemDispatchUnbaked;
import guideme.internal.network.OpenGuideRequest;
import guideme.internal.scene.ScenePictureInPictureRenderer;
import guideme.internal.screen.GlobalInMemoryHistory;
import guideme.internal.screen.GuideNavigation;
import guideme.internal.search.GuideSearch;
import guideme.internal.siteexport.SiteExportOnStartup;
import guideme.navigation.NavigationNode;
import guideme.render.GuiAssets;
import guideme.scene.GuidebookLevelRenderer;
import guideme.scene.SceneMeshFeatureRenderer;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.recipe.v1.sync.ClientRecipeSynchronizedEvent;
import net.fabricmc.fabric.api.client.rendering.v1.FeatureRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.Registry;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.PackType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fabric version of the NeoForge client mod class. The public methods are the same; the NeoForge events are replaced by
 * Fabric API callbacks and the mixins in {@code guideme.fabric.mixin}.
 */
public class GuideMEClient implements ClientModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger(GuideMEClient.class);

    public static final KeyMapping.Category KEYBIND_CATEGORY = KeyMapping.Category
            .register(GuideME.makeId("category"));

    private static GuideMEClient INSTANCE;

    public static final Identifier GUIDE_CLICK_ID = GuideME.makeId("guide.click");
    public static SoundEvent GUIDE_CLICK_EVENT = GuideME.GUIDE_CLICK_SOUND;

    private final GuideSearch search = new GuideSearch();

    private RecipeMap recipeMap = RecipeMap.EMPTY;
    private Set<RecipeType<?>> availableRecipeTypes = Set.of();

    private FabricClientConfig clientConfig;

    @Override
    public void onInitializeClient() {
        INSTANCE = this;
        GuideME.PROXY = new GuideMEClientProxy();

        clientConfig = new FabricClientConfig(FabricLoader.getInstance().getConfigDir().resolve("guideme.toml"));

        KeyMappingHelper.registerKeyMapping(OpenGuideHotkey.getHotkey());

        ClientCommandRegistrationCallback.EVENT
                .register((dispatcher, buildContext) -> FabricGuideClientCommand.register(dispatcher));
        // These are meant for command blocks only usable in single player (registered on the integrated server)
        CommandRegistrationCallback.EVENT
                .register((dispatcher, registryAccess, environment) -> StructureCommands.register(dispatcher));

        OpenGuideHotkey.init();

        // NeoForge: RegisterEvent for ClientRegistries.ITEM_MODEL_TYPE
        Registry.register(BuiltInClientRegistries.ITEM_MODEL_TYPE, GuideItemDispatchUnbaked.ID,
                GuideItemDispatchUnbaked.CODEC);
        // NeoForge: RegisterPictureInPictureRenderersEvent
        PictureInPictureRendererRegistry.register(context -> new ScenePictureInPictureRenderer());
        // NeoForge: RegisterFeatureRenderersEvent
        FeatureRendererRegistry.register(SceneMeshFeatureRenderer.TYPE, SceneMeshFeatureRenderer::new);
        // NeoForge also registers the render pipelines (RegisterRenderPipelinesEvent) to precompile them; on Fabric
        // they are compiled when first used

        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(GuideReloadListener.ID,
                new GuideReloadListener());

        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            search.processWork();
            processDevWatchers();
        });
        // GuiAssets.resetSprites() after the GUI atlas was stitched is called by TextureAtlasMixin

        // NeoForge: RecipesReceivedEvent and ClientPlayerNetworkEvent.LoggingIn / LoggingOut
        ClientRecipeSynchronizedEvent.EVENT.register((client, recipes) -> {
            recipeMap = toRecipeMap(recipes.recipes());
            var types = new HashSet<RecipeType<?>>(GuideME.synchronizedRecipeTypes());
            recipes.recipes().forEach(holder -> types.add(holder.value().getType()));
            availableRecipeTypes = Set.copyOf(types);
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> invalidateNavigationIcons());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            recipeMap = RecipeMap.EMPTY;
            availableRecipeTypes = Set.of();
            invalidateNavigationIcons();
            GuidebookLevelRenderer.getInstance().clearCache();
        });

        ClientPlayNetworking.registerGlobalReceiver(OpenGuideRequest.TYPE, (payload, context) -> {
            var anchor = payload.pageAnchor().orElse(null);
            if (anchor != null) {
                GuideMEProxy.instance().openGuide(context.player(), payload.guideId(), anchor);
            } else {
                GuideMEProxy.instance().openGuide(context.player(), payload.guideId());
            }
        });

        // NeoForge: ClientStoppingEvent
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> GuidebookLevelRenderer.closeInstance());

        GuideOnStartup.init();
        SiteExportOnStartup.init();
    }

    /**
     * The recipe map of the synchronized recipes (vanilla builds it only from a registry lookup since 26.3).
     */
    private static RecipeMap toRecipeMap(Collection<RecipeHolder<?>> recipes) {
        var byType = ImmutableMultimap.<RecipeType<?>, RecipeHolder<?>>builder();
        var byKey = ImmutableMap.<ResourceKey<Recipe<?>>, RecipeHolder<?>>builder();
        for (var holder : recipes) {
            byType.put(holder.value().getType(), holder);
            byKey.put(holder.id(), holder);
        }
        return new RecipeMap(byType.build(), byKey.buildKeepingLast());
    }

    /**
     * Navigation icons are item stacks, which can only be created while the dynamic registries are available (i.e.
     * while connected to a world). Drop the cached icons whenever that changes.
     */
    private static void invalidateNavigationIcons() {
        for (var guide : GuideRegistry.getAll()) {
            invalidateNavigationIcons(guide.getNavigationTree().getRootNodes());
        }
    }

    private static void invalidateNavigationIcons(List<NavigationNode> nodes) {
        for (var node : nodes) {
            var iconFactory = node.iconFactory();
            if (iconFactory != null) {
                iconFactory.invalidate();
            }
            invalidateNavigationIcons(node.children());
        }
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
    public static void onAtlasStitched(Identifier atlas) {
        if (atlas.equals(AtlasIds.GUI)) {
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
            var screen = minecraft.gui.screen();
            if (screen != null) {
                var window = minecraft.getWindow();
                screen.resize(window.getGuiScaledWidth(), window.getGuiScaledHeight());
            }
        }
    }

    public static boolean openGuideAtPreviousPage(Guide guide, Identifier initialPage) {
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

    public RecipeMap getRecipeMap() {
        return recipeMap;
    }

    public boolean isRecipeTypeAvailable(RecipeType<?> recipeType) {
        return availableRecipeTypes.contains(recipeType);
    }
}
