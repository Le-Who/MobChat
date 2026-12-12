// SPDX-FileCopyrightText: 2025 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
// Assets CC-BY-NC-SA-4.0; CreatureChat™ trademark © lewho LLC – unauthorized use prohibited
package com.lewho.mixin;

import com.lewho.chat.ChatDataManager;
import com.lewho.inventory.MobInventory;
import com.lewho.utils.NbtCompoundHelper;
import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(Entity.class)
public abstract class MixinEntityChatData {

    @Shadow
    public abstract UUID getUUID();

    @Inject(method = "saveWithoutId(Lnet/minecraft/world/level/storage/ValueOutput;)V",
            at = @At("TAIL"))
    private void writeChatData(ValueOutput valueOutput, CallbackInfo ci) {
        UUID uuid = this.getUUID();
        if (ChatDataManager.getServerInstance().hasCharacter(uuid.toString())) {
            valueOutput.store("CCUUID", UUIDUtil.CODEC, uuid);
        }
    }

    @Inject(method = "load(Lnet/minecraft/world/level/storage/ValueInput;)V",
            at = @At("TAIL"))
    private void readChatData(ValueInput valueInput, CallbackInfo ci) {
        MobInventory.finishLoad(this);
        UUID current = this.getUUID();

        UUID original = valueInput.read("CCUUID", Codec.PASSTHROUGH)
                .map(raw -> NbtCompoundHelper.decodeUuid(raw.getValue())).orElse(null);
        if (original != null && !original.equals(current)) {
            ChatDataManager.getServerInstance().updateUUID(original.toString(), current.toString());
        }
    }
}
