// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.json;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;

import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class JsonFragments {
    private static final Gson GSON = new Gson();
    private static final Pattern STRING_FIELD = Pattern.compile("\"([a-z_]+)\"\\s*:\\s*\"");

    private JsonFragments() {
    }

    public static boolean containsObject(String input) {
        return firstObject(input, ignored -> true) != null;
    }

    public static <T> T firstObject(String input, Function<String, T> parse) {
        int start = -1;
        int depth = 0;
        for (int i = 0; i < input.length(); i++) {
            char current = input.charAt(i);
            if (current == '{') {
                if (depth++ == 0) start = i;
            } else if (depth > 0 && current == '"') {
                i = closingQuote(input, i);
                if (i < 0) return null;
            } else if (depth > 0 && current == '}' && --depth == 0) {
                T result = parse.apply(input.substring(start, i + 1));
                if (result != null) return result;
            }
        }
        return null;
    }

    public static String stringField(String input, String name) {
        Matcher matcher = STRING_FIELD.matcher(input);
        while (matcher.find()) {
            if (!name.equals(matcher.group(1))) continue;
            int start = matcher.end() - 1;
            int end = closingQuote(input, start);
            if (end < 0) return null;
            try {
                return GSON.fromJson(input.substring(start, end + 1), String.class);
            } catch (JsonSyntaxException malformed) {
                return null;
            }
        }
        return null;
    }

    private static int closingQuote(String input, int start) {
        for (int i = start + 1; i < input.length(); i++) {
            char current = input.charAt(i);
            if (current == '"') return i;
            if (current == '\\') i++;
        }
        return -1;
    }
}
