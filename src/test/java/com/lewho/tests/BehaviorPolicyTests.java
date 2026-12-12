// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.tests;

import com.lewho.chat.BehaviorPolicy;
import com.lewho.chat.PlayerData;
import com.lewho.message.Behavior;
import com.lewho.message.MessageParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class BehaviorPolicyTests {

    @Test
    public void mixedCaseLegacyTagsUseTheSameActionNamesAsTheExecutor() {
        var tags = MessageParser.parseMessage("<protect><ATTACK>").getBehaviors();
        var allowed = BehaviorPolicy.filterAllowed(tags, new PlayerData(), false, false);
        assertEquals(List.of("PROTECT"), allowed.stream().map(Behavior::getName).toList());
    }

    @Test
    public void protectionRaisesFriendshipUntilTheNextExplicitChange() {
        PlayerData player = new PlayerData();
        Behavior protect = new Behavior("PROTECT", null);
        Behavior change = new Behavior("FRIENDSHIP", -1);
        Behavior attack = new Behavior("ATTACK", null);
        assertEquals(List.of(protect, change, attack), BehaviorPolicy.filterAllowed(
                List.of(protect, attack, change, attack), player, false, false));
        assertEquals(0, player.friendship);
    }

    @Test
    public void ambientContextCannotExecutePhysicalActionsOrFriendshipChanges() {
        PlayerData playerData = new PlayerData();
        List<Behavior> filtered = BehaviorPolicy.filterAllowed(
                List.of(
                        new Behavior("FOLLOW", null),
                        new Behavior("FRIENDSHIP", 3),
                        new Behavior("ATTACK", null)
                ),
                playerData,
                true,
                false
        );

        assertTrue(filtered.isEmpty());
    }

    @Test
    public void directAttackIsBlockedWhileFriendshipIsPositive() {
        PlayerData playerData = new PlayerData();
        playerData.friendship = 2;

        List<Behavior> filtered = BehaviorPolicy.filterAllowed(
                List.of(new Behavior("ATTACK", null)),
                playerData,
                false,
                false
        );

        assertTrue(filtered.isEmpty());
    }

    @Test
    public void directAttackCanFollowSameResponseHostileFriendshipShift() {
        PlayerData playerData = new PlayerData();
        playerData.friendship = 2;

        List<Behavior> filtered = BehaviorPolicy.filterAllowed(
                List.of(
                        new Behavior("FRIENDSHIP", -1),
                        new Behavior("ATTACK", null)
                ),
                playerData,
                false,
                false
        );

        assertEquals(2, filtered.size());
        assertEquals("FRIENDSHIP", filtered.get(0).getName());
        assertEquals("ATTACK", filtered.get(1).getName());
    }

    @Test
    public void homeActionsRequireBestFriendOrExistingHome() {
        PlayerData playerData = new PlayerData();

        List<Behavior> blocked = BehaviorPolicy.filterAllowed(
                List.of(new Behavior("RETURN_HOME", null)),
                playerData,
                false,
                false
        );
        assertTrue(blocked.isEmpty());

        playerData.friendship = 3;
        List<Behavior> allowed = BehaviorPolicy.filterAllowed(
                List.of(new Behavior("RETURN_HOME", null)),
                playerData,
                false,
                false
        );
        assertEquals(1, allowed.size());
    }
}
