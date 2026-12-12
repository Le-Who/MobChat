// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.goals;

import com.lewho.goals.LeadPlayerGoal.Step;
import com.lewho.goals.LeadPlayerGoal.Tour;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class LeadPlayerGoalTests {
    private static final Vec3 FIRST = new Vec3(30, 0, 0);
    private static final Vec3 SECOND = new Vec3(60, 0, 0);

    @Test
    void choosingTheLastTargetDoesNotFinishTheTour() {
        Tour tour = new Tour(2);
        assertEquals(Step.SELECT, tour.tick(Vec3.ZERO, null));
        assertEquals(Step.SELECT, tour.tick(FIRST, FIRST));
        assertEquals(Step.MOVE, tour.tick(SECOND.add(-2, 0, 0), SECOND));
        assertEquals(Step.ARRIVE, tour.tick(SECOND.add(-1, 0, 0), SECOND));
        assertFalse(tour.active());
        assertEquals(Step.STOP, tour.tick(SECOND, SECOND));
    }

    @Test
    void timedOutTargetsNeverCountAndABlockedTourStops() {
        Tour tour = new Tour(2);
        assertEquals(Step.SELECT, tour.tick(Vec3.ZERO, null));
        for (int tick = 1; tick < 200; tick++) assertEquals(Step.MOVE, tour.tick(Vec3.ZERO, FIRST));
        assertEquals(Step.SELECT, tour.tick(Vec3.ZERO, FIRST));
        assertEquals(Step.SELECT, tour.tick(FIRST, FIRST));
        for (int tick = 1; tick < 199; tick++) assertEquals(Step.MOVE, tour.tick(FIRST, SECOND));
        assertEquals(Step.STOP, tour.tick(FIRST, SECOND));
        assertFalse(tour.active());
    }

    @Test
    void reachingTheFinalTargetAtTheDeadlineCounts() {
        Tour tour = new Tour(1);
        assertEquals(Step.SELECT, tour.tick(Vec3.ZERO, null));
        for (int tick = 1; tick < 200; tick++) assertEquals(Step.MOVE, tour.tick(Vec3.ZERO, FIRST));
        assertEquals(Step.ARRIVE, tour.tick(FIRST, FIRST));
    }
}
