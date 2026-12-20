package guideme.internal;

import guideme.Guides;
import guideme.PageAnchor;
import guideme.internal.screen.GuideScreen;
import guideme.internal.util.Platform;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ForkJoinPool;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.impl.resource.pack.ModResourcePackCreator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.Commands;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.validation.DirectoryValidator;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Utility class for facilitating the use of the Guide without entering the game.
 * <p>
 * Fabric version: the screen to open is swapped by {@code guideme.fabric.mixin.GuiMixin} (NeoForge:
 * ScreenEvent.Opening) and the mod data packs come from Fabric API's mod pack source (NeoForge: ResourcePackLoader).
 */
public final class GuideOnStartup {
    private static final Logger LOG = LoggerFactory.getLogger(GuideOnStartup.class);

    private static Set<Identifier> guidesToValidate = Set.of();
    @Nullable
    private static ShowOnStartup showOnStartup;
    private static boolean guideOpenedOnce;

    private GuideOnStartup() {
    }

    public static void init() {
        guidesToValidate = getGuideIdsToValidate();
        showOnStartup = getShowOnStartup();
    }

    /**
     * Called whenever a screen is about to open. Returns the screen to open instead.
     */
    @Nullable
    public static Screen onScreenOpening(@Nullable Screen newScreen) {
        if (guidesToValidate.isEmpty() && showOnStartup == null) {
            return newScreen;
        }
        if (!(newScreen instanceof TitleScreen) || guideOpenedOnce) {
            return newScreen;
        }
        guideOpenedOnce = true;
        GuideOnStartup.runDatapackReload();

        for (var guideId : guidesToValidate) {
            var guide = GuideRegistry.getById(guideId);
            if (guide == null) {
                LOG.error("Cannot validate guide '{}' since it does not exist.", guideId);
            } else {
                guide.validateAll();
            }
        }

        if (showOnStartup != null) {
            var guide = Guides.getById(showOnStartup.guideId);
            if (guide == null) {
                LOG.error("Cannot show guide '{}' since it does not exist.", showOnStartup.guideId);
            } else {
                try {
                    var anchor = showOnStartup.anchor;
                    if (anchor == null) {
                        anchor = PageAnchor.page(guide.getStartPage());
                    }
                    return GuideScreen.openNew(guide, anchor);
                } catch (Exception ex) {
                    LOG.error("Failed to open {}", showOnStartup, ex);
                    System.exit(1);
                }
            }
        }
        return newScreen;
    }

    private record ShowOnStartup(Identifier guideId, @Nullable PageAnchor anchor) {
    }

    private static ShowOnStartup getShowOnStartup() {
        var showOnStartup = System.getProperty("guideme.showOnStartup");
        if (showOnStartup == null) {
            return null;
        }

        var parts = showOnStartup.split("!", 2);
        var guideId = Identifier.parse(parts[0]);
        PageAnchor page = null;
        if (parts.length > 1) {
            page = PageAnchor.parse(parts[1]);
        }
        return new ShowOnStartup(guideId, page);
    }

    private static Set<Identifier> getGuideIdsToValidate() {
        Set<Identifier> guidesToValidate = new LinkedHashSet<>();
        var validateGuideIds = System.getProperty("guideme.validateAtStartup");
        if (validateGuideIds != null) {
            var guideIds = validateGuideIds.split(",");
            for (String guideId : guideIds) {
                guidesToValidate.add(Identifier.parse(guideId));
            }
        }
        return guidesToValidate;
    }

    /**
     * Returns a future that resolves when the client finished starting up.
     */
    public static CompletableFuture<Minecraft> afterClientStart() {
        var future = new CompletableFuture<Minecraft>();

        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            CompletableFuture<?> reload;

            if (client.gui.overlay() instanceof LoadingOverlay loadingOverlay) {
                reload = loadingOverlay.reload.done();
            } else {
                reload = CompletableFuture.completedFuture(null);
            }

            reload.whenCompleteAsync((o, throwable) -> {
                if (throwable != null) {
                    future.completeExceptionally(throwable);
                } else {
                    future.complete(client);
                }
            }, client);
        });

        return future;
    }

    /**
     * The pack source of the mods' data packs. Fabric API adds it only to the pack repositories of worlds and servers
     * and has no API for other pack repositories, so its internal pack source is used, like Fabric API does for the
     * world creation screen. Should a later Fabric API move or change it, only the vanilla data packs are loaded
     * instead of failing.
     */
    private static RepositorySource modDataPackSource() {
        try {
            return new ModResourcePackCreator(PackType.SERVER_DATA);
        } catch (LinkageError e) {
            LOG.warn("Fabric API's pack source for the mods' data packs is not available, loading the vanilla data "
                    + "packs only", e);
            return consumer -> {
            };
        }
    }

    // Run a fake datapack reload to properly compile the page (Recipes, Tags, etc.)
    // Only used when we try to compile pages before entering a world (validation, show on startup)
    public static void runDatapackReload() {
        try {
            var layeredAccess = RegistryLayer.createRegistryAccess();

            // The data packs of the mods (NeoForge: ResourcePackLoader.populatePackRepository)
            PackRepository packRepository = new PackRepository(
                    new ServerPacksSource(new DirectoryValidator(path -> false)),
                    modDataPackSource());
            packRepository.reload();
            packRepository.setSelected(packRepository.getAvailableIds());

            var resourceManager = new MultiPackResourceManager(PackType.SERVER_DATA,
                    packRepository.openAllSelected());

            var postponedTags = TagLoader.loadTagsForExistingRegistries(resourceManager,
                    layeredAccess.getLayer(RegistryLayer.STATIC));
            var worldgenLayer = RegistryDataLoader.load(
                    resourceManager,
                    TagLoader.buildUpdatedLookups(layeredAccess.getAccessForLoading(RegistryLayer.WORLD),
                            postponedTags),
                    RegistryDataLoader.WORLD_REGISTRIES,
                    ForkJoinPool.commonPool()).join(); // Fabric: no overload with the postponed tags (NeoForge)
            layeredAccess = layeredAccess.replaceFrom(RegistryLayer.WORLD, worldgenLayer);

            var stuff = ReloadableServerResources.loadResources(
                    resourceManager,
                    layeredAccess,
                    postponedTags,
                    FeatureFlagSet.of(),
                    Commands.CommandSelection.ALL,
                    PermissionSet.ALL_PERMISSIONS,
                    command -> {
                        try {
                            command.run();
                        } catch (Exception e) {
                            e.printStackTrace();
                            throw e;
                        }
                    },
                    command -> {
                        try {
                            command.run();
                        } catch (Exception e) {
                            e.printStackTrace();
                            throw e;
                        }
                    }).get();
            stuff.updateComponentsAndStaticRegistryTags();
            Platform.fallbackClientRecipeManager = stuff.getRecipeManager();
            Platform.fallbackClientRegistryAccess = layeredAccess.compositeAccess();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

}
