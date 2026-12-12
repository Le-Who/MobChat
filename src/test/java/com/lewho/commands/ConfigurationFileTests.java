// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.commands;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigurationFileTests {
    @TempDir
    Path directory;

    @Test
    void fallsBackOnlyWhenTheWorldConfigurationIsMissing() throws Exception {
        Path worldConfig = directory.resolve("world.json");
        Path defaultConfig = directory.resolve("root.json");
        Files.writeString(defaultConfig, "{\"apiKey\":\"root-fixture-key\"}");
        ConfigurationHandler handler = new ConfigurationHandler(worldConfig, defaultConfig);

        assertEquals("root-fixture-key", handler.loadConfig().getActiveApiKey());
        Files.writeString(worldConfig, "{\"apiKey\":\"incomplete-fixture-key\"");
        assertEquals("", handler.loadConfig().getActiveApiKey());
        assertTrue(Files.readString(worldConfig).contains("incomplete-fixture-key"));
    }

    @Test
    void nullFieldsDoNotBreakLoginStoryOrSetup() throws Exception {
        Path world = directory.resolve("world.json");
        Files.writeString(world, """
                {"story":null,"url":null,"whitelist":[null,"cow"],"blacklist":null,
                 "apiKey":" one, , two","model":"first,second"}
                """);
        var handler = new ConfigurationHandler(world, directory.resolve("root.json"));
        var config = handler.loadConfig();
        assertEquals("", config.getStory());
        assertEquals("", ConfigurationScreenData.fromConfig(config).url());
        assertEquals(java.util.List.of("cow"), config.getWhitelist());
        assertTrue(config.getBlacklist().isEmpty());
        config.rotateApiKey();
        config.rotateModel();
        assertEquals("two", config.getActiveApiKey());
        assertEquals("second", config.getActiveModel());
        config.setApiKey("replacement");
        config.setModel("new");
        assertEquals("replacement", config.getActiveApiKey());
        assertEquals("new", config.getActiveModel());
        assertTrue(handler.saveConfig(config, true));
        assertFalse(Files.readString(world).contains("two"));
        assertEquals("new", handler.loadConfig().getActiveModel());
    }

    @Test
    void keepsStoredConfigurationWhenTheReplacementCannotBeSerialized() throws Exception {
        Path worldConfig = directory.resolve("world.json");
        ConfigurationHandler handler = new ConfigurationHandler(worldConfig, directory.resolve("root.json"));
        ConfigurationHandler.Config config = new ConfigurationHandler.Config();
        config.setStory("Мандрівник 🐈");
        assertTrue(handler.saveConfig(config, true));
        assertEquals("Мандрівник 🐈", handler.loadConfig().getStory());
        String original = Files.readString(worldConfig);

        config.setPercentOfContext(Double.NaN);
        assertFalse(handler.saveConfig(config, true));
        assertEquals(original, Files.readString(worldConfig));
    }
}
