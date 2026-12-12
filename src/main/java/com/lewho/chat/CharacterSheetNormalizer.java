// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.chat;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.lewho.json.JsonFragments;

import java.util.ArrayList;
import java.util.List;

public class CharacterSheetNormalizer {
    private static final Gson GSON = new Gson();
    private static final String MISSING = "N/A";

    public static String normalize(String response) {
        if (response == null) {
            return "";
        }

        String trimmed = response.trim();
        JsonObject character = JsonFragments.firstObject(trimmed, CharacterSheetNormalizer::parseJsonObject);
        if (character == null) {
            character = new JsonObject();
            for (String field : List.of("name", "short_greeting", "greeting", "personality", "speaking_style",
                    "class_name", "class", "alignment", "background")) {
                character.addProperty(field, JsonFragments.stringField(trimmed, field));
            }
            if (MISSING.equals(stringValue(character, "name"))
                    || MISSING.equals(firstStringValue(character, "short_greeting", "greeting"))) {
                return trimmed;
            }
        } else if (!looksLikeCharacterJson(character)) {
            return trimmed;
        }

        return String.join("\n",
                "- Name: " + stringValue(character, "name"),
                "- Personality: " + stringValue(character, "personality"),
                "- Speaking Style / Tone: " + stringValue(character, "speaking_style"),
                "- Class: " + firstStringValue(character, "class_name", "class"),
                "- Skills: " + stringValue(character, "skills"),
                "- Likes: " + stringValue(character, "likes"),
                "- Dislikes: " + stringValue(character, "dislikes"),
                "- Alignment: " + stringValue(character, "alignment"),
                "- Background: " + stringValue(character, "background"),
                "- Short Greeting: \"" + firstStringValue(character, "short_greeting", "greeting") + "\""
        );
    }

    private static boolean looksLikeCharacterJson(JsonObject object) {
        return object.has("name")
                && (object.has("short_greeting") || object.has("greeting"))
                && (object.has("speaking_style") || object.has("class_name") || object.has("personality"));
    }

    private static JsonObject parseJsonObject(String json) {
        try {
            JsonElement element = GSON.fromJson(json, JsonElement.class);
            if (element != null && element.isJsonObject()) {
                return element.getAsJsonObject();
            }
        } catch (JsonSyntaxException ignored) {
            return null;
        }
        return null;
    }

    private static String firstStringValue(JsonObject object, String... keys) {
        for (String key : keys) {
            String value = stringValue(object, key);
            if (!MISSING.equals(value)) {
                return value;
            }
        }
        return MISSING;
    }

    private static String stringValue(JsonObject object, String key) {
        if (object == null || key == null || !object.has(key) || object.get(key).isJsonNull()) {
            return MISSING;
        }

        JsonElement element = object.get(key);
        if (element.isJsonArray()) {
            return joinArray(element.getAsJsonArray());
        }
        if (!element.isJsonPrimitive()) {
            return MISSING;
        }

        String value = element.getAsString();
        return clean(value);
    }

    private static String joinArray(JsonArray array) {
        List<String> values = new ArrayList<>();
        for (JsonElement element : array) {
            if (element != null && element.isJsonPrimitive()) {
                String value = clean(element.getAsString());
                if (!MISSING.equals(value)) {
                    values.add(value);
                }
            }
        }
        return values.isEmpty() ? MISSING : String.join(", ", values);
    }

    private static String clean(String value) {
        if (value == null) {
            return MISSING;
        }
        String cleaned = value.trim().replace("\r", " ").replace("\n", " ");
        while (cleaned.contains("  ")) {
            cleaned = cleaned.replace("  ", " ");
        }
        return cleaned.isEmpty() ? MISSING : cleaned;
    }
}
