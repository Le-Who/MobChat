// SPDX-FileCopyrightText: 2025 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
// Assets CC-BY-NC-SA-4.0; CreatureChat™ trademark © lewho LLC - unauthorized use prohibited
package com.lewho.mixin;

import com.lewho.inventory.MobInventory;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.AbstractVillager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractVillager.class)
public abstract class MixinAbstractVillagerEntity {

    @Shadow @Final @Mutable
    private SimpleContainer inventory;

    @Inject(method = "getInventory", at = @At("HEAD"), cancellable = true)
    private void creaturechat$useChatInventory(CallbackInfoReturnable<SimpleContainer> cir) {
        inventory = MobInventory.nativeInventory((Mob) (Object) this, inventory);
        cir.setReturnValue(inventory);
    }
}
