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

/**
 * Creates a {@link Blitter} to draw fluids into the user interface.
 * <p>
 * Fabric version: fluids are passed as {@link Fluid} (NeoForge: FluidStack); the sprite and tint come from the vanilla
 * fluid models like on NeoForge (without NeoForge's fluid tint sources).
 */
public final class FluidBlitter {

    private FluidBlitter() {
    }

    public static Blitter create(Fluid fluid) {
        var modelSet = Minecraft.getInstance().getModelManager().getFluidStateModelSet();
        var state = fluid.defaultFluidState();
        var model = modelSet.get(state);
        int tintColor = model.tintSource() != null ? model.tintSource().color(state.createLegacyBlock()) : -1;

        return Blitter.sprite(model.stillMaterial().sprite())
                .colorRgb(tintColor)
                // Most fluid texture have transparency, but we want an opaque slot
                .blending(false);
    }

}
