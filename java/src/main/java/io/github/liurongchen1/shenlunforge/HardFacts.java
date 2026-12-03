package io.github.liurongchen1.shenlunforge;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hard information: the parts of a conversation that cannot be paraphrased.
 *
 * <p>Used by {@code protectUserMessages = AUTO} to answer one question — does
 * the irreplaceable content sit in the user's turns or the assistant's? Mirrors
 * {@code shenlun_forge/facts.py}.
 */
final class HardFacts {

    private static final int MINIMUM_FACTS = 10;

    private static final Set<String> STOP_CONSTANTS = Set.of(
            "HTTPS", "HTTP", "TODO", "README", "JSON", "HTML", "CSS", "VPN", "SSH",
            "PPTX", "API", "URL", "APP", "MBTI", "CPU", "DNS", "SSL", "TLS", "SQL",
            "UUID", "EXAMPLES", "WARNING", "ERROR", "DEBUG", "OPTIONS", "PATCH",
            "DELETE", "POST", "HEAD", "GET", "PUT"
    );

    // UNICODE_CHARACTER_CLASS makes \b and \w Unicode-aware, matching Python's
    // default behaviour — without it "500 条" never matches because 条 is not an
    // ASCII word character.
    private static final int UNICODE = Pattern.UNICODE_CHARACTER_CLASS;

    private static final List<Pattern> PATTERNS = List.of(
            Pattern.compile("(?:[A-Za-z]:\\\\[^\\s\"'`,;，。)]+|/(?:[\\w.@%+-]+/)+[\\w.@%+-]+)", UNICODE),
            Pattern.compile("https?://[^\\s\"'）)】,、，。]+", UNICODE),
            Pattern.compile("\\b\\d{1,3}(?:\\.\\d{1,3}){3}\\b", UNICODE),
            Pattern.compile("(?::\\d{2,5}\\b)|(?:端口\\s*\\d{2,5})", UNICODE),
            Pattern.compile("[\\w.-]+\\.(?:ts|tsx|js|jsx|mjs|json|md|conf|sql|yml|yaml|env|db|py|sh|ps1|bat|html|css|png|jpg|jpeg|zip|log|txt|prisma|toml|ini|pem|key)\\b",
                    Pattern.CASE_INSENSITIVE | UNICODE),
            Pattern.compile("\\b\\d+(?:\\.\\d+)?\\s*(?:%|MB|GB|KB|TB|ms|分钟|小时|天|元|万|亿|次|条|张|页)\\b", UNICODE)
    );

    private static final Pattern CONSTANT = Pattern.compile("\\b[A-Z][A-Z0-9_]{4,}\\b");
    private static final Pattern COMMAND = Pattern.compile(
            "^\\s*(?:ssh|ssh-keygen|scp|rsync|pm2|npm|npx|yarn|pnpm|systemctl|nginx|docker|"
            + "docker-compose|psql|curl|curl\\.exe|wget|grep|rg|sed|awk|chmod|chown|sudo|cd|"
            + "ls|cat|vim|nano|kubectl|git|python3?|node|brew|apt|apt-get|yum|tar|unzip|kill|"
            + "tail|head|find|xargs|openssl|netstat|ipconfig|certbot|ufw|export|Get-[A-Za-z]+|"
            + "Set-[A-Za-z]+|New-[A-Za-z]+|Add-[A-Za-z]+|Test-[A-Za-z]+)\\b[^\\n]*",
            Pattern.MULTILINE);

    private HardFacts() {
    }

    /** Fraction of hard facts in user turns, or null when there are too few. */
    static Double userShare(List<ShenlunForge.Block> blocks) {
        Set<String> facts = new HashSet<>();
        Set<String> userFacts = new HashSet<>();
        for (ShenlunForge.Block block : blocks) {
            Set<String> found = extract(block.content);
            facts.addAll(found);
            if ("user".equals(block.role)) userFacts.addAll(found);
        }
        if (facts.size() < MINIMUM_FACTS) {
            return null;
        }
        return userFacts.size() / (double) facts.size();
    }

    private static Set<String> extract(String content) {
        Set<String> facts = new HashSet<>();
        for (Pattern p : PATTERNS) {
            Matcher m = p.matcher(content);
            while (m.find()) add(facts, m.group());
        }
        Matcher constants = CONSTANT.matcher(content);
        while (constants.find()) {
            String value = constants.group();
            if (!STOP_CONSTANTS.contains(value)) facts.add(value);
        }
        Matcher commands = COMMAND.matcher(content);
        while (commands.find()) add(facts, commands.group());
        return facts;
    }

    private static void add(Set<String> facts, String raw) {
        String value = raw.replaceAll("\\s+", " ").trim();
        if (value.length() >= 3) facts.add(value);
    }
}
