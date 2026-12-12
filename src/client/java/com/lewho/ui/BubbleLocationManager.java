// SPDX-FileCopyrightText: 2025 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
// Assets CC-BY-NC-SA-4.0; CreatureChat™ trademark © lewho LLC - unauthorized use prohibited
package com.lewho.ui;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionfc;
import org.joml.Vector3d;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class BubbleLocationManager {
    private static final Map<UUID, BubbleData> bubbleDataMap = new ConcurrentHashMap<>();

    enum Region { LEFT, RIGHT, TOP }

    record Hit(UUID entityId, Region region) {}

    private record BubbleData(Vec3 position, double width, double height, Quaternionfc rotation) {}

    static void updateBubbleData(UUID entityId, Vec3 position, double width, double height, Quaternionfc rotation) {
        bubbleDataMap.put(entityId, new BubbleData(position, width, height, rotation));
    }

    static Hit closestHit(Vec3 origin, Vec3 direction) {
        Hit hit = null;
        double closest = Double.POSITIVE_INFINITY;
        Vector3d start = new Vector3d();
        Vector3d ray = new Vector3d();
        for (var entry : bubbleDataMap.entrySet()) {
            BubbleData bubble = entry.getValue();
            bubble.rotation.transformInverse(direction.x, direction.y, direction.z, ray);
            if (Math.abs(ray.z) < 1e-6) continue;
            Vec3 position = bubble.position;
            bubble.rotation.transformInverse(origin.x - position.x, origin.y - position.y, origin.z - position.z, start);
            double distance = -start.z / ray.z;
            if (distance <= 1e-6 || distance >= closest) continue;

            double x = -(start.x + distance * ray.x);
            double y = start.y + distance * ray.y;
            if (Math.abs(x) > bubble.width / 2 || y < 0 || y > bubble.height) continue;
            Region region = y > 0.70 * bubble.height ? Region.TOP : x < -0.5 ? Region.LEFT : Region.RIGHT;
            hit = new Hit(entry.getKey(), region);
            closest = distance;
        }
        return hit;
    }

    static void clear() {
        bubbleDataMap.clear();
    }
}
