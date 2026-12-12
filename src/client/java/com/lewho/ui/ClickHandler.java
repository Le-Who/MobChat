// SPDX-FileCopyrightText: 2025 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
// Assets CC-BY-NC-SA-4.0; CreatureChat™ trademark © lewho LLC - unauthorized use prohibited
package com.lewho.ui;

import com.lewho.chat.ChatDataManager;
import com.lewho.chat.EntityChatData;
import com.lewho.network.ClientPackets;
import com.lewho.utils.ClientEntityFinder;
import com.lewho.utils.UseItemCallbackHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ClickHandler {
    public static final Logger LOGGER = LoggerFactory.getLogger("creaturechat");
    private static boolean wasClicked = false;

    public static void register() {
        UseItemCallback.EVENT.register(UseItemCallbackHelper::handleUseItemAction);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.options.keyUse.isDown()) {
                if (!wasClicked && client.player != null && client.player.getMainHandItem().isEmpty()) {
                    if (handleUseKeyClick(client)) {
                        wasClicked = true;
                    }
                }
            } else {
                wasClicked = false;
            }
        });
    }

    public static boolean shouldCancelAction(Level world) {
        if (world.isClientSide) {
            Minecraft client = Minecraft.getInstance();
            if (client != null && client.options.keyUse.isDown()) {
                return handleUseKeyClick(client);
            }
        }
        return false;
    }

    public static boolean handleUseKeyClick(Minecraft client) {
        Camera camera = client.gameRenderer.getMainCamera();
        if (client.player == null || client.level == null || camera.getEntity() == null
                || camera.getEntity().level() != client.level) return false;

        var hit = BubbleLocationManager.closestHit(camera.getPosition(), new Vec3(camera.getLookVector()));
        if (hit == null) return false;
        Mob entity = ClientEntityFinder.getEntityByUUID(client.level, hit.entityId());
        if (entity == null) return false;

        EntityChatData chatData = ChatDataManager.getClientInstance().entityChatDataMap.get(entity.getStringUUID());
        LOGGER.debug("Clicked region: {}", hit.region());
        if (chatData == null || chatData.status == ChatDataManager.ChatStatus.NONE) {
            ClientPackets.sendGenerateGreeting(entity);
        } else if (chatData.status == ChatDataManager.ChatStatus.DISPLAY) {
            switch (hit.region()) {
                case RIGHT -> {
                    if (chatData.isEndOfMessage()) {
                        client.setScreen(new ChatScreen(entity, client.player));
                    } else {
                        ClientPackets.sendUpdateLineNumber(entity, chatData.currentLineNumber + ChatDataManager.DISPLAY_NUM_LINES);
                    }
                }
                case LEFT -> {
                    if (chatData.currentLineNumber > 0) {
                        ClientPackets.sendUpdateLineNumber(entity, chatData.currentLineNumber - ChatDataManager.DISPLAY_NUM_LINES);
                    }
                }
                case TOP -> ClientPackets.setChatStatus(entity, ChatDataManager.ChatStatus.HIDDEN);
            }
        } else if (chatData.status == ChatDataManager.ChatStatus.HIDDEN) {
            if (chatData.currentMessage.isEmpty()) {
                client.setScreen(new ChatScreen(entity, client.player));
            } else {
                ClientPackets.setChatStatus(entity, ChatDataManager.ChatStatus.DISPLAY);
            }
        }
        return true;
    }
}
