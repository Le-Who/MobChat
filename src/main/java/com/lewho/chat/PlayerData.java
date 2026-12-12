// SPDX-FileCopyrightText: 2025 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
// Assets CC-BY-NC-SA-4.0; CreatureChat™ trademark © lewho LLC - unauthorized use prohibited
package com.lewho.chat;

public class PlayerData implements Cloneable {
    private static final int MAX_SOCIAL_SUMMARY_CHARS = 180;

    public int friendship;
    public int lastDamageFriendship = Integer.MIN_VALUE;
    public int signFlipCount;
    public int lastSign;
    public boolean seenHigh;
    public boolean seenLow;
    public boolean reachedPos3;
    public boolean reachedNeg3;
    public boolean attacking;
    public boolean fleeing;
    public boolean gaveItem;
    public boolean pigProtect;
    public int conversationCount;
    public boolean droppedBelowZero;
    public boolean openedInventory;
    public boolean wordsmithActive;
    public boolean wordsmithOpenedInventory;
    public boolean wordsmithGaveItem;
    public boolean wordsmithDamaged;
    public int messageCount;
    public boolean wasInOverworld;
    public int socialReputation;
    public int helpfulActions;
    public int harmfulActions;
    public int socialEventCount;
    public String socialSummary = "";
    public long lastDamageReactionAt;
    public int suppressedDamageReactionCount;

    PlayerData copy() {
        try {
            return (PlayerData) super.clone();
        } catch (CloneNotSupportedException impossible) {
            throw new AssertionError(impossible);
        }
    }

    public void recordSocialEvent(SocialEventType type, String summary) {
        if (type == null) {
            return;
        }
        int delta = type.getReputationDelta();
        this.socialReputation += delta;
        if (delta > 0) {
            this.helpfulActions++;
        } else if (delta < 0) {
            this.harmfulActions++;
        }
        this.socialEventCount++;
        if (summary != null && !summary.trim().isEmpty()) {
            socialSummary = EntityChatData.truncateString(summary.trim().replace('\n', ' '), MAX_SOCIAL_SUMMARY_CHARS);
        }
    }

    public void recordFriendshipShift(int oldFriendship, int newFriendship) {
        int delta = newFriendship - oldFriendship;
        if (delta == 0) {
            return;
        }
        this.socialReputation += delta;
        if (delta > 0) {
            this.helpfulActions++;
            this.socialSummary = "Friendship improved from " + oldFriendship + " to " + newFriendship + ".";
        } else {
            this.harmfulActions++;
            this.socialSummary = "Friendship dropped from " + oldFriendship + " to " + newFriendship + ".";
        }
        this.socialEventCount++;
    }

    public String consumeSuppressedDamageReactionSummary() {
        if (suppressedDamageReactionCount <= 0) {
            return "";
        }
        int count = suppressedDamageReactionCount;
        suppressedDamageReactionCount = 0;
        return count == 1
                ? "There was 1 additional hit during the cooldown."
                : "There were " + count + " additional hits during the cooldown.";
    }

    public void resetDamageReactionCooldown() {
        lastDamageReactionAt = 0L;
        suppressedDamageReactionCount = 0;
    }

}
