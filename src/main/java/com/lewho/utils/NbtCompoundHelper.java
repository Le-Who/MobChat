// SPDX-FileCopyrightText: 2025 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
// Assets CC-BY-NC-SA-4.0; CreatureChat™ trademark © lewho LLC - unauthorized use prohibited
package com.lewho.utils;

import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.LongArrayTag;

public class NbtCompoundHelper {
    public static void putUuid(CompoundTag nbt, String key, UUID uuid) {
        nbt.putIntArray(key, UUIDUtil.uuidToIntArray(uuid));
    }

    public static UUID getUuid(CompoundTag nbt, String key) {
        return decodeUuid(nbt.get(key));
    }

    public static UUID decodeUuid(Object tag) {
        if (tag instanceof IntArrayTag ints && ints.size() == 4) {
            return UUIDUtil.uuidFromIntArray(ints.getAsIntArray());
        }
        if (tag instanceof LongArrayTag longs && longs.size() == 2) {
            long[] values = longs.getAsLongArray();
            return new UUID(values[0], values[1]);
        }
        return null;
    }

    public static boolean containsUuid(CompoundTag nbt, String key) {
        return getUuid(nbt, key) != null;
    }
}
