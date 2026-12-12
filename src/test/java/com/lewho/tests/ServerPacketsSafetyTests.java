// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.tests;

import com.lewho.chat.EntityChatData;
import com.lewho.chat.ChatDataManager.ChatSender;
import com.lewho.chat.ChatDataManager.ChatStatus;
import com.lewho.chat.LineWrapper;
import com.lewho.chat.PlayerData;
import com.lewho.network.ServerPackets;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class ServerPacketsSafetyTests {

    @Test
    public void aWideCharacterCanAlwaysAdvanceAndChangingTheMessageRewrapsIt() {
        assertEquals(List.of("猫", "a"), LineWrapper.wrapLines("猫a", 1));
        assertEquals(List.of("🐈", "b"), LineWrapper.wrapLines("🐈b", 0));
        EntityChatData data = new EntityChatData("npc");
        data.currentMessage = "a".repeat(40);
        assertEquals(2, data.getWrappedLines().size());
        data.currentMessage = "hello";
        assertEquals(List.of("hello"), data.getWrappedLines());
        assertEquals(2, LineWrapper.wrapLines("hello", 3).size());
    }

    @Test
    public void bubbleControlsOnlyToggleAnExistingReply() {
        ServerPackets.serverInstance = null;
        EntityChatData data = new EntityChatData("npc");
        data.sender = ChatSender.ASSISTANT;
        for (ChatStatus before : ChatStatus.values()) {
            for (ChatStatus request : ChatStatus.values()) {
                data.status = before;
                data.setStatus(request);
                boolean allowed = before == ChatStatus.DISPLAY && request == ChatStatus.HIDDEN
                        || before == ChatStatus.HIDDEN && request == ChatStatus.DISPLAY;
                assertEquals(allowed ? request : before, data.status, before + " -> " + request);
            }
        }
    }

    @Test
    public void aDelayedDisplayCommandCannotRedisplayACancelledTurnAfterReload() {
        EntityChatData data = new EntityChatData("npc");
        data.status = ChatStatus.PENDING;
        data.currentMessage = "unanswered";
        data.currentLineNumber = Integer.MAX_VALUE;
        data.postDeserializeInitialization();
        data.setStatus(ChatStatus.DISPLAY);
        assertEquals(ChatStatus.HIDDEN, data.status);
        assertEquals(0, data.currentLineNumber);
    }

    @Test
    public void pageControlsNeverSelectAnEmptyPageOrChangeAPendingReply() {
        ServerPackets.serverInstance = null;
        EntityChatData data = new EntityChatData("npc");
        data.sender = ChatSender.ASSISTANT;
        data.status = ChatStatus.DISPLAY;
        data.currentMessage = "a".repeat(80);
        data.setLineNumber(Integer.MAX_VALUE);
        assertEquals(3, data.currentLineNumber);
        data.status = ChatStatus.PENDING;
        data.setLineNumber(0);
        assertEquals(3, data.currentLineNumber);
    }

    @Test
    public void broadcastEntityMessageIsIgnoredAfterServerInstanceIsCleared() {
        ServerPackets.serverInstance = null;
        EntityChatData chatData = new EntityChatData("00000000-0000-0000-0000-000000000000");

        assertDoesNotThrow(() -> ServerPackets.BroadcastEntityMessage(chatData));
    }

    @Test
    public void relationshipSyncOnlyWritesTheViewersData() {
        EntityChatData data = new EntityChatData("npc");
        PlayerData viewer = data.getPlayerData("Viewer");
        viewer.friendship = 2;
        viewer.socialSummary = "Viewer note";
        data.getPlayerData("Other player").socialSummary = "Other note";
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            ServerPackets.writeViewerRelationship(buffer, data, "viewer-uuid", "Viewer");
            assertEquals(1, buffer.readInt());
            assertEquals("viewer-uuid", buffer.readUtf());
            assertEquals(2, buffer.readInt());
            buffer.skipBytes(4 * Integer.BYTES);
            assertEquals("Viewer note", buffer.readUtf());
            assertEquals(0, buffer.readableBytes());
            assertEquals(2, data.players.size());
        } finally {
            buffer.release();
        }
    }
}
