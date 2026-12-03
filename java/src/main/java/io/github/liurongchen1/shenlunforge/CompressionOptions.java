package io.github.liurongchen1.shenlunforge;

/**
 * Compression settings, mirroring the Python {@code compress()} arguments.
 *
 * @param maxTokens            budget for the compressed output
 * @param recentWindow         trailing messages kept verbatim; 0 = adaptive default
 * @param budgetOverflow       "keep" (default) or "truncate"
 * @param droppedNotice        append the "what was left out" line
 * @param protectUserMessages  AUTO decides from where the hard information sits
 */
public record CompressionOptions(
        int maxTokens,
        int recentWindow,
        String budgetOverflow,
        boolean droppedNotice,
        UserProtection protectUserMessages) {

    public enum UserProtection { AUTO, ON, OFF }

    public CompressionOptions {
        if (maxTokens <= 0) {
            throw new IllegalArgumentException("maxTokens must be positive, got " + maxTokens);
        }
        if (!"keep".equals(budgetOverflow) && !"truncate".equals(budgetOverflow)) {
            throw new IllegalArgumentException(
                    "budgetOverflow must be 'keep' or 'truncate', got " + budgetOverflow);
        }
        if (protectUserMessages == null) {
            protectUserMessages = UserProtection.AUTO;
        }
    }

    /** Defaults matching the Python implementation. */
    public static CompressionOptions defaults(int maxTokens) {
        return new CompressionOptions(maxTokens, 0, "keep", true, UserProtection.AUTO);
    }
}
