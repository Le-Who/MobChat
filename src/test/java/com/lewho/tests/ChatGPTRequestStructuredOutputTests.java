// SPDX-FileCopyrightText: 2026 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
package com.lewho.tests;

import com.lewho.chat.ChatGPTRequest;
import com.lewho.chat.ChatDataManager.ChatSender;
import com.lewho.chat.ChatMessage;
import com.google.gson.JsonParser;
import com.lewho.commands.ConfigurationHandler;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.AbstractList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ChatGPTRequestStructuredOutputTests {
    private static final String PATH = "/v1/chat/completions";

    @Test
    public void snapshotExpandsAndCopiesOnlyTheNewestFittingHistory() throws Exception {
        List<String> bodies = new ArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(PATH, exchange -> handleSuccess(exchange, bodies));
        server.start();
        try {
            ConfigurationHandler.Config config = new ConfigurationHandler.Config();
            config.setUrl("http://127.0.0.1:" + server.getAddress().getPort() + PATH);
            config.setApiKey("test-key");
            config.setModel("local-test");
            config.setMaxOutputTokens(1024);
            config.setMaxContextTokens(1034);
            config.setPercentOfContext(1.0);
            ChatMessage last = new ChatMessage("{{who}}", ChatSender.USER, "Alex");
            List<ChatMessage> history = new AbstractList<>() {
                public int size() { return 10000; }
                public ChatMessage get(int i) {
                    return switch (i) {
                        case 9999 -> last;
                        case 9998 -> new ChatMessage("Hi", ChatSender.ASSISTANT, "Alex");
                        case 9997 -> new ChatMessage("too old", ChatSender.USER, "Alex");
                        default -> throw new AssertionError("Read beyond the context window at " + i);
                    };
                }
            };
            var response = ChatGPTRequest.fetchMessageFromChatGPT(config, "NPC", java.util.Map.of("who", "Alex"),
                    history, ChatGPTRequest.StructuredOutputMode.CHAT);
            last.message = "changed";
            assertEquals("{\"message\":\"ok\",\"actions\":[]}", response.join());
            var messages = JsonParser.parseString(bodies.get(0)).getAsJsonObject().getAsJsonArray("messages");
            assertEquals(3, messages.size());
            assertEquals("Hi", messages.get(1).getAsJsonObject().get("content").getAsString());
            assertEquals("Alex", messages.get(2).getAsJsonObject().get("content").getAsString());
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void jsonModeUsesStructuredResponseSchema() throws Exception {
        List<String> requestBodies = new ArrayList<>();

        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext(PATH, exchange -> handleSuccess(exchange, requestBodies));
        server.start();

        String url = "http://localhost:" + server.getAddress().getPort() + PATH;
        ConfigurationHandler.Config config = new ConfigurationHandler.Config();
        config.setUrl(url);
        config.setApiKey("test-key");
        config.setModel("gemini-test");
        config.setTimeout(1);

        CompletableFuture<String> future = ChatGPTRequest.fetchMessageFromChatGPT(
                config, "Reply as JSON.", new HashMap<>(), new ArrayList<>(), true);
        String response = future.join();

        server.stop(0);

        assertEquals("{\"message\":\"ok\",\"actions\":[]}", response);
        assertEquals(1, requestBodies.size());
        String body = requestBodies.get(0);
        assertTrue(body.contains("\"response_format\""));
        assertTrue(body.contains("\"type\":\"json_schema\""));
        assertTrue(body.contains("\"name\":\"creaturechat_response\""));
        assertTrue(body.contains("\"FOLLOW\""));
        assertTrue(body.contains("\"FRIENDSHIP\""));
        assertTrue(body.contains("\"required\":[\"type\",\"value\"]"));
        assertTrue(body.contains("\"value\":{"));
        assertTrue(body.contains("\"type\":\"integer\""));
        assertFalse(body.contains("\"type\":[\"integer\",\"null\"]"));
    }

    @Test
    public void characterModeUsesStructuredCharacterSchema() throws Exception {
        List<String> requestBodies = new ArrayList<>();

        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext(PATH, exchange -> handleSuccess(exchange, requestBodies));
        server.start();

        String url = "http://localhost:" + server.getAddress().getPort() + PATH;
        ConfigurationHandler.Config config = new ConfigurationHandler.Config();
        config.setUrl(url);
        config.setApiKey("test-key");
        config.setModel("gemini-test");
        config.setTimeout(1);

        CompletableFuture<String> future = ChatGPTRequest.fetchMessageFromChatGPT(
                config, "Create a character.", new HashMap<>(), new ArrayList<>(),
                ChatGPTRequest.StructuredOutputMode.CHARACTER);
        String response = future.join();

        server.stop(0);

        assertEquals("{\"message\":\"ok\",\"actions\":[]}", response);
        assertEquals(1, requestBodies.size());
        String body = requestBodies.get(0);
        assertTrue(body.contains("\"response_format\""));
        assertTrue(body.contains("\"type\":\"json_schema\""));
        assertTrue(body.contains("\"name\":\"creaturechat_character\""));
        assertTrue(body.contains("\"short_greeting\""));
        assertTrue(body.contains("\"speaking_style\""));
        assertTrue(body.contains("\"class_name\""));
        assertTrue(!body.contains("\"actions\""));
    }

    @Test
    public void systemPromptPreservesOrderedSubstitutionAndLiteralText() throws Exception {
        List<String> bodies = new ArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(PATH, exchange -> handleSuccess(exchange, bodies));
        server.start();
        try {
            ConfigurationHandler.Config config = new ConfigurationHandler.Config();
            config.setUrl("http://127.0.0.1:" + server.getAddress().getPort() + PATH);
            config.setApiKey("test-key");
            config.setModel("local-test");
            HashMap<String, String> context = new HashMap<>();
            context.put("a", "{{b}}");
            context.put("b", "$1\\Steve");
            context.put("c", "");
            for (String template : List.of("{{b}}{{c}} {{b}}!", "{{a}}", "{{unknown}} {{b}} {{", "{{a{{b}}}}")) {
                ChatGPTRequest.fetchMessageFromChatGPT(config, template, context, List.of(), true).join();
                var messages = JsonParser.parseString(bodies.remove(0)).getAsJsonObject().getAsJsonArray("messages");
                assertEquals(ChatGPTRequest.replacePlaceholders(template, new HashMap<>(context)),
                        messages.get(0).getAsJsonObject().get("content").getAsString());
            }
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void systemPromptPreservesJsonExampleQuotes() throws Exception {
        List<String> requestBodies = new ArrayList<>();

        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext(PATH, exchange -> handleSuccess(exchange, requestBodies));
        server.start();

        String url = "http://localhost:" + server.getAddress().getPort() + PATH;
        ConfigurationHandler.Config config = new ConfigurationHandler.Config();
        config.setUrl(url);
        config.setApiKey("test-key");
        config.setModel("gemini-test");
        config.setTimeout(1);

        HashMap<String, String> context = new HashMap<>();
        context.put("player_name", "Steve");
        String systemPrompt = "Output ONLY JSON like {\"message\":\"Hi {{player_name}}\",\"actions\":[]}";

        ChatGPTRequest.fetchMessageFromChatGPT(
                config, systemPrompt, context, new ArrayList<>(), true).join();

        server.stop(0);

        assertEquals(1, requestBodies.size());
        String body = requestBodies.get(0);
        assertTrue(body.contains("\\\"message\\\""));
        assertTrue(body.contains("\\\"Hi Steve\\\""));
        assertTrue(body.contains("\\\"actions\\\""));
    }

    @Test
    public void geminiThinkingLevelAddsReasoningEffort() throws Exception {
        List<String> requestBodies = new ArrayList<>();

        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext(PATH, exchange -> handleSuccess(exchange, requestBodies));
        server.start();

        String url = "http://localhost:" + server.getAddress().getPort() + PATH;
        ConfigurationHandler.Config config = new ConfigurationHandler.Config();
        config.setUrl("https://generativelanguage.googleapis.com/v1beta/openai/chat/completions");
        config.setApiKey("test-key");
        config.setModel("gemini-3.5-flash");
        config.setThinkingLevel("high");
        config.setTimeout(1);
        config.setUrl(url);

        ChatGPTRequest.fetchMessageFromChatGPT(
                config, "Reply as JSON.", new HashMap<>(), new ArrayList<>(), true).join();

        server.stop(0);

        assertEquals(1, requestBodies.size());
        assertTrue(requestBodies.get(0).contains("\"reasoning_effort\":\"high\""));
    }

    @Test
    public void geminiMinimalThinkingLevelAddsReasoningEffort() throws Exception {
        List<String> requestBodies = new ArrayList<>();

        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext(PATH, exchange -> handleSuccess(exchange, requestBodies));
        server.start();

        String url = "http://localhost:" + server.getAddress().getPort() + PATH;
        ConfigurationHandler.Config config = new ConfigurationHandler.Config();
        config.setUrl(url);
        config.setApiKey("test-key");
        config.setModel("gemini-3.1-flash-lite");
        config.setThinkingLevel("minimal");
        config.setTimeout(1);

        ChatGPTRequest.fetchMessageFromChatGPT(
                config, "Reply as JSON.", new HashMap<>(), new ArrayList<>(), true).join();

        server.stop(0);

        assertEquals(1, requestBodies.size());
        assertTrue(requestBodies.get(0).contains("\"reasoning_effort\":\"minimal\""));
    }

    @Test
    public void structuredHighThinkingUsesSafeOutputTokenFloor() throws Exception {
        List<String> requestBodies = new ArrayList<>();

        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext(PATH, exchange -> handleSuccess(exchange, requestBodies));
        server.start();

        String url = "http://localhost:" + server.getAddress().getPort() + PATH;
        ConfigurationHandler.Config config = new ConfigurationHandler.Config();
        config.setUrl(url);
        config.setApiKey("test-key");
        config.setModel("gemini-3.1-flash-lite");
        config.setThinkingLevel("high");
        config.setMaxOutputTokens(200);
        config.setTimeout(1);

        ChatGPTRequest.fetchMessageFromChatGPT(
                config, "Reply as JSON.", new HashMap<>(), new ArrayList<>(), true).join();

        server.stop(0);

        assertEquals(1, requestBodies.size());
        assertTrue(requestBodies.get(0).contains("\"max_tokens\":2048"));
        assertEquals(2048, ChatGPTRequest.lastRequestedMaxOutputTokens);
    }

    @Test
    public void structuredMediumThinkingUsesLargerOutputTokenFloor() throws Exception {
        List<String> requestBodies = new ArrayList<>();

        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext(PATH, exchange -> handleSuccess(exchange, requestBodies));
        server.start();

        String url = "http://localhost:" + server.getAddress().getPort() + PATH;
        ConfigurationHandler.Config config = new ConfigurationHandler.Config();
        config.setUrl(url);
        config.setApiKey("test-key");
        config.setModel("gemini-3.1-flash-lite");
        config.setThinkingLevel("medium");
        config.setMaxOutputTokens(200);
        config.setTimeout(1);

        ChatGPTRequest.fetchMessageFromChatGPT(
                config, "Reply as JSON.", new HashMap<>(), new ArrayList<>(), true).join();

        server.stop(0);

        assertEquals(1, requestBodies.size());
        assertTrue(requestBodies.get(0).contains("\"max_tokens\":1536"));
        assertEquals(1536, ChatGPTRequest.lastRequestedMaxOutputTokens);
    }

    @Test
    public void structuredLengthFinishReasonIsCapturedForDiagnostics() throws Exception {
        List<String> requestBodies = new ArrayList<>();

        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext(PATH, exchange -> {
            requestBodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String body = "{\"choices\":[{\"finish_reason\":\"length\",\"message\":{\"role\":\"assistant\",\"content\":\"Here is the JSON requested\"}}],\"usage\":{\"completion_tokens\":7}}";
            byte[] resp = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        server.start();

        String url = "http://localhost:" + server.getAddress().getPort() + PATH;
        ConfigurationHandler.Config config = new ConfigurationHandler.Config();
        config.setUrl(url);
        config.setApiKey("test-key");
        config.setModel("gemini-3.1-flash-lite");
        config.setTimeout(1);

        String response = ChatGPTRequest.fetchMessageFromChatGPT(
                config, "Reply as JSON.", new HashMap<>(), new ArrayList<>(), true).join();

        server.stop(0);

        assertEquals("Here is the JSON requested", response);
        assertEquals("length", ChatGPTRequest.lastFinishReason);
        assertEquals(7, ChatGPTRequest.lastCompletionTokens);
        assertTrue(ChatGPTRequest.lastStructuredResponseWarning.contains("truncated"));
    }

    @Test
    public void nonGeminiRequestDoesNotSendReasoningEffort() throws Exception {
        List<String> requestBodies = new ArrayList<>();

        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext(PATH, exchange -> handleSuccess(exchange, requestBodies));
        server.start();

        String url = "http://localhost:" + server.getAddress().getPort() + PATH;
        ConfigurationHandler.Config config = new ConfigurationHandler.Config();
        config.setUrl(url);
        config.setApiKey("test-key");
        config.setModel("gpt-4o-mini");
        config.setThinkingLevel("high");
        config.setTimeout(1);

        ChatGPTRequest.fetchMessageFromChatGPT(
                config, "Reply as JSON.", new HashMap<>(), new ArrayList<>(), true).join();

        server.stop(0);

        assertEquals(1, requestBodies.size());
        assertTrue(!requestBodies.get(0).contains("reasoning_effort"));
    }

    @Test
    public void openRouterGeminiModelDoesNotSendGoogleReasoningEffort() throws Exception {
        List<String> requestBodies = new ArrayList<>();

        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext(PATH, exchange -> handleSuccess(exchange, requestBodies));
        server.start();

        String url = "http://localhost:" + server.getAddress().getPort() + PATH;
        ConfigurationHandler.Config config = new ConfigurationHandler.Config();
        config.setUrl(url);
        config.setApiKey("test-key");
        config.setModel("google/gemini-2.5-flash");
        config.setThinkingLevel("high");
        config.setTimeout(1);

        ChatGPTRequest.fetchMessageFromChatGPT(
                config, "Reply as JSON.", new HashMap<>(), new ArrayList<>(), true).join();

        server.stop(0);

        assertEquals(1, requestBodies.size());
        assertTrue(!requestBodies.get(0).contains("reasoning_effort"));
    }

    private static void handleSuccess(HttpExchange exchange, List<String> requestBodies) throws IOException {
        requestBodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        String body = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"{\\\"message\\\":\\\"ok\\\",\\\"actions\\\":[]}\"}}]}";
        byte[] resp = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, resp.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(resp);
        }
    }
}
