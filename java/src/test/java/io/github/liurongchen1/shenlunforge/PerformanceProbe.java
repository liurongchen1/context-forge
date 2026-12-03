package io.github.liurongchen1.shenlunforge;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Rough timing probe, not a benchmark harness. Run with:
 * {@code mvn test -Dtest=PerformanceProbe}
 */
class PerformanceProbe {

    @Test
    void printTimings() {
        List<List<Message>> corpora = List.of(
                corpus(40, 120),
                corpus(200, 250)
        );
        for (List<Message> messages : corpora) {
            int tokens = 0;
            for (Message m : messages) tokens += TokenCounter.count(m.content());

            long[] samples = new long[7];
            int compressed = 0;
            for (int i = 0; i < samples.length; i++) {
                long start = System.nanoTime();
                CompressionResult r = ShenlunForge.compress(
                        messages, "回填进度和检查点在哪？",
                        CompressionOptions.defaults(4000));
                samples[i] = System.nanoTime() - start;
                compressed = r.compressedTokens();
            }
            Arrays.sort(samples);
            System.out.printf(
                    "messages=%d historyTokens=%d medianMs=%.1f p95Ms=%.1f outTokens=%d%n",
                    messages.size(), tokens,
                    samples[samples.length / 2] / 1_000_000.0,
                    samples[samples.length - 1] / 1_000_000.0,
                    compressed);
        }
    }

    private static List<Message> corpus(int count, int repeat) {
        List<Message> messages = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String role = i % 2 == 1 ? "user" : "assistant";
            String content = ("第 " + i + " 条历史：讨论了服务配置、部署细节和回填进度。").repeat(repeat);
            messages.add(new Message(role, content));
        }
        return messages;
    }
}
