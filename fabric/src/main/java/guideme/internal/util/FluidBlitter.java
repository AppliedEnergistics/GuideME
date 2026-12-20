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

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * Creates a {@link Blitter} to draw fluids into the user interface.
 * <p>
 * Fabric version: fluids are passed as {@link Fluid} (NeoForge: FluidStack); the sprite and tint come from the vanilla
 * fluid models (without NeoForge's fluid tint sources, see {@link #getTintColor}).
 */
public final class FluidBlitter {

    /**
     * The color of water outside a level, which NeoForge's water tint source returns for fluids and fluid stacks.
     */
    private static final int DEFAULT_WATER_COLOR = 0xFF3F76E4;

    private FluidBlitter() {
    }

    public static Blitter create(Fluid fluid) {
        var modelSet = Minecraft.getInstance().getModelManager().getFluidStateModelSet();
        var model = modelSet.get(fluid.defaultFluidState());

        return Blitter.sprite(model.stillMaterial().sprite())
                .colorRgb(getTintColor(fluid))
                // Most fluid texture have transparency, but we want an opaque slot
                .blending(false);
    }

    /**
     * The tint of a fluid outside a level, like NeoForge's {@code FluidTintSource.color(FluidState)}: the vanilla tint
     * source of the fluid model, except for water, whose vanilla tint source only tints in a level (NeoForge replaces
     * it with one that returns the default water color).
     */
    public static int getTintColor(Fluid fluid) {
        var modelSet = Minecraft.getInstance().getModelManager().getFluidStateModelSet();
        var state = fluid.defaultFluidState();
        var tintSource = modelSet.get(state).tintSource();
        if (tintSource == null) {
            return -1;
        }
        int color = tintSource.color(state.createLegacyBlock());
        if (color == -1 && fluid == Fluids.WATER) {
            return DEFAULT_WATER_COLOR;
        }
        return color;
    }

}
