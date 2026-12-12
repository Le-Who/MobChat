// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.inventory;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.lewho.inventory.MobInventoryMenu.Access.HANDS;
import static com.lewho.inventory.MobInventoryMenu.Access.LOCKED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MobInventoryStackTests {
    private static final int MAIN_HAND = 2;
    private static final int OFF_HAND = 3;

    @BeforeAll
    public static void bootstrapItems() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static final class Carrier implements InventoryCarrier, ChatInventory {
        final MobInventory stored = new MobInventory();
        SimpleContainer nativeSlots = new SimpleContainer(1);
        boolean characterized;

        public SimpleContainer getInventory() {
            return nativeSlots = stored.resolve(nativeSlots, characterized);
        }

        public MobInventory creaturechat$getInventory() {
            return stored;
        }
    }

    @Test
    void legacyFlatCopyCannotDuplicateOrCompactASparseInventory() {
        Carrier carrier = new Carrier();
        for (int round = 0; round < 3; round++) {
            ItemStack apple = new ItemStack(Items.APPLE);
            ListTag indexed = new ListTag();
            indexed.add(entry(14, apple));
            CompoundTag vanilla = new CompoundTag();
            vanilla.put("Inventory", new SimpleContainer(apple.copy()).createTag());
            carrier.stored.beginLoad(round == 0 ? null : ByteTag.valueOf(true), indexed, vanilla.get("Inventory"), null);
            carrier.stored.setItem(14, apple);
            carrier.readInventoryFromTag(vanilla);
            MobInventory.finishLoad(carrier);
            assertSame(carrier.stored, carrier.nativeSlots);
            carrier.characterized = true;
            assertEquals(1, carrier.getInventory().getItem(14).getCount());
            assertEquals(1, carrier.getInventory().createTag().size());
        }
    }

    @Test
    void repeatedChestImportRespectsBothContainers() {
        MobInventory storage = new MobInventory();
        SimpleContainer chest = new SimpleContainer(sword(3));
        var source = SlotAccess.forContainer(chest, 0);
        MobInventory.importChestSlot(storage, 0, source);
        assertTrue(chest.isEmpty());
        chest.setItem(0, sword(9));
        MobInventory.importChestSlot(storage, 0, source);
        assertEquals(3, storage.getItem(0).getDamageValue());
        assertEquals(9, chest.getItem(0).getDamageValue());
        MobInventory.importChestSlot(storage, 1, SlotAccess.forContainer(chest, 0, stack -> false));
        assertTrue(storage.getItem(1).isEmpty());
        assertEquals(9, chest.getItem(0).getDamageValue());
    }

    @Test
    void lockedViewCannotDisplaceStoredItems() {
        MobInventory storage = new MobInventory();
        for (int i = 0; i < 15; i++) storage.setItem(i, new ItemStack(Items.APPLE, i + 1));
        ListTag before = storage.createTag();
        List<ItemStack> dropped = new ArrayList<>();
        var hands = MobInventoryMenu.syncHandSlots(LOCKED, storage, 10, 11, sword(7), ItemStack.EMPTY, dropped::add);
        assertTrue(dropped.isEmpty());
        assertEquals(before, storage.createTag());
        assertEquals(7, hands.getItem(0).getDamageValue());
    }

    @Test
    void interimFlatSaveMatchesUnlessMarkedIndependent() {
        ListTag flat = new SimpleContainer(new ItemStack(Items.APPLE)).createTag();
        assertShared(true, null, flat.copy(), flat, null);
        assertShared(false, ByteTag.valueOf(false), flat.copy(), flat, null);
    }

    @Test
    void equipmentExplainsOnlyAnExactLegacyProjectionInSlotOrder() {
        ItemStack apple = new ItemStack(Items.APPLE);
        ItemStack potato = new ItemStack(Items.POTATO);
        ItemStack main = sword(4);
        ItemStack off = new ItemStack(Items.DIAMOND);
        ListTag entries = new ListTag();
        entries.add(entry(0, apple));
        entries.add(entry(14, potato));
        ListTag oldHands = new SimpleContainer(main, off).createTag();
        CompoundTag equipment = new CompoundTag();
        equipment.put("mainhand", oldHands.get(0));
        equipment.put("offhand", oldHands.get(1));
        ListTag flat = new SimpleContainer(apple, main, off, potato).createTag();
        assertShared(true, null, entries, flat, oldHands);
        assertShared(true, null, entries, flat, equipment);
        assertShared(false, ByteTag.valueOf(false), entries, flat, oldHands);
        assertShared(false, null, entries, new SimpleContainer(apple, off, main, potato).createTag(), oldHands);
        assertShared(false, null, entries, new SimpleContainer(apple, sword(5), off, potato).createTag(), oldHands);
        assertShared(false, null, entries, new SimpleContainer(apple, main, off, potato, apple).createTag(), oldHands);
        entries.set(1, entry(0, potato));
        assertShared(false, null, entries, new SimpleContainer(apple, potato).createTag(), oldHands);
    }

    private static CompoundTag entry(int slot, ItemStack item) {
        CompoundTag wrapper = new CompoundTag();
        wrapper.putByte("Slot", (byte) slot);
        wrapper.put("Item", item.save(new CompoundTag()));
        return wrapper;
    }

    private static void assertShared(boolean expected, ByteTag marker, ListTag indexed, ListTag flat, Object equipment) {
        Carrier carrier = new Carrier();
        carrier.stored.beginLoad(marker, indexed, flat, equipment);
        MobInventory.finishLoad(carrier);
        assertEquals(expected, carrier.nativeSlots == carrier.stored);
    }

    @Test
    void distinctNativeItemsMoveOnlyWhenTheEntireTransferFits() {
        Carrier carrier = new Carrier();
        carrier.nativeSlots = new SimpleContainer(3);
        carrier.nativeSlots.setItem(0, sword(1));
        carrier.nativeSlots.setItem(2, sword(2));
        for (int i = 0; i < 14; i++) carrier.stored.setItem(i, new ItemStack(Items.APPLE));
        SimpleContainer original = carrier.nativeSlots;
        carrier.characterized = true;
        assertSame(original, carrier.getInventory());
        assertEquals(2, original.createTag().size());
        assertEquals(14, carrier.stored.createTag().size());
        carrier.stored.setItem(13, ItemStack.EMPTY);
        assertSame(carrier.stored, carrier.getInventory());
        assertTrue(original.isEmpty());
        assertEquals(1, carrier.stored.getItem(13).getDamageValue());
        assertEquals(2, carrier.stored.getItem(14).getDamageValue());
        assertEquals(Items.APPLE, carrier.getInventory().getItem(0).getItem());
        assertEquals(15, carrier.stored.createTag().size());
    }

    @Test
    public void nativePickupCannotMergeIntoEquippedItems() {
        MobInventory inventory = new MobInventory();
        ItemStack equipped = new ItemStack(Items.DIAMOND);
        List<ItemStack> dropped = new ArrayList<>();
        MobInventoryMenu.syncHandSlots(HANDS, inventory, 10, 11, equipped, ItemStack.EMPTY, dropped::add);
        assertTrue(inventory.addItem(new ItemStack(Items.DIAMOND, 3)).isEmpty());
        MobInventoryMenu.syncHandSlots(HANDS, inventory, 10, 11, equipped, ItemStack.EMPTY, dropped::add);
        assertEquals(3, inventory.getItem(0).getCount());
        assertEquals(1, equipped.getCount());
        assertTrue(dropped.isEmpty());
    }

    @Test
    public void nativeSaveAndReopenNeverAddsEquipmentToStorage() {
        MobInventory inventory = new MobInventory();
        ItemStack equipped = new ItemStack(Items.DIAMOND);
        List<ItemStack> dropped = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            MobInventoryMenu.syncHandSlots(HANDS, inventory, 10, 11, equipped, ItemStack.EMPTY, dropped::add);
            var tag = inventory.createTag();
            inventory = new MobInventory();
            inventory.fromTag(tag);
            assertTrue(inventory.isEmpty());
        }
        assertTrue(dropped.isEmpty());
    }

    @Test
    public void reopeningRefreshesSharedHandsAfterEquipmentDamageWithoutDuplicatingIt() {
        MobInventory inventory = new MobInventory();
        List<ItemStack> dropped = new ArrayList<>();
        ItemStack equipped = sword(0);
        var firstViewer = MobInventoryMenu.syncHandSlots(HANDS, inventory, MAIN_HAND, OFF_HAND, equipped, ItemStack.EMPTY, dropped::add);

        equipped.setDamageValue(9);
        MobInventoryMenu.syncHandSlots(HANDS, inventory, MAIN_HAND, OFF_HAND, equipped, ItemStack.EMPTY, dropped::add);

        assertEquals(9, firstViewer.getItem(0).getDamageValue());
        assertTrue(inventory.getPersistentItem(MAIN_HAND).isEmpty());
        assertTrue(inventory.getItem(0).isEmpty());
        assertTrue(dropped.isEmpty());
    }

    @Test
    public void independentlyPlacedItemInAHandSlotRemainsPersistentUntilRelocated() {
        MobInventory inventory = new MobInventory();
        MobInventoryMenu.syncHandSlots(HANDS, inventory, MAIN_HAND, OFF_HAND, sword(0), ItemStack.EMPTY, ignored -> {});
        inventory.setItem(MAIN_HAND, sword(17));

        assertEquals(17, inventory.getPersistentItem(MAIN_HAND).getDamageValue());
        MobInventoryMenu.syncHandSlots(HANDS, inventory, MAIN_HAND, OFF_HAND, sword(0), ItemStack.EMPTY, ignored -> {});

        assertEquals(17, inventory.getPersistentItem(0).getDamageValue());
        assertTrue(inventory.getPersistentItem(MAIN_HAND).isEmpty());
    }

    @Test
    public void openingMovesDifferentVariantOfEquippedItemIntoStash() {
        SimpleContainer inventory = new SimpleContainer(4);
        ItemStack equipped = sword(0);
        inventory.setItem(MAIN_HAND, sword(17));
        List<ItemStack> dropped = new ArrayList<>();

        var hands = MobInventoryMenu.syncHandSlots(HANDS, inventory, MAIN_HAND, OFF_HAND, equipped, ItemStack.EMPTY, dropped::add);

        assertEquals(17, inventory.getItem(0).getDamageValue());
        assertEquals(Items.IRON_SWORD, hands.getItem(0).getItem());
        assertEquals(0, hands.getItem(0).getDamageValue());
        assertNotSame(equipped, hands.getItem(0));
        assertTrue(hands.getItem(1).isEmpty());
        assertTrue(dropped.isEmpty());
    }

    @Test
    public void openingDropsDisplacedVariantWhenStashIsFull() {
        SimpleContainer inventory = new SimpleContainer(4);
        inventory.setItem(0, new ItemStack(Items.POTATO));
        inventory.setItem(1, new ItemStack(Items.POTATO));
        inventory.setItem(MAIN_HAND, sword(17));
        List<ItemStack> dropped = new ArrayList<>();

        var hands = MobInventoryMenu.syncHandSlots(HANDS, inventory, MAIN_HAND, OFF_HAND, sword(0), ItemStack.EMPTY, dropped::add);

        assertEquals(1, dropped.size());
        assertEquals(Items.IRON_SWORD, dropped.get(0).getItem());
        assertEquals(17, dropped.get(0).getDamageValue());
        assertEquals(0, hands.getItem(0).getDamageValue());
        assertTrue(hands.getItem(1).isEmpty());
    }

    @Test
    public void openingRefreshesHandCountAndPreservesIdenticalStoredVariant() {
        MobInventory inventory = new MobInventory();
        List<ItemStack> dropped = new ArrayList<>();
        var hands = MobInventoryMenu.syncHandSlots(HANDS, inventory, MAIN_HAND, OFF_HAND,
                new ItemStack(Items.DIAMOND, 5), ItemStack.EMPTY, dropped::add);
        inventory.setItem(MAIN_HAND, new ItemStack(Items.DIAMOND, 5));

        MobInventoryMenu.syncHandSlots(HANDS, inventory, MAIN_HAND, OFF_HAND, new ItemStack(Items.DIAMOND, 3),
                ItemStack.EMPTY, dropped::add);

        assertEquals(3, hands.getItem(0).getCount());
        assertEquals(5, inventory.getItem(0).getCount());
        assertTrue(inventory.getItem(MAIN_HAND).isEmpty());
        assertTrue(dropped.isEmpty());
    }

    @Test
    public void replacingVariantInPlaceRecordsGiftAndRemovalAtEqualBaseItemCount() {
        SimpleContainer inventory = new SimpleContainer(4);
        ItemStack stack = sword(17);
        inventory.setItem(0, stack);
        MobInventorySnapshot initial = snapshot(inventory, ItemStack.EMPTY, ItemStack.EMPTY);

        stack.setDamageValue(0);
        MobInventorySnapshot.Changes changes = initial.changesTo(snapshot(inventory, ItemStack.EMPTY, ItemStack.EMPTY));

        assertEquals(1, changes.added().size());
        var added = changes.added().entrySet().iterator().next();
        assertEquals(1, added.getKey().countIn(sword(0)));
        assertEquals(1, added.getValue());
        assertEquals(1, changes.removed().size());
        var removed = changes.removed().entrySet().iterator().next();
        assertEquals(1, removed.getKey().countIn(sword(17)));
        assertEquals(1, removed.getValue());
    }

    @Test
    public void swappingDifferentVariantsOfSameItemBetweenHandsIsRecognized() {
        SimpleContainer inventory = new SimpleContainer(4);
        ItemStack first = sword(17);
        ItemStack second = sword(6);
        MobInventorySnapshot initial = snapshot(inventory, first, second);
        MobInventorySnapshot.Changes changes = initial.changesTo(snapshot(inventory, second, first));

        assertTrue(changes.handsSwapped());
        assertTrue(changes.added().isEmpty());
        assertTrue(changes.removed().isEmpty());
        assertTrue(changes.disarmedToInventory().isEmpty());
        assertTrue(changes.disarmedTaken().isEmpty());
    }

    @Test
    public void unchangedStashCannotMaskTakingMatchingHandStack() {
        SimpleContainer inventory = new SimpleContainer(4);
        ItemStack equipped = new ItemStack(Items.DIAMOND, 3);
        inventory.setItem(0, new ItemStack(Items.DIAMOND));
        inventory.setItem(MAIN_HAND, equipped.copy());
        MobInventorySnapshot initial = snapshot(inventory, equipped, ItemStack.EMPTY);
        MobInventorySnapshot.Changes changes = initial.changesTo(snapshot(inventory, ItemStack.EMPTY, ItemStack.EMPTY));

        assertEquals(List.of("3 " + equipped.getHoverName().getString()), changes.disarmedTaken());
        assertTrue(changes.diamondsTaken());
        assertTrue(changes.disarmedToInventory().isEmpty());
        assertTrue(changes.removed().isEmpty());
    }

    @Test
    public void disarmedStackCanBePartlyStashedAndPartlyTaken() {
        SimpleContainer inventory = new SimpleContainer(4);
        ItemStack equipped = new ItemStack(Items.DIAMOND, 4);
        inventory.setItem(0, new ItemStack(Items.DIAMOND));
        MobInventorySnapshot initial = snapshot(inventory, equipped, ItemStack.EMPTY);

        inventory.getItem(0).grow(2);
        MobInventorySnapshot.Changes changes = initial.changesTo(snapshot(inventory, ItemStack.EMPTY, ItemStack.EMPTY));

        List<String> twoDiamonds = List.of("2 " + equipped.getHoverName().getString());
        assertEquals(twoDiamonds, changes.disarmedToInventory());
        assertEquals(twoDiamonds, changes.disarmedTaken());
        assertTrue(changes.removed().isEmpty());
    }

    @Test
    public void movingOneOfTwoMatchingHandStacksToStashIsNotTheft() {
        SimpleContainer inventory = new SimpleContainer(4);
        ItemStack equipped = new ItemStack(Items.DIAMOND);
        MobInventorySnapshot initial = snapshot(inventory, equipped, equipped);

        inventory.setItem(0, equipped.copy());
        MobInventorySnapshot.Changes changes = initial.changesTo(snapshot(inventory, equipped, ItemStack.EMPTY));

        assertEquals(List.of(equipped.getHoverName().getString()), changes.disarmedToInventory());
        assertTrue(changes.disarmedTaken().isEmpty());
        assertTrue(changes.removed().isEmpty());
        assertFalse(changes.diamondsTaken());
    }

    private static MobInventorySnapshot snapshot(SimpleContainer inventory, ItemStack mainHand, ItemStack offHand) {
        return new MobInventorySnapshot(inventory, mainHand, offHand);
    }

    private static ItemStack sword(int damage) {
        ItemStack stack = new ItemStack(Items.IRON_SWORD);
        stack.setDamageValue(damage);
        return stack;
    }
}
