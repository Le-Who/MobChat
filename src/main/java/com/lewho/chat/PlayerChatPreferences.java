// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.chat;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lewho.utils.AtomicFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class PlayerChatPreferences {
    private static final Logger LOGGER = LoggerFactory.getLogger("creaturechat");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private Map<String, Boolean> showOtherNpcRepliesByPlayer = new HashMap<>();
    private transient boolean loadFailed;

    public boolean getShowOtherNpcReplies(UUID playerId) {
        if (playerId == null) {
            return true;
        }
        return !Boolean.FALSE.equals(showOtherNpcRepliesByPlayer.get(playerId.toString()));
    }

    public void setShowOtherNpcReplies(UUID playerId, boolean enabled) {
        if (playerId == null) {
            return;
        }
        showOtherNpcRepliesByPlayer.put(playerId.toString(), enabled);
    }

    public boolean canReceiveEntityUpdate(UUID viewerId, String currentPlayerId, ChatDataManager.ChatSender sender) {
        if (sender != ChatDataManager.ChatSender.ASSISTANT) {
            return true;
        }
        return canReceiveNpcReply(viewerId, currentPlayerId);
    }

    public record Bubble(String message, int line, ChatDataManager.ChatStatus status, ChatDataManager.ChatSender sender) {}

    public Bubble bubbleFor(UUID viewer, EntityChatData data) {
        boolean cancelled = data.status == ChatDataManager.ChatStatus.HIDDEN && data.sender == ChatDataManager.ChatSender.USER;
        if (cancelled || !canReceiveEntityUpdate(viewer, data.currentPlayerId, data.sender)) {
            var status = data.characterSheet.isEmpty() ? ChatDataManager.ChatStatus.NONE : ChatDataManager.ChatStatus.HIDDEN;
            return new Bubble("", 0, status, ChatDataManager.ChatSender.ASSISTANT);
        }
        return new Bubble(data.currentMessage, data.currentLineNumber, data.status, data.sender);
    }

    public boolean canReceiveNpcReply(UUID viewerId, String currentPlayerId) {
        if (viewerId == null || currentPlayerId == null || currentPlayerId.isBlank()) {
            return true;
        }
        if (viewerId.toString().equals(currentPlayerId)) {
            return true;
        }
        return getShowOtherNpcReplies(viewerId);
    }

    public void save(Path file) {
        if (file == null || loadFailed) {
            return;
        }
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            AtomicFile.replace(file, GSON.toJson(this).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            LOGGER.error("Failed to save CreatureChat player preferences to {}", file, e);
        }
    }

    public static PlayerChatPreferences load(Path file) {
        if (file == null) {
            return new PlayerChatPreferences();
        }
        try (Reader reader = Files.newBufferedReader(file)) {
            PlayerChatPreferences preferences = GSON.fromJson(reader, PlayerChatPreferences.class);
            if (preferences == null) {
                throw new JsonSyntaxException("Expected an object containing player preferences");
            }
            if (preferences.showOtherNpcRepliesByPlayer == null) {
                preferences.showOtherNpcRepliesByPlayer = new HashMap<>();
            }
            return preferences;
        } catch (NoSuchFileException e) {
            return new PlayerChatPreferences();
        } catch (Exception e) {
            LOGGER.error("Could not load {}. Overhearing changes apply only to this session. "
                    + "Restore or move the file and restart the server to resume saving preferences.", file, e);
            PlayerChatPreferences preferences = new PlayerChatPreferences();
            preferences.loadFailed = true;
            return preferences;
        }
    }
}
