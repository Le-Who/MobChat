// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.tests;

import com.google.gson.JsonParser;
import com.lewho.chat.ChatDataFile;
import com.lewho.chat.ChatSession;
import com.lewho.chat.EntityChatData;
import com.lewho.chat.LivingEntityChatHooks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.AbstractMap;
import java.util.Map;
import java.util.Set;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.HashMap;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

public class ChatDataFileTests {
    @TempDir
    Path directory;

    @Test
    public void socialEventsSurviveBeforeTheFirstGreeting() throws Exception {
        ChatDataFile file = new ChatDataFile(directory.resolve("chatdata.json"));
        EntityChatData hurt = new EntityChatData("hurt");
        assertFalse(LivingEntityChatHooks.recordDamageReaction(hurt, "uuid", "Kim", null));
        EntityChatData empty = new EntityChatData("empty");
        EntityChatData dead = new EntityChatData("dead");
        LivingEntityChatHooks.recordDamageReaction(dead, "uuid", "Kim", null);
        dead.death = 1L;
        assertTrue(file.save(Map.of("hurt", hurt, "empty", empty, "dead", dead)));
        var loaded = file.load();
        assertEquals(Set.of("hurt"), loaded.keySet());
        assertEquals(1, loaded.get("hurt").getPlayerData("uuid").harmfulActions);
        assertTrue(file.save(loaded));
        assertEquals(1, file.load().get("hurt").getPlayerData("uuid").socialEventCount);
    }

    @Test
    public void loadBoundsBothCurrentAndInheritedFriendship() throws Exception {
        Path save = directory.resolve("chatdata.json");
        Files.writeString(save, """
                {"npc":{"playerId":"old","friendship":-2147483648,
                        "players":{"current":{"friendship":2147483647},"known":{"friendship":2}}}}
                """);
        EntityChatData data = new ChatDataFile(save).load().get("npc");
        assertEquals(3, data.getPlayerData("current").friendship);
        assertEquals(2, data.getPlayerData("known").friendship);
        assertEquals(-3, data.getPlayerData("new").friendship);
    }

    @Test
    public void truncationPreservesUnicodeAtMemoryAndSocialBoundaries() throws Exception {
        String prefix = "a".repeat(176);
        String input = prefix + "😃abc";
        EntityChatData data = new EntityChatData("npc");
        data.characterSheet = "Name: Ash";
        data.getPlayerData("Kim").recordSocialEvent(com.lewho.chat.SocialEventType.GIFT_GIVEN, input);
        data.memories.add(input);
        data.postDeserializeInitialization();
        assertEquals(prefix + "...", data.memoryEntries.get(0).text);
        assertEquals(prefix + "...", data.getPlayerData("Kim").socialSummary);
        assertEquals("😃...", EntityChatData.truncateString("😃abcd", 5));
        assertEquals("", EntityChatData.truncateString("😃", 1));
        assertEquals("", EntityChatData.truncateString("a", 0));
    }

    @Test
    public void incompleteLegacySaveRemainsUsableAfterReload() throws Exception {
        Path save = directory.resolve("chatdata.json");
        Files.writeString(save, """
                {"npc":{"playerId":"old-player","status":"DISPLAY","players":{"Sam":null},
                        "previousMessages":[null,{},{"message":"Hi","sender":"USER"}],
                        "memoryEntries":[{},null,{"text":"Player gave a gift"}]}}
                """);
        ChatDataFile file = new ChatDataFile(save);
        var data = file.load();
        EntityChatData npc = data.get("npc");
        assertEquals("npc", npc.entityId);
        assertEquals(0, npc.getPlayerData("uuid", "Sam").friendship);
        assertEquals(1, npc.previousMessages.size());
        assertEquals("Hi", npc.previousMessages.get(0).message);
        assertEquals("[gift] Player gave a gift", npc.memoryEntries.get(0).toPromptString());
        npc.rememberRumor("new fact");
        assertTrue(file.save(data));
        assertEquals(2, file.load().get("npc").memories.size());
    }

    @Test
    public void serializationFailurePreservesLastCompleteSave() throws Exception {
        Path save = directory.resolve("chatdata.json");
        Files.writeString(save, "{\"npc\":\"Последняя полная запись\"}");
        Map<String, Object> brokenSnapshot = new BrokenSnapshot();

        assertThrows(RuntimeException.class, () -> new ChatDataFile(save).save(brokenSnapshot));

        assertEquals("{\"npc\":\"Последняя полная запись\"}", Files.readString(save));
    }

    @Test
    public void writesCompleteUtf8SnapshotOverPreviousSave() throws Exception {
        Path save = directory.resolve("chatdata.json");
        Files.writeString(save, "{\"old\":\"data\"}");

        new ChatDataFile(save).save(Map.of("npc", "Привет, мандрівнику! 🐈"));

        assertEquals("Привет, мандрівнику! 🐈", JsonParser.parseString(Files.readString(save)).getAsJsonObject().get("npc").getAsString());
        try (var files = Files.list(directory)) {
            assertEquals(1, files.count());
        }
    }

    @Test
    public void queuedAutosaveTraversesStateOnlyAfterServerExecutorRuns() throws Exception {
        Queue<Runnable> serverTasks = new ArrayDeque<>();
        ChatSession session = new ChatSession(serverTasks::add);
        Path save = directory.resolve("chatdata.json");
        Map<String, String> state = new HashMap<>();
        state.put("npc", "before");

        session.execute(() -> saveUnchecked(save, state));
        assertFalse(Files.exists(save));
        state.put("npc", "server-owned update");
        serverTasks.remove().run();

        assertEquals("server-owned update", JsonParser.parseString(Files.readString(save)).getAsJsonObject().get("npc").getAsString());
    }

    @Test
    public void queuedAutosaveCannotOverwriteFinalSaveAfterSessionCloses() throws Exception {
        Queue<Runnable> serverTasks = new ArrayDeque<>();
        ChatSession session = new ChatSession(serverTasks::add);
        Path save = directory.resolve("chatdata.json");
        session.execute(() -> saveUnchecked(save, Map.of("npc", "stale")));

        session.close();
        new ChatDataFile(save).save(Map.of("npc", "final"));
        serverTasks.remove().run();
        session.execute(() -> saveUnchecked(save, Map.of("npc", "later timer tick")));

        assertTrue(serverTasks.isEmpty());
        assertEquals("final", JsonParser.parseString(Files.readString(save)).getAsJsonObject().get("npc").getAsString());
    }

    @Test
    public void failedReplacementPreservesExistingDestinationAndRemovesTemporaryFile() throws Exception {
        Path save = directory.resolve("chatdata.json");
        Files.createDirectory(save);
        Path existing = save.resolve("previous.json");
        Files.writeString(existing, "{\"npc\":\"preserved\"}");

        assertThrows(IOException.class, () -> new ChatDataFile(save).save(Map.of("npc", "new")));

        assertEquals("{\"npc\":\"preserved\"}", Files.readString(existing));
        try (var files = Files.list(directory)) {
            assertEquals(1, files.count());
        }
    }

    @Test
    public void failedLoadPreservesExistingHistoryAcrossAutoAndFinalSave() throws Exception {
        Path save = directory.resolve("chatdata.json");
        String malformed = """
                {"old-npc":{"currentMessage":"recoverable history"}
                """;
        Files.writeString(save, malformed);
        ChatDataFile chatDataFile = new ChatDataFile(save);

        assertThrows(RuntimeException.class, chatDataFile::load);
        Queue<Runnable> serverTasks = new ArrayDeque<>();
        ChatSession session = new ChatSession(serverTasks::add);
        Map<String, EntityChatData> newHistory = Map.of("new-npc", new EntityChatData("new-npc"));
        session.execute(() -> saveUnchecked(chatDataFile, newHistory));
        serverTasks.remove().run();
        session.close();

        assertFalse(chatDataFile.save(newHistory));
        assertEquals(malformed, Files.readString(save));
    }

    @Test
    public void missingAndRecoveredHistoryCanBeSaved() throws Exception {
        Path save = directory.resolve("chatdata.json");
        ChatDataFile initialFile = new ChatDataFile(save);
        assertTrue(initialFile.load().isEmpty());
        assertTrue(initialFile.save(Map.of("npc", Map.of("entityId", "npc", "status", "HIDDEN"))));

        ChatDataFile nextSessionFile = new ChatDataFile(save);
        Map<String, EntityChatData> recovered = nextSessionFile.load();
        assertEquals("npc", recovered.get("npc").entityId);
        assertTrue(nextSessionFile.save(recovered));
    }

    private static void saveUnchecked(Path save, Object state) {
        saveUnchecked(new ChatDataFile(save), state);
    }

    private static void saveUnchecked(ChatDataFile save, Object state) {
        try {
            save.save(state);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class BrokenSnapshot extends AbstractMap<String, Object> {
        @Override
        public Set<Entry<String, Object>> entrySet() {
            throw new IllegalStateException("snapshot unavailable");
        }
    }
}
