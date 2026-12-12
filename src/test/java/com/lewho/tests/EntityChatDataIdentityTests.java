// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.tests;

import com.lewho.chat.EntityChatData;
import com.lewho.chat.PlayerData;
import com.lewho.chat.SocialEventType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class EntityChatDataIdentityTests {

    @Test
    public void changesToAnInheritedRelationshipStayWithOnePlayer() {
        EntityChatData data = new EntityChatData("mob");
        PlayerData legacy = data.getPlayerData("");
        legacy.friendship = 2;
        legacy.socialSummary = "Old village";

        PlayerData alex = data.getPlayerData("uuid-a", "Alex");
        alex.friendship = -1;
        alex.recordSocialEvent(SocialEventType.DAMAGE_DEALT, "Alex hit me");

        PlayerData sam = data.getPlayerData("uuid-b", "Sam");
        assertEquals(2, sam.friendship);
        assertEquals("Old village", sam.socialSummary);
        assertEquals(0, legacy.harmfulActions);
        assertSame(alex, data.getPlayerData("uuid-a", "New name"));
        assertEquals(1, alex.harmfulActions);
    }

    @Test
    public void getPlayerDataMigratesLegacyNameEntryToStableUuidKey() {
        EntityChatData data = new EntityChatData("entity-id");
        PlayerData legacy = new PlayerData();
        legacy.friendship = 2;
        data.players.put("Alex", legacy);

        PlayerData migrated = data.getPlayerData("player-uuid", "Alex");

        assertSame(legacy, migrated);
        assertTrue(data.players.containsKey("player-uuid"));
        assertFalse(data.players.containsKey("Alex"));
    }

    @Test
    public void loginProjectionPreservesLegacyEntryForLaterUuidMigration() {
        EntityChatData data = new EntityChatData("entity-id");
        PlayerData legacy = new PlayerData();
        legacy.friendship = 2;
        data.players.put("Alex", legacy);

        assertEquals(0, data.toLightVersion("player-uuid").players.get("player-uuid").friendship);
        assertFalse(data.players.containsKey("player-uuid"));

        assertSame(legacy, data.getPlayerData("player-uuid", "Alex"));
        assertEquals(2, data.toLightVersion("player-uuid").players.get("player-uuid").friendship);
    }

    @Test
    public void loginProjectionKeepsTheLegacyBlankPlayerFallback() {
        EntityChatData data = new EntityChatData("entity-id");
        PlayerData legacy = new PlayerData();
        legacy.friendship = 2;
        data.players.put("", legacy);

        assertEquals(2, data.toLightVersion("player-uuid").players.get("player-uuid").friendship);
        assertFalse(data.players.containsKey("player-uuid"));
    }

    @Test
    public void describeMaturityUsesAgeableBabyState() {
        assertTrue(EntityChatData.describeMaturity(true).equals("Baby"));
        assertTrue(EntityChatData.describeMaturity(false).equals("Adult"));
    }
}
