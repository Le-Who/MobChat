// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.tests;

import com.lewho.chat.ChatDataManager;
import com.lewho.chat.EntityChatData;
import com.lewho.chat.PlayerChatPreferences;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PlayerChatPreferencesTests {

    @TempDir
    Path tempDir;

    @Test
    public void npcRepliesToOtherPlayersAreVisibleByDefaultAndCanBeHidden() {
        UUID viewer = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID otherPlayer = UUID.fromString("00000000-0000-0000-0000-000000000002");
        PlayerChatPreferences preferences = new PlayerChatPreferences();

        assertTrue(preferences.canReceiveEntityUpdate(
                viewer,
                otherPlayer.toString(),
                ChatDataManager.ChatSender.ASSISTANT
        ));

        preferences.setShowOtherNpcReplies(viewer, false);

        assertFalse(preferences.canReceiveEntityUpdate(
                viewer,
                otherPlayer.toString(),
                ChatDataManager.ChatSender.ASSISTANT
        ));
        assertTrue(preferences.canReceiveEntityUpdate(
                viewer,
                viewer.toString(),
                ChatDataManager.ChatSender.ASSISTANT
        ));
        assertTrue(preferences.canReceiveEntityUpdate(
                viewer,
                otherPlayer.toString(),
                ChatDataManager.ChatSender.USER
        ));
    }

    @Test
    public void filteredReplyReplacesPendingStateWithoutSharingItsText() {
        ChatDataManager manager = ChatDataManager.getServerInstance();
        UUID viewer = UUID.randomUUID();
        PlayerChatPreferences preferences = new PlayerChatPreferences();
        EntityChatData data = manager.getOrCreateChatData("filtered-mob");
        try {
            data.characterSheet = "Name: Ash";
            data.currentPlayerId = UUID.randomUUID().toString();
            data.status = ChatDataManager.ChatStatus.PENDING;
            assertTrue(manager.GetLightChatData(viewer.toString(), preferences).contains("PENDING"));
            preferences.setShowOtherNpcReplies(viewer, false);
            data.currentMessage = "Hidden reply";
            data.status = ChatDataManager.ChatStatus.DISPLAY;
            data.sender = ChatDataManager.ChatSender.ASSISTANT;
            String snapshot = manager.GetLightChatData(viewer.toString(), preferences);
            assertFalse(snapshot.contains("Hidden reply"));
            var bubble = JsonParser.parseString(snapshot).getAsJsonObject().getAsJsonObject("filtered-mob");
            assertEquals("HIDDEN", bubble.get("status").getAsString());
            assertEquals("", bubble.get("currentMessage").getAsString());
            assertTrue(manager.GetLightChatData(data.currentPlayerId, preferences).contains("Hidden reply"));
        } finally {
            manager.entityChatDataMap.remove("filtered-mob");
        }
    }

    @Test
    public void aNullPreferenceUsesTheDefaultAndKeepsOtherPlayersSettings() throws Exception {
        UUID viewer = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        Path file = tempDir.resolve("prefs.json");
        Files.writeString(file, """
                {"showOtherNpcRepliesByPlayer":{"%s":null,"%s":false}}
                """.formatted(viewer, other));
        PlayerChatPreferences loaded = PlayerChatPreferences.load(file);
        assertTrue(loaded.getShowOtherNpcReplies(viewer));
        assertFalse(loaded.getShowOtherNpcReplies(other));
    }

    @Test
    public void unreadablePreferencesSurviveShutdownAndInSessionChanges() throws Exception {
        UUID viewer = UUID.randomUUID();
        Path file = tempDir.resolve("prefs.json");
        for (String broken : new String[]{"{\"showOtherNpcRepliesByPlayer\":{\"Alex\":false}", "", "null"}) {
            Files.writeString(file, broken);
            PlayerChatPreferences preferences = PlayerChatPreferences.load(file);
            preferences.save(file);
            assertEquals(broken, Files.readString(file));

            preferences.setShowOtherNpcReplies(viewer, false);
            assertFalse(preferences.getShowOtherNpcReplies(viewer));
            preferences.save(file);
            assertEquals(broken, Files.readString(file));
        }
    }

    @Test
    public void playerPreferencePersistsToDisk() {
        UUID viewer = UUID.fromString("00000000-0000-0000-0000-000000000001");
        Path file = tempDir.resolve("creaturechat_player_prefs.json");
        PlayerChatPreferences preferences = PlayerChatPreferences.load(file);
        preferences.setShowOtherNpcReplies(viewer, false);

        preferences.save(file);

        PlayerChatPreferences loaded = PlayerChatPreferences.load(file);
        assertFalse(loaded.getShowOtherNpcReplies(viewer));
        assertTrue(loaded.getShowOtherNpcReplies(UUID.fromString("00000000-0000-0000-0000-000000000002")));
    }

    @Test
    public void npcRepliesInNormalChatUseTheSameOverhearPreference() {
        UUID viewer = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID addressedPlayer = UUID.fromString("00000000-0000-0000-0000-000000000002");
        PlayerChatPreferences preferences = new PlayerChatPreferences();

        assertTrue(preferences.canReceiveNpcReply(viewer, addressedPlayer.toString()));

        preferences.setShowOtherNpcReplies(viewer, false);

        assertFalse(preferences.canReceiveNpcReply(viewer, addressedPlayer.toString()));
        assertTrue(preferences.canReceiveNpcReply(addressedPlayer, addressedPlayer.toString()));
    }
}
