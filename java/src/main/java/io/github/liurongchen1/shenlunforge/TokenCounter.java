package io.github.liurongchen1.shenlunforge;

import com.knuddels.jtokkit.Encodings;
import com.knuddels.jtokkit.api.Encoding;
import com.knuddels.jtokkit.api.EncodingRegistry;
import com.knuddels.jtokkit.api.ModelType;
import com.knuddels.jtokkit.api.IntArrayList;

/**
 * Token counting, using {@code cl100k_base} — the same encoding the Python
 * implementation uses.
 *
 * <p>Two implementations that count tokens differently cannot produce the same
 * compressed text for the same budget, so this has to match exactly, not
 * approximately.
 */
public final class TokenCounter {

    private static final Encoding ENCODING;

    static {
        EncodingRegistry registry = Encodings.newDefaultEncodingRegistry();
        ENCODING = registry.getEncodingForModel(ModelType.GPT_4);
    }

    private TokenCounter() {
    }

    public static int count(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        return ENCODING.countTokens(text);
    }

    /**
     * Truncate at token boundaries, the way the Python implementation does.
     *
     * <p>Character-level slicing produces different text and can cut a
     * multi-byte sequence; slicing the encoded tokens does not.
     */
    public static String truncateToTokens(String text, int targetTokens) {
        IntArrayList tokens = ENCODING.encode(text);
        if (tokens.size() <= targetTokens) {
            return text;
        }
        IntArrayList cut = new IntArrayList();
        for (int i = 0; i < targetTokens; i++) {
            cut.add(tokens.get(i));
        }
        return ENCODING.decode(cut) + "...";
    }
}
