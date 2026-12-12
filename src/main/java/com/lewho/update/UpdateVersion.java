// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.update;

import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;

public final class UpdateVersion {
    private UpdateVersion() {
    }

    public static boolean isNewer(String candidateVersion, String currentVersion) {
        return compareModVersions(candidateVersion, currentVersion) > 0;
    }

    public static String minecraftVersion(String version) {
        if (version == null) {
            return "";
        }
        int plus = version.indexOf('+');
        if (plus < 0 || plus == version.length() - 1) {
            return "";
        }
        return version.substring(plus + 1);
    }

    public static int compareModVersions(String left, String right) {
        try {
            Version candidate = SemanticVersion.parse(modPart(left));
            return candidate.compareTo(SemanticVersion.parse(modPart(right)));
        } catch (VersionParsingException malformed) {
            return 0;
        }
    }

    private static String modPart(String value) {
        if (value == null || value.isBlank()) {
            return "0";
        }
        String normalized = value.trim();
        if (normalized.startsWith("v") || normalized.startsWith("V")) {
            normalized = normalized.substring(1);
        }
        int plus = normalized.indexOf('+');
        if (plus >= 0) {
            normalized = normalized.substring(0, plus);
        }
        return normalized;
    }
}
