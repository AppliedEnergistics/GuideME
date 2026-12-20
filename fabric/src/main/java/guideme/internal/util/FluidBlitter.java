/*
 * This file is part of Applied Energistics 2.
 * Copyright (c) 2021, TeamAppliedEnergistics, All rights reserved.
 *
 * Applied Energistics 2 is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Applied Energistics 2 is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Applied Energistics 2.  If not, see <http://www.gnu.org/licenses/lgpl>.
 */

package guideme.internal.util;

import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.material.Fluid;

/**
 * Creates a {@link Blitter} to draw fluids into the user interface.
 * <p>
 * Fabric version: the sprite and tint come from Fabric API's fluid render handlers (NeoForge:
 * IClientFluidTypeExtensions), and fluids are passed as {@link Fluid} (NeoForge: FluidStack).
 */
public final class FluidBlitter {

    private FluidBlitter() {
    }

    public static Blitter create(Fluid fluid) {
        return Blitter.sprite(getStillSprite(fluid))
                .colorRgb(getTintColor(fluid))
                // Most fluid texture have transparency, but we want an opaque slot
                .blending(false);
    }

    /**
     * The still and flowing sprite of a fluid (either may be null if the fluid has no render handler).
     */
    public static TextureAtlasSprite[] getSprites(Fluid fluid) {
        var handler = FluidRenderHandlerRegistry.INSTANCE.get(fluid);
        if (handler == null) {
            return new TextureAtlasSprite[2];
        }
        return handler.getFluidSprites(null, null, fluid.defaultFluidState());
    }

    /**
     * The still sprite of a fluid, or the missing texture if the fluid has no render handler or sprite (NeoForge: the
     * block atlas also returns its missing texture for fluids without a still texture).
     */
    public static TextureAtlasSprite getStillSprite(Fluid fluid) {
        var sprites = getSprites(fluid);
        if (sprites.length > 0 && sprites[0] != null) {
            return sprites[0];
        }
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(MissingTextureAtlasSprite.getLocation());
    }

    public static int getTintColor(Fluid fluid) {
        var handler = FluidRenderHandlerRegistry.INSTANCE.get(fluid);
        return handler != null ? handler.getFluidColor(null, null, fluid.defaultFluidState()) : -1;
    }
}
