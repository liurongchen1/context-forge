package io.github.liurongchen1.shenlunforge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * The Java and Python implementations must count tokens identically — otherwise
 * the same budget produces different output and the contract vectors are
 * meaningless.
 */
class TokenCounterTest {

    @Test
    void matchesPythonOnMixedText() {
        assertEquals(6, TokenCounter.count("测试 token counting 12345"));
        assertEquals(2, TokenCounter.count("hello world"));
        assertEquals(6, TokenCounter.count("你好，世界"));
        assertEquals(16, TokenCounter.count("第 1 条历史：讨论了服务配置。"));
    }

    @Test
    void emptyTextIsZero() {
        assertEquals(0, TokenCounter.count(""));
        assertEquals(0, TokenCounter.count(null));
    }
}
