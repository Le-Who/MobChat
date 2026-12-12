// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.tests;

import com.lewho.utils.NbtCompoundHelper;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class NbtCompoundHelperTests {
    private static final String KEY = "CCUUID";
    private static final UUID ID = UUID.fromString("fedcba98-7654-3210-89ab-cdeffedcba98");

    @Test
    public void preservesBothSavedIdentityFormats() {
        CompoundTag tag = new CompoundTag();
        NbtCompoundHelper.putUuid(tag, KEY, ID);
        assertEquals(ID, NbtCompoundHelper.getUuid(tag, KEY));
        tag.putIntArray(KEY, new int[]{0xfedcba98, 0x76543210, 0x89abcdef, 0xfedcba98});
        assertEquals(ID, NbtCompoundHelper.getUuid(tag, KEY));
        tag.putLongArray(KEY, new long[]{ID.getMostSignificantBits(), ID.getLeastSignificantBits()});
        assertEquals(ID, NbtCompoundHelper.getUuid(tag, KEY));
    }

    @Test
    public void missingOrMalformedIdentityIsIgnored() {
        CompoundTag tag = new CompoundTag();
        assertNull(NbtCompoundHelper.getUuid(tag, KEY));
        tag.putString(KEY, ID.toString());
        assertNull(NbtCompoundHelper.getUuid(tag, KEY));
        for (int size = 0; size <= 5; size++) {
            if (size != 4) {
                tag.putIntArray(KEY, new int[size]);
                assertNull(NbtCompoundHelper.getUuid(tag, KEY));
            }
            if (size != 2) {
                tag.putLongArray(KEY, new long[size]);
                assertNull(NbtCompoundHelper.getUuid(tag, KEY));
            }
        }
    }
}
