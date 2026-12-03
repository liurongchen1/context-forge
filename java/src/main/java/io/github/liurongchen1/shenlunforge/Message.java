package io.github.liurongchen1.shenlunforge;

/**
 * One turn of a conversation.
 *
 * <p>Only {@code role} and {@code content} are part of the contract — the same
 * shape the Python implementation accepts.
 */
public record Message(String role, String content) {

    public Message {
        if (role == null || role.isBlank()) {
            role = "user";
        }
        if (content == null) {
            content = "";
        }
    }
}
