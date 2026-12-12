// SPDX-FileCopyrightText: 2025 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
// Assets CC-BY-NC-SA-4.0; CreatureChat™ trademark © lewho LLC - unauthorized use prohibited
package com.lewho.inventory;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

public class ModMenus {
    public static MenuType<MobInventoryMenu> MOB_INVENTORY;

    public static void register() {
        MOB_INVENTORY = Registry.register(BuiltInRegistries.MENU,
                new ResourceLocation("creaturechat", "mob_inventory"),
                new ExtendedScreenHandlerType<>((syncId, inv, entityId) -> {
                    Mob mob = (Mob) inv.player.level().getEntity(entityId);
                    return new MobInventoryMenu(syncId, inv, new SimpleContainer(15), mob, null);
                }, StreamCodec.of((buf, value) -> buf.writeVarInt(value), FriendlyByteBuf::readVarInt)));
    }

    public static void open(Mob mob, ServerPlayer serverPlayer) {
        ExtendedScreenHandlerFactory<Integer> provider = new ExtendedScreenHandlerFactory<>() {
            @Override
            public Integer getScreenOpeningData(ServerPlayer p) {
                return mob.getId();
            }

            @Override
            public Component getDisplayName() {
                return mob.getDisplayName();
            }

            @Override
            public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player p) {
                return new MobInventoryMenu(syncId, playerInventory, ((ChatInventory) mob).creaturechat$getInventory(), mob, serverPlayer);
            }
        };

        serverPlayer.openMenu(provider);
    }
}
