// SPDX-FileCopyrightText: 2025 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
// Assets CC-BY-NC-SA-4.0; CreatureChat™ trademark © lewho LLC - unauthorized use prohibited
package com.lewho.mixin;

import com.lewho.chat.ChatDataManager;
import com.lewho.chat.EntityChatData;
import com.lewho.inventory.ChatInventory;
import com.lewho.inventory.ModMenus;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import com.lewho.inventory.MobInventory;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mojang.serialization.Codec;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
public class MixinMobEntity implements ChatInventory, HasCustomInventoryScreen {

    private final MobInventory creaturechat$inventory = new MobInventory();

    @Override
    public MobInventory creaturechat$getInventory() {
        return creaturechat$inventory;
    }

    @Override
    public void openCustomInventoryScreen(Player player) {
        Mob mob = (Mob) (Object) this;
        if (player instanceof ServerPlayer serverPlayer && !(mob instanceof Villager || mob instanceof TamableAnimal)) {
            ModMenus.open(mob, serverPlayer);
        }
    }

    @Inject(method = "interact", at = @At("HEAD"), cancellable = true)
    private void creaturechat$openInventory(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        Mob mob = (Mob) (Object) this;
        if (!(player instanceof ServerPlayer serverPlayer) || player.level().isClientSide()
                || hand != InteractionHand.MAIN_HAND || !player.isSecondaryUseActive()
                || mob instanceof Villager || mob instanceof TamableAnimal) return;
        EntityChatData data = ChatDataManager.getServerInstance().entityChatDataMap.get(mob.getStringUUID());
        if (data == null || data.status == ChatDataManager.ChatStatus.NONE) return;
        ModMenus.open(mob, serverPlayer);
        cir.setReturnValue(InteractionResult.SUCCESS);
    }

    @Inject(method = "addAdditionalSaveData", at = @At("RETURN"))
    private void creaturechat$saveInventory(ValueOutput tag, CallbackInfo ci) {
        if ((Object) this instanceof InventoryCarrier carrier) {
            tag.putBoolean(MobInventory.SHARED, carrier.getInventory() == creaturechat$inventory);
        }
        ValueOutput.ValueOutputList items = tag.childrenList("CreatureChatInventory");
        for (int slot = 0; slot < creaturechat$inventory.getContainerSize(); slot++) {
            ItemStack stack = creaturechat$inventory.getPersistentItem(slot);
            if (!stack.isEmpty()) {
                ValueOutput entry = items.addChild();
                entry.putByte("Slot", (byte) slot);
                entry.store("Item", ItemStack.CODEC, stack);
            }
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
    private void creaturechat$loadInventory(ValueInput tag, CallbackInfo ci) {
        if ((Object) this instanceof InventoryCarrier) {
            creaturechat$inventory.beginLoad(
                    tag.read(MobInventory.SHARED, Codec.PASSTHROUGH).map(raw -> raw.getValue()).orElse(null),
                    tag.read("CreatureChatInventory", Codec.PASSTHROUGH).map(raw -> raw.getValue()).orElse(null),
                    tag.read("Inventory", Codec.PASSTHROUGH).map(raw -> raw.getValue()).orElse(null),
                    tag.read("equipment", Codec.PASSTHROUGH).map(raw -> raw.getValue()).orElse(null));
        }
        tag.childrenList("CreatureChatInventory").ifPresent(list -> {
            if (!list.isEmpty()) {
                ValueInput first = list.stream().findFirst().orElse(null);
                if (first != null && first.child("Item").isPresent()) {
                    for (ValueInput wrapper : list) {
                        int slot = wrapper.getByteOr("Slot", (byte) 0) & 255;
                        if (slot >= 0 && slot < creaturechat$inventory.getContainerSize()) {
                            wrapper.read("Item", ItemStack.CODEC)
                                .ifPresent(stack -> creaturechat$inventory.setItem(slot, stack));
                        }
                    }
                    return;
                }
            }
            tag.list("CreatureChatInventory", ItemStack.CODEC)
                .ifPresent(creaturechat$inventory::fromItemList);
        });
    }

}
