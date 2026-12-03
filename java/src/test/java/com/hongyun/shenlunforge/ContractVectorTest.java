package com.hongyun.shenlunforge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/**
 * Runs the same vectors the Python reference implementation generated.
 *
 * <p>Each vector is a separate test so a failure names the case that diverged
 * rather than pointing at "the contract".
 */
class ContractVectorTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @TestFactory
    List<DynamicTest> contractVectors() throws Exception {
        JsonNode root;
        try (InputStream in = getClass().getResourceAsStream("/contract-vectors.json")) {
            assertTrue(in != null, "contract-vectors.json missing");
            root = MAPPER.readTree(in);
        }
        List<DynamicTest> tests = new ArrayList<>();
        for (JsonNode vector : root.get("vectors")) {
            tests.add(DynamicTest.dynamicTest(
                    vector.get("name").asText(),
                    () -> assertVector(vector)));
        }
        return tests;
    }

    private void assertVector(JsonNode vector) {
        JsonNode input = vector.get("input");
        JsonNode options = input.path("options");

        List<Message> messages = new ArrayList<>();
        for (JsonNode m : input.get("messages")) {
            messages.add(new Message(m.get("role").asText(), m.get("content").asText()));
        }

        CompressionOptions opts = new CompressionOptions(
                input.get("maxTokens").asInt(),
                options.path("recent_window").asInt(0),
                options.path("budget_overflow").asText("keep"),
                options.path("dropped_notice").asBoolean(true),
                parseProtection(options.path("protect_user_messages")));

        CompressionResult actual = ShenlunForge.compress(
                messages, input.path("query").asText(""), opts);
        JsonNode expected = vector.get("expected");
        String name = vector.get("name").asText();

        assertEquals(toList(expected.get("keptIndices")), actual.keptIndices(),
                name + ": keptIndices");
        assertEquals(expected.get("originalTokens").asInt(), actual.originalTokens(),
                name + ": originalTokens");
        assertEquals(expected.get("compressedTokens").asInt(), actual.compressedTokens(),
                name + ": compressedTokens");
        assertEquals(expected.get("droppedMessages").asInt(), actual.stats().droppedMessages(),
                name + ": droppedMessages");
        assertEquals(expected.get("droppedTokens").asInt(), actual.stats().droppedTokens(),
                name + ": droppedTokens");
        assertEquals(expected.get("userProtection").asBoolean(), actual.stats().userProtection(),
                name + ": userProtection");
        assertEquals(expected.get("passthrough").asBoolean(), actual.stats().passthrough(),
                name + ": passthrough");
        assertEquals(expected.get("overBudget").asBoolean(), actual.stats().overBudget(),
                name + ": overBudget");
        assertEquals(expected.get("compressedText").asText(), actual.compressedText(),
                name + ": compressedText");
    }

    private static CompressionOptions.UserProtection parseProtection(JsonNode node) {
        if (node.isMissingNode() || node.isNull()) return CompressionOptions.UserProtection.AUTO;
        if (node.isBoolean()) {
            return node.asBoolean()
                    ? CompressionOptions.UserProtection.ON
                    : CompressionOptions.UserProtection.OFF;
        }
        return "auto".equals(node.asText())
                ? CompressionOptions.UserProtection.AUTO
                : CompressionOptions.UserProtection.OFF;
    }

    private static List<Integer> toList(JsonNode array) {
        List<Integer> values = new ArrayList<>();
        for (JsonNode n : array) values.add(n.asInt());
        return values;
    }
}
