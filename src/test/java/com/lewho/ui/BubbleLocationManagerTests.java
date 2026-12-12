// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.ui;

import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static com.lewho.ui.BubbleLocationManager.*;
import static org.junit.jupiter.api.Assertions.*;

class BubbleLocationManagerTests {
    private final UUID id = UUID.randomUUID();

    @AfterEach
    void reset() {
        clear();
    }

    @Test
    void clicksFollowRotatedArrowsEvenAboveAndBelowTheMob() {
        Vec3 anchor = new Vec3(29_000_000.24, 200, -29_000_000.05);
        for (int degrees = 0; degrees < 360; degrees += 10) {
            float yaw = (float) Math.toRadians(degrees);
            for (int elevation : new int[]{-90, -35, 0, 35, 90}) {
                float pitch = (float) Math.toRadians(elevation);
                updateBubbleData(id, anchor, 2.56, 1.18, new Quaternionf().rotationY(yaw).rotateX(pitch));
                Vec3 camera = anchor.add(new Vec3(new Vector3f(0, 0, -3).rotateX(pitch).rotateY(yaw)));
                for (int x : new int[]{-55, 55}) {
                    Vec3 point = anchor.add(new Vec3(new Vector3f(-x * .02f, .16f, 0).rotateX(pitch).rotateY(yaw)));
                    Hit hit = closestHit(camera, point.subtract(camera).normalize());
                    assertEquals(new Hit(id, x < 0 ? Region.LEFT : Region.RIGHT), hit);
                }
            }
        }
    }

    @Test
    void onlyNearestForwardIntersectionCounts() {
        Vec3 origin = new Vec3(0, 1, 0);
        updateBubbleData(UUID.randomUUID(), new Vec3(0, 0, 5), 2.56, 1.18, new Quaternionf());
        updateBubbleData(id, new Vec3(0, 0, 2), 2.56, 1.18, new Quaternionf());
        assertEquals(new Hit(id, Region.TOP), closestHit(origin, new Vec3(0, 0, 1)));
        assertNull(closestHit(origin, new Vec3(0, 0, -1)));
        assertNull(closestHit(origin, new Vec3(1, 0, 0)));
        assertNull(closestHit(origin, new Vec3(0, 1, 1)));
    }
}
