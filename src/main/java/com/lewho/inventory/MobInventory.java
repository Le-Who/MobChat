// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.inventory;

import com.lewho.chat.ChatDataManager;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.item.ItemStack;

public final class MobInventory extends SimpleContainer {
    public static final String SHARED = "CreatureChatSharedInventory";
    private static final int SIZE = 15;
    private SimpleContainer hands;
    private boolean loading;
    private boolean restoreShared;

    public MobInventory() {
        super(SIZE);
    }

    SimpleContainer hands() {
        if (hands == null) hands = new SimpleContainer(2);
        return hands;
    }

    public ItemStack getPersistentItem(int slot) {
        return getItem(slot);
    }

    public static void importChestSlot(Container storage, int slot, SlotAccess source) {
        if (!storage.getItem(slot).isEmpty()) return;
        ItemStack stack = source.get();
        if (!stack.isEmpty() && source.set(ItemStack.EMPTY)) storage.setItem(slot, stack);
    }

    public void beginLoad(Object marker, Object indexed, Object flat, Object equipment) {
        loading = true;
        restoreShared = !ByteTag.valueOf(false).equals(marker)
                && sameSavedStacks(indexed, flat, marker == null ? equipment : null);
        clearContent();
    }

    private static boolean sameSavedStacks(Object indexed, Object flat, Object equipment) {
        if (!(indexed instanceof ListTag slots) || !(flat instanceof ListTag items)
                || items.isEmpty() || items.size() > SIZE) return false;
        if (slots.equals(items)) return true;

        Tag[] stored = new Tag[SIZE];
        int slot = 0;
        for (Tag raw : slots) {
            if (!(raw instanceof CompoundTag entry) || !(entry.get("Item") instanceof CompoundTag item)) return false;
            while (slot < SIZE && !ByteTag.valueOf((byte) slot).equals(entry.get("Slot"))) slot++;
            if (slot == SIZE) return false;
            stored[slot++] = item;
        }
        if (items.size() > slots.size() && stored[10] == null && stored[11] == null) {
            if (equipment instanceof ListTag hands && hands.size() == 2) {
                stored[10] = hands.get(0);
                stored[11] = hands.get(1);
            } else if (equipment instanceof CompoundTag gear) {
                stored[10] = gear.get("mainhand");
                stored[11] = gear.get("offhand");
            }
        }
        int next = 0;
        for (Tag stack : stored) {
            if (stack == null || stack instanceof CompoundTag tag && tag.isEmpty()) continue;
            if (next == items.size() || !items.get(next++).equals(stack)) return false;
        }
        return next == items.size();
    }

    public static void finishLoad(Object entity) {
        if (entity instanceof InventoryCarrier carrier && entity instanceof ChatInventory chat
                && chat.creaturechat$getInventory() instanceof MobInventory storage) {
            storage.loading = false;
            if (storage.restoreShared) carrier.getInventory();
            storage.restoreShared = false;
        }
    }

    public static SimpleContainer nativeInventory(Mob mob, SimpleContainer current) {
        MobInventory storage = (MobInventory) ((ChatInventory) mob).creaturechat$getInventory();
        if (current == storage && !storage.loading) return current;
        return storage.resolve(current, ChatDataManager.getServerInstance().hasCharacter(mob.getStringUUID()));
    }

    SimpleContainer resolve(SimpleContainer current, boolean hasCharacter) {
        if (loading) return current == this ? new SimpleContainer(getContainerSize()) : current;
        if (current == this || restoreShared) return this;
        return hasCharacter && absorb(current) ? this : current;
    }

    private boolean absorb(SimpleContainer source) {
        int available = 0;
        for (int i = 0; i < getContainerSize(); i++) {
            if (getItem(i).isEmpty()) available++;
        }
        for (int i = 0; i < source.getContainerSize(); i++) {
            if (!source.getItem(i).isEmpty() && --available < 0) return false;
        }
        int next = 0;
        for (int i = 0; i < source.getContainerSize(); i++) {
            if (source.getItem(i).isEmpty()) continue;
            while (!getItem(next).isEmpty()) next++;
            setItem(next++, source.removeItemNoUpdate(i));
        }
        return true;
    }
}
