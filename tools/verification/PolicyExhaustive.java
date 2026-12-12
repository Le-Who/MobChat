// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
import com.lewho.chat.BehaviorPolicy;
import com.lewho.chat.PlayerData;
import com.lewho.message.Behavior;
import java.util.ArrayList;
import java.util.List;

public final class PolicyExhaustive {
    private static final Behavior[] ACTIONS = {
            new Behavior("PROTECT", null), new Behavior("ATTACK", null),
            new Behavior("GUARD_HOME", null), new Behavior("RETURN_HOME", null),
            new Behavior("UNPROTECT", null), new Behavior("FOLLOW", null),
            null, new Behavior(null, 3), friendship(null), friendship(Integer.MIN_VALUE),
            friendship(-3), friendship(-2), friendship(-1), friendship(0),
            friendship(1), friendship(2), friendship(3), friendship(Integer.MAX_VALUE)
    };
    private static long cases, mismatches, ambientFailures, homeFailures, absentPlayerFailures;
    private static String first;

    private static Behavior friendship(Integer value) {
        return new Behavior("FRIENDSHIP", value);
    }

    private static boolean allowedByPrefix(List<Behavior> input, int index, int initial, boolean hasHome) {
        Behavior action = input.get(index);
        if (action == null || action.getName() == null) return false;
        boolean attack = "ATTACK".equals(action.getName());
        switch (action.getName()) {
            case "FRIENDSHIP": return action.getArgument() != null;
            case "RETURN_HOME", "GUARD_HOME": if (hasHome) return true; break;
            case "ATTACK": break;
            default: return true;
        }
        for (int j = index - 1; j >= 0; j--) {
            Behavior prior = input.get(j);
            if (prior == null) continue;
            if (attack && "PROTECT".equals(prior.getName())) return false;
            if ("FRIENDSHIP".equals(prior.getName()) && prior.getArgument() != null) {
                return attack ? prior.getArgument() <= 0 : prior.getArgument() >= 3;
            }
        }
        return attack ? initial <= 0 : initial >= 3;
    }

    private static void check(List<Behavior> input, Integer initial, boolean ambient, boolean home) {
        PlayerData player = initial == null ? null : new PlayerData();
        if (player != null) player.friendship = initial;
        List<Behavior> expected = new ArrayList<>();
        if (!ambient && input != null) {
            for (int i = 0; i < input.size(); i++) {
                if (allowedByPrefix(input, i, initial == null ? 0 : initial, home)) expected.add(input.get(i));
            }
        }
        List<Behavior> actual = BehaviorPolicy.filterAllowed(input, player, ambient, home);
        cases++;
        if (expected.equals(actual) && (player == null || player.friendship == initial.intValue())) return;
        mismatches++;
        if (ambient) ambientFailures++;
        if (home) homeFailures++;
        if (initial == null) absentPlayerFailures++;
        if (first == null) {
            first = "initial=" + initial + " ambient=" + ambient + " hasHome=" + home
                    + " input=" + input + " expected=" + expected + " actual=" + actual
                    + " friendshipAfterFilter=" + (player == null ? null : player.friendship);
        }
    }

    private static void allContexts(List<Behavior> actions) {
        for (Integer friendship : new Integer[]{0, -3, -2, -1, 1, 2, 3, null}) {
            for (int flags = 0; flags < 4; flags++) {
                check(actions, friendship, (flags & 1) != 0, (flags & 2) != 0);
            }
        }
    }

    private static void generate(List<Behavior> actions, int remaining) {
        if (remaining == 0) {
            allContexts(actions);
            return;
        }
        for (Behavior action : ACTIONS) {
            actions.add(action);
            generate(actions, remaining - 1);
            actions.remove(actions.size() - 1);
        }
    }

    public static void main(String[] args) {
        int depth = args.length == 0 ? 4 : Integer.parseInt(args[0]);
        allContexts(null);
        for (int n = 0; n <= depth; n++) generate(new ArrayList<>(), n);
        System.out.printf("actions=%d depth=%d cases=%d mismatches=%d ambientFailures=%d homePresentFailures=%d absentPlayerFailures=%d%n",
                ACTIONS.length, depth, cases, mismatches, ambientFailures, homeFailures, absentPlayerFailures);
        if (first != null) {
            System.out.println("First counterexample " + first);
            System.exit(1);
        }
    }
}
