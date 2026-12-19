package guideme.fabric;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import guideme.internal.GuideRegistry;
import guideme.internal.item.GuideItem;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The model of the generic guide item on Fabric: shows the item model of the guide that the stack belongs to (the
 * "model" of the guide's item settings), else guideme:item/guide_base. On NeoForge this is the custom model loader
 * guideme:guide_item_dispatcher (GuideItemDispatchUnbakedModel), which bakes the guide models on demand; Fabric has no
 * custom model loaders, so this replaces the model guideme:item/guide while it loads and bakes the base model and the
 * models of all known guides with it.
 */
public final class GuideItemModelPlugin implements PreparableModelLoadingPlugin<Set<ResourceLocation>> {
    private static final Logger LOG = LoggerFactory.getLogger(GuideItemModelPlugin.class);

    private static final ResourceLocation GUIDE_MODEL_ID = GuideItem.ID.withPrefix("item/");

    /**
     * Collects the item models of the data driven guides (assets/<ns>/guideme_guides/*.json) and of the guides
     * registered in code.
     */
    public static CompletableFuture<Set<ResourceLocation>> loadGuideItemModels(ResourceManager resourceManager,
            Executor executor) {
        return CompletableFuture.supplyAsync(() -> {
            Set<ResourceLocation> models = new LinkedHashSet<>();
            for (var entry : resourceManager.listResources("guideme_guides", id -> id.getPath().endsWith(".json"))
                    .entrySet()) {
                try (Reader reader = entry.getValue().openAsReader()) {
                    readModel(JsonParser.parseReader(reader), models);
                } catch (Exception e) {
                    LOG.warn("Failed to read the item model of guide {}", entry.getKey(), e);
                }
            }
            for (var guide : GuideRegistry.getStaticGuides()) {
                guide.getItemSettings().itemModel().ifPresent(models::add);
            }
            return models;
        }, executor);
    }

    private static void readModel(JsonElement json, Set<ResourceLocation> models) {
        if (json.isJsonObject() && json.getAsJsonObject().get("item_settings") instanceof JsonElement settings
                && settings.isJsonObject()
                && settings.getAsJsonObject().get("model") instanceof JsonElement model && model.isJsonPrimitive()) {
            models.add(ResourceLocation.parse(model.getAsString()));
        }
    }

    @Override
    public void onInitializeModelLoader(Set<ResourceLocation> guideModels, ModelLoadingPlugin.Context context) {
        context.modifyModelOnLoad().register((model, ctx) -> {
            if (GUIDE_MODEL_ID.equals(ctx.resourceId())) {
                return new DispatchUnbakedModel(guideModels);
            }
            return model;
        });
    }

    private record DispatchUnbakedModel(Set<ResourceLocation> guideModels) implements UnbakedModel {
        @Override
        public Collection<ResourceLocation> getDependencies() {
            var result = new ArrayList<ResourceLocation>();
            result.add(GuideItem.BASE_MODEL_ID);
            result.addAll(guideModels);
            return result;
        }

        @Override
        public void resolveParents(Function<ResourceLocation, UnbakedModel> resolver) {
            for (var id : getDependencies()) {
                resolver.apply(id).resolveParents(resolver);
            }
        }

        @Override
        public BakedModel bake(ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state) {
            var baseModel = baker.bake(GuideItem.BASE_MODEL_ID, state);
            Map<ResourceLocation, BakedModel> bakedGuideModels = new HashMap<>();
            for (var id : guideModels) {
                var baked = baker.bake(id, state);
                if (baked != null) {
                    bakedGuideModels.put(id, baked);
                }
            }

            var overrides = new ItemOverrides() {
                @Override
                public @Nullable BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level,
                        @Nullable LivingEntity entity, int seed) {
                    var guideId = GuideItem.getGuideId(stack);
                    if (guideId != null) {
                        var guide = GuideRegistry.getById(guideId);
                        if (guide != null && guide.getItemSettings().itemModel().isPresent()) {
                            var guideModel = bakedGuideModels.get(guide.getItemSettings().itemModel().get());
                            if (guideModel != null) {
                                return guideModel;
                            }
                        }
                    }

                    return baseModel;
                }
            };

            return new DispatchModel(baseModel, overrides);
        }
    }

    private static final class DispatchModel extends ForwardingBakedModel {
        private final ItemOverrides overrides;

        DispatchModel(BakedModel baseModel, ItemOverrides overrides) {
            this.wrapped = baseModel;
            this.overrides = overrides;
        }

        @Override
        public ItemOverrides getOverrides() {
            return overrides;
        }
    }
}
