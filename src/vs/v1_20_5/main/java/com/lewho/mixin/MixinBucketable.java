// SPDX-FileCopyrightText: 2025 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
// Assets CC-BY-NC-SA-4.0; CreatureChat™ trademark © lewho LLC - unauthorized use prohibited
package com.lewho.mixin;

import com.lewho.chat.ChatDataManager;
import com.lewho.utils.NbtCompoundHelper;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Bucketable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

@Mixin(Bucketable.class)
public interface MixinBucketable {
    @Inject(
            method = "saveDefaultDataToBucketTag(Lnet/minecraft/world/entity/Mob;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("TAIL")
    )
    private static void addCCUUIDToStack(Mob entity, ItemStack stack, CallbackInfo ci) {
        UUID originalUUID = entity.getUUID();
        LoggerFactory.getLogger("creaturechat").info("Saving bucketed entity UUID {}", originalUUID);

        DataComponentType<CustomData> type = DataComponents.BUCKET_ENTITY_DATA;
        CustomData component = stack.getOrDefault(type, CustomData.of(new CompoundTag()));
        CompoundTag data = component.copyTag();
        NbtCompoundHelper.putUuid(data, "CCUUID", originalUUID);
        stack.set(type, CustomData.of(data));
    }

    @Inject(
            method = "loadDefaultDataFromBucketTag(Lnet/minecraft/world/entity/Mob;Lnet/minecraft/nbt/CompoundTag;)V",
            at = @At("TAIL")
    )
    private static void readCCUUIDFromNbt(Mob entity, CompoundTag nbt, CallbackInfo ci) {
        UUID newUUID = entity.getUUID();
        UUID originalUUID = NbtCompoundHelper.getUuid(nbt, "CCUUID");
        if (originalUUID != null && !originalUUID.equals(newUUID)) {
            ChatDataManager.getServerInstance().updateUUID(originalUUID.toString(), newUUID.toString());
        }
    }
}
