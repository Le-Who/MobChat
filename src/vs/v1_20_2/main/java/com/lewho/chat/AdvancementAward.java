// SPDX-FileCopyrightText: 2025 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
// Assets CC-BY-NC-SA-4.0; CreatureChat™ trademark © lewho LLC - unauthorized use prohibited
package com.lewho.chat;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class AdvancementAward {
    private static final Logger LOGGER = LoggerFactory.getLogger("creaturechat");

    static void award(ServerPlayer player, ResourceLocation id) {
        if (player == null) {
            return;
        }
        MinecraftServer server = player.getServer();
        AdvancementHolder adv = server.getAdvancements().get(id);
        if (adv != null) {
            boolean awarded = player.getAdvancements().award(adv, "triggered");
            if (!awarded) {
                LOGGER.info("Unable to award advancement {} to {}", id, player.getScoreboardName());
            }
        } else {
            LOGGER.info("Advancement {} not found for {}", id, player.getScoreboardName());
        }
    }
}
