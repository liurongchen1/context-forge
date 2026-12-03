package io.github.liurongchen1.shenlunforge;

/**
 * Minimal LLM interface used by the {@code acs} strategy.
 *
 * <p>Deliberately one method: the compressor needs "send these messages, get
 * text back", and any OpenAI-compatible endpoint can provide that. Keeping the
 * interface this small is what makes the strategy testable against a stub
 * instead of a live model.
 */
public interface LlmClient {

    /**
     * @param systemPrompt instructions, or null for none
     * @param userPrompt   the content to process
     * @return the model's text response
     * @throws LlmException when the call fails; callers fall back to rules
     */
    String complete(String systemPrompt, String userPrompt) throws LlmException;

    final class LlmException extends Exception {
        public LlmException(String message) {
            super(message);
        }

        public LlmException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
