package io.github.liurongchen1.shenlunforge;

import java.util.List;

/**
 * What {@link ShenlunForge#compress} returns.
 *
 * @param compressedText   the text to send to the model instead of the history
 * @param keptIndices      original message indices that survived
 * @param originalTokens   token count of the full history
 * @param compressedTokens token count of {@code compressedText}
 * @param stats            counters a caller can log or assert on
 */
public record CompressionResult(
        String compressedText,
        List<Integer> keptIndices,
        int originalTokens,
        int compressedTokens,
        Stats stats) {

    /**
     * The fields the Python implementation exposes in {@code result.stats}.
     */
    public record Stats(
            int originalMessages,
            int droppedMessages,
            int droppedTokens,
            boolean passthrough,
            boolean overBudget,
            boolean recentTruncated,
            boolean userProtection,
            String strategy) {
    }

    public double compressionRatio() {
        return compressedTokens / (double) Math.max(originalTokens, 1);
    }
}
