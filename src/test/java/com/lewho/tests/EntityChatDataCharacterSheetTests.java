// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.tests;

import com.lewho.chat.CharacterSheetNormalizer;
import com.lewho.chat.EntityChatData;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class EntityChatDataCharacterSheetTests {

    @Test
    public void propertiesMatchWholeLabelsAndStopAtTheLineBoundary() {
        EntityChatData data = new EntityChatData("entity-id");
        data.characterSheet = "- Dislikes: salt\r\n  LIKES: jam: plum\r\n- Likes: tea\n- Village: 0\n"
                + "- Short Greeting:  \n- Background: traveler\n- Greeting: \"Welcome!\"";
        assertEquals("jam: plum", data.getCharacterProp("Likes"));
        assertEquals("N/A", data.getCharacterProp("Age"));
        assertEquals("Welcome!", data.getShortGreetingOrFallback("Hi"));
        data.characterSheet = "Name: Ash\n- Age: 42";
        assertEquals("42", data.getCharacterProp("age"));
        assertEquals("N/A", data.getCharacterProp("Likes"));
        assertEquals("Hi", data.getShortGreetingOrFallback("Hi"));
    }

    @Test
    public void shortGreetingFallsBackWhenPropertyIsMissing() {
        EntityChatData data = new EntityChatData("entity-id");
        data.characterSheet = """
                - Name: Yen
                - Personality: Stoic
                - Speaking Style / Tone: Calm
                """;

        assertEquals("Hello there.", data.getShortGreetingOrFallback("Hello there."));
    }

    @Test
    public void shortGreetingUsesGreetingAliasWhenModelOmitsShortPrefix() {
        EntityChatData data = new EntityChatData("entity-id");
        data.characterSheet = """
                - Name: Yen
                - Greeting: "Stand steady. Speak clearly."
                """;

        assertEquals("Stand steady. Speak clearly.", data.getShortGreetingOrFallback("Hello there."));
    }

    @Test
    public void shortGreetingFallsBackWhenGreetingIsOnlyNonverbalEmote() {
        EntityChatData data = new EntityChatData("entity-id");
        data.characterSheet = """
                - Name: Yen
                - Short Greeting: "<looks away>"
                """;

        assertEquals("Hello there.", data.getShortGreetingOrFallback("Hello there."));
    }

    @Test
    public void spokenFallbackNeverUsesNoResponseEmotes() {
        assertEquals("Я задумался на миг. Скажи еще раз?", EntityChatData.getSpokenFallbackMessage("Русский (Россия)"));
        assertEquals("I lost my words for a moment. Say that again?", EntityChatData.getSpokenFallbackMessage("English (US)"));
    }

    @Test
    public void structuredCharacterJsonNormalizesToLegacyCharacterSheet() {
        String normalized = CharacterSheetNormalizer.normalize("""
                {
                  "name": "Ysolara-Keth",
                  "personality": "Principled, severe, quietly protective",
                  "speaking_style": "Stoic and formal",
                  "class_name": "Villain",
                  "skills": ["strategy", "contract law"],
                  "likes": ["order", "clear terms"],
                  "dislikes": ["chaos", "broken oaths"],
                  "alignment": "Lawful Neutral",
                  "background": "exiled magistrate",
                  "short_greeting": "State your business plainly."
                }
                """);

        EntityChatData data = new EntityChatData("entity-id");
        data.characterSheet = normalized;

        assertTrue(normalized.contains("- Speaking Style / Tone: Stoic and formal"));
        assertTrue(normalized.contains("- Class: Villain"));
        assertEquals("Ysolara-Keth", data.getCharacterProp("Name"));
        assertEquals("strategy, contract law", data.getCharacterProp("Skills"));
        assertEquals("State your business plainly.", data.getShortGreetingOrFallback("Hello there."));
    }

    @Test
    public void truncatedStructuredCharacterJsonKeepsCompleteGreeting() {
        String normalized = CharacterSheetNormalizer.normalize("""
                {
                  "name": "Yra-Keth",
                  "personality": "grave but helpful",
                  "speaking_style": "stoic",
                  "class_name": "bone bard",
                  "short_greeting": "Кости стучат, но я отвечу."
                """);

        EntityChatData data = new EntityChatData("entity-id");
        data.characterSheet = normalized;

        assertEquals("Yra-Keth", data.getCharacterProp("Name"));
        assertEquals("stoic", data.getCharacterProp("Speaking Style / Tone"));
        assertEquals("Кости стучат, но я отвечу.", data.getShortGreetingOrFallback("Hello there."));
    }

    @Test
    public void legacyCharacterSheetIsPreservedWhenResponseIsNotJson() {
        String legacySheet = """
                - Name: Yen
                - Personality: Stoic
                - Short Greeting: "Hold your ground."
                """;

        assertEquals(legacySheet.trim(), CharacterSheetNormalizer.normalize(legacySheet));
    }

    @Test
    public void truncatedCharacterKeepsLongCompleteFieldsAndIgnoresIncompleteLists() {
        String background = "A".repeat(32_768);
        String sheet = CharacterSheetNormalizer.normalize("{\"name\":\"Ash\",\"greeting\":\"Hi\","
                + "\"background\":\"" + background + "\",\"skills\":[\"lost\"");
        assertTrue(sheet.contains("- Background: " + background));
        assertTrue(sheet.contains("- Short Greeting: \"Hi\""));
        assertTrue(sheet.contains("- Skills: N/A"));
    }
}
