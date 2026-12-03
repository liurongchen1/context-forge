package io.github.liurongchen1.shenlunforge;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Task-driven context compression, ported from the Python reference
 * implementation.
 *
 * <p>The two implementations are held together by
 * {@code src/test/resources/contract-vectors.json}: the same input must produce
 * the same kept indices, token counts and text. Any divergence fails both
 * projects' CI.
 */
public final class ShenlunForge {

    // ── Guard rails, identical to the Python constants ────────────────────
    static final int MIN_TOKENS_TO_COMPRESS = 200;
    static final double MIN_COMPRESSION_GAIN = 0.05;
    static final double RECENT_BUDGET_SHARE = 0.4;
    static final int DROPPED_NOTICE_RESERVE_TOKENS = 80;
    static final double QUERY_MATCH_BONUS = 0.5;
    static final double USER_MESSAGE_BONUS = 0.35;
    static final double AUTO_USER_PROTECTION_SHARE = 0.30;

    private static final Pattern ZH_SEGMENT = Pattern.compile("[\\u4e00-\\u9fff]+");
    private static final Pattern EN_TERM = Pattern.compile("\\b[a-zA-Z][a-zA-Z0-9_]{2,}\\b");
    private static final Pattern LIST_LINE = Pattern.compile("^[\\s]*[-*•]\\s", Pattern.MULTILINE);

    private static final Set<String> TECH_STOP_WORDS = Set.of(
            "the", "and", "for", "not", "with", "this", "that", "from", "are", "was",
            "has", "have", "can", "but", "all", "you", "your", "will", "would", "could",
            "should", "may", "might", "must", "shall", "each", "which", "their", "there",
            "these", "those", "some", "any", "more", "other", "into", "about", "after",
            "before", "between", "through", "during", "above", "below", "until", "while",
            "also", "very", "just", "only", "then", "than", "when", "what", "where",
            "how", "why", "who", "does", "done", "using", "used", "use", "based",
            "need", "needs", "want", "like", "well", "sure", "ok", "yes", "no",
            "here", "now", "got", "get", "gets", "let", "say", "said", "tell",
            "come", "take", "make", "know", "think", "see", "look", "find", "give",
            "going", "been", "being", "did", "such", "both", "same",
            "most", "much", "many", "few", "every", "another", "over", "down", "up",
            "off", "out", "back", "still", "already", "always", "never", "often",
            "really", "quite", "rather", "even", "though", "whether", "either",
            "per", "via", "etc", "vs", "ie", "eg", "aka"
    );

    private static final List<String> IMPORTANT_SIGNALS = List.of(
            "but", "however", "therefore", "thus", "consequently",
            "in conclusion", "importantly", "notably", "关键", "但是", "然而",
            "所以", "因此", "总之", "重要的是", "需要注意"
    );

    private static final Map<String, Double> ROLE_WEIGHTS = Map.of(
            "user", 0.8, "assistant", 0.6, "system", 0.3, "tool", 0.9
    );

    private ShenlunForge() {
    }

    public static CompressionResult compress(
            List<Message> messages, String query, CompressionOptions options) {
        List<Block> blocks = parse(messages);
        int originalTokens = blocks.stream().mapToInt(b -> b.tokens).sum();
        boolean protect = resolveUserProtection(blocks, options.protectUserMessages());

        int recentWindow = options.recentWindow() > 0
                ? options.recentWindow()
                : Math.max(3, blocks.size() / 8);
        int keep = Math.min(recentWindow, blocks.size());
        int recentBudget = (int) (options.maxTokens() * RECENT_BUDGET_SHARE);
        while (keep > 1 && sumTokens(blocks.subList(blocks.size() - keep, blocks.size())) > recentBudget) {
            keep--;
        }
        List<Block> early = blocks.subList(0, Math.max(0, blocks.size() - keep));
        List<Block> recent = blocks.subList(Math.max(0, blocks.size() - keep), blocks.size());

        int recentTokens = sumTokens(recent);
        int reserve = options.droppedNotice() ? DROPPED_NOTICE_RESERVE_TOKENS : 0;
        int budget = Math.max(options.maxTokens() - recentTokens - reserve, options.maxTokens() / 4);

        List<Block> unique = dedupe(early);
        score(unique, query, protect);
        unique.sort(Comparator.comparingDouble((Block b) -> b.score).reversed());

        List<Block> earlyResult = new ArrayList<>();
        int used = 0;
        used = takeMatched(unique, budget, used, earlyResult);
        if (used == 0) {
            used = takeOther(unique, budget, used, earlyResult);
        }
        earlyResult.sort(Comparator.comparingInt(b -> b.index));

        StringBuilder text = new StringBuilder();
        for (int i = 0; i < earlyResult.size(); i++) {
            if (i > 0) text.append('\n');
            text.append(earlyResult.get(i).content);
        }
        String compressedText = text.toString();

        boolean recentTruncated = false;
        List<Block> result = new ArrayList<>(earlyResult);
        if (!recent.isEmpty()) {
            // Python's simple strategy tracks the *budget* consumed, not the token
            // count of the rendered text: a truncated block is charged its full
            // slice. Using the text count here shifts the cut point.
            int remaining = options.maxTokens() - reserve - used;
            RecentRendered rendered = renderRecent(recent, remaining, options.budgetOverflow());
            if (!rendered.text().isEmpty()) {
                compressedText = compressedText.isEmpty()
                        ? rendered.text()
                        : compressedText + "\n" + rendered.text();
            }
            recentTruncated = rendered.truncated();
            result.addAll(recent);
        }
        int compressedTokens = TokenCounter.count(compressedText);

        boolean passthrough = originalTokens == 0
                || originalTokens < MIN_TOKENS_TO_COMPRESS
                || originalTokens <= options.maxTokens()
                || used >= originalTokens * (1 - MIN_COMPRESSION_GAIN);

        List<Integer> keptIndices;
        if (passthrough) {
            compressedText = joinAll(blocks);
            compressedTokens = originalTokens;
            keptIndices = new ArrayList<>();
            for (Block b : blocks) keptIndices.add(b.index);
            result = new ArrayList<>(blocks);
        } else {
            Set<Integer> kept = new java.util.TreeSet<>();
            for (Block b : result) kept.add(b.index);
            keptIndices = new ArrayList<>(kept);

            if (options.droppedNotice()) {
                List<Block> dropped = new ArrayList<>();
                for (Block b : blocks) if (!kept.contains(b.index)) dropped.add(b);
                if (!dropped.isEmpty()) {
                    int droppedTokens = sumTokens(dropped);
                    String notice = isMostlyChinese(query)
                            ? "\n\n【压缩说明】另有 " + dropped.size() + " 条较早历史未包含在上文（约 "
                              + String.format("%,d", droppedTokens) + " tokens）。如果这里找不到答案，请说明缺口，不要臆测。"
                            : "\n\n[compression note] " + dropped.size() + " earlier messages (~"
                              + String.format("%,d", droppedTokens) + " tokens) are not included above. "
                              + "If the answer is not here, say what is missing rather than guessing.";
                    compressedText = compressedText + notice;
                    compressedTokens = TokenCounter.count(compressedText);
                }
            }
        }

        Set<Integer> keptSet = new HashSet<>(keptIndices);
        int droppedMessages = blocks.size() - keptSet.size();
        int droppedTokens = 0;
        for (Block b : blocks) if (!keptSet.contains(b.index)) droppedTokens += b.tokens;

        CompressionResult.Stats stats = new CompressionResult.Stats(
                messages.size(),
                droppedMessages,
                droppedTokens,
                passthrough,
                !passthrough && compressedTokens > options.maxTokens() * 1.02,
                recentTruncated,
                protect,
                "simple"
        );
        return new CompressionResult(compressedText, keptIndices, originalTokens, compressedTokens, stats);
    }

    // ── Internals ─────────────────────────────────────────────────────────

    static final class Block {
        final String role;
        final String content;
        final int index;
        final int tokens;
        double score;
        boolean matchesQuery;

        Block(Message message, int index) {
            this.role = message.role();
            this.content = message.content();
            this.index = index;
            this.tokens = TokenCounter.count(message.content());
        }
    }

    private static List<Block> parse(List<Message> messages) {
        List<Block> blocks = new ArrayList<>(messages.size());
        for (int i = 0; i < messages.size(); i++) {
            blocks.add(new Block(messages.get(i), i));
        }
        return blocks;
    }

    private static int sumTokens(List<Block> blocks) {
        int total = 0;
        for (Block b : blocks) total += b.tokens;
        return total;
    }

    private static String joinAll(List<Block> blocks) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < blocks.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(blocks.get(i).content);
        }
        return sb.toString();
    }

    private static List<Block> dedupe(List<Block> blocks) {
        Set<String> seen = new HashSet<>();
        List<Block> unique = new ArrayList<>();
        for (Block b : blocks) {
            String key = b.content.substring(0, Math.min(200, b.content.length()));
            if (seen.add(key)) unique.add(b);
        }
        return unique;
    }

    private static boolean resolveUserProtection(
            List<Block> blocks, CompressionOptions.UserProtection setting) {
        if (setting == CompressionOptions.UserProtection.ON) return true;
        if (setting == CompressionOptions.UserProtection.OFF) return false;
        Double share = userFactShare(blocks);
        return share != null && share >= AUTO_USER_PROTECTION_SHARE;
    }

    private static int takeMatched(List<Block> sorted, int budget, int used, List<Block> out) {
        for (Block b : sorted) {
            if (!b.matchesQuery) continue;
            if (used + b.tokens <= budget) {
                out.add(b);
                used += b.tokens;
            } else {
                int remaining = budget - used;
                if (remaining > 20) {
                    out.add(new Block(new Message(b.role, truncate(b.content, remaining)), b.index));
                    used = budget;
                }
                break;
            }
        }
        return used;
    }

    private static int takeOther(List<Block> sorted, int budget, int used, List<Block> out) {
        for (Block b : sorted) {
            if (used + b.tokens <= budget) {
                out.add(b);
                used += b.tokens;
            } else {
                break;
            }
        }
        return used;
    }

    private static String truncate(String text, int targetTokens) {
        return TokenCounter.truncateToTokens(text, targetTokens);
    }

    private record RecentRendered(String text, boolean truncated) {
    }

    private static RecentRendered renderRecent(List<Block> recent, int remaining, String policy) {
        if (recent.isEmpty()) return new RecentRendered("", false);
        if (!"truncate".equals(policy)) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < recent.size(); i++) {
                if (i > 0) sb.append('\n');
                sb.append(recent.get(i).content);
            }
            return new RecentRendered(sb.toString(), false);
        }

        int used = 0;
        List<String> kept = new ArrayList<>();
        boolean truncated = false;
        for (Block block : recent) {
            if (used + block.tokens <= remaining) {
                kept.add(block.content);
                used += block.tokens;
                continue;
            }
            int left = remaining - used;
            if (left > 20) {
                kept.add(truncate(block.content, left));
                truncated = true;
            } else {
                truncated = true;
            }
            break;
        }
        if (kept.isEmpty()) return new RecentRendered("", truncated);
        return new RecentRendered(String.join("\n", kept), truncated);
    }

    private static boolean isMostlyChinese(String text) {
        if (text == null || text.isEmpty()) return false;
        int chinese = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\u4e00' && c <= '\u9fff') chinese++;
        }
        return chinese >= Math.max(1, text.length() * 0.15);
    }

    // Placeholders filled in by the scoring implementation below.
    private static void score(List<Block> blocks, String query, boolean protectUser) {
        Scorer scorer = new Scorer(blocks, query);
        for (Block b : blocks) {
            b.score = scorer.score(b);
            b.matchesQuery = scorer.matchesQuery(b);
            if (b.matchesQuery) {
                b.score += QUERY_MATCH_BONUS;
            }
            if (protectUser && "user".equals(b.role)) {
                b.score += USER_MESSAGE_BONUS;
            }
        }
    }

    /** Test hook: score without compressing. */
    static List<String> debugScores(List<Message> messages, String query, boolean protectUser) {
        List<Block> blocks = parse(messages);
        score(blocks, query, protectUser);
        blocks.sort(Comparator.comparingDouble((Block b) -> b.score).reversed());
        List<String> lines = new ArrayList<>();
        for (Block b : blocks) {
            lines.add(String.format(
                    Locale.ROOT, "idx=%2d role=%-9s score=%.5f match=%s",
                    b.index, b.role, b.score, b.matchesQuery));
        }
        return lines;
    }

    private static Double userFactShare(List<Block> blocks) {
        return HardFacts.userShare(blocks);
    }

    static final class Scorer {
        private final Set<String> queryZh;
        private final Set<String> enQueryTerms;
        private final Map<String, Double> idf;
        private final Set<String> sharedTerms;
        private final Set<String> bridgeTerms;
        private final int total;

        Scorer(List<Block> blocks, String query) {
            this.total = Math.max(blocks.size(), 1);
            this.queryZh = zhBigrams(query);
            this.enQueryTerms = enTerms(query);

            Map<String, Integer> freq = new HashMap<>();
            List<Set<String>> perBlock = new ArrayList<>();
            for (Block b : blocks) {
                Set<String> terms = enTerms(b.content);
                perBlock.add(terms);
                for (String t : terms) freq.merge(t, 1, Integer::sum);
            }
            this.idf = new HashMap<>();
            for (Map.Entry<String, Integer> e : freq.entrySet()) {
                idf.put(e.getKey(), Math.log((total + 1.0) / (e.getValue() + 1.0)) + 1.0);
            }
            this.sharedTerms = new HashSet<>();
            for (Map.Entry<String, Integer> e : freq.entrySet()) {
                if (e.getValue() >= 2) sharedTerms.add(e.getKey());
            }

            Map<String, Integer> candidates = new LinkedHashMap<>();
            if (!queryZh.isEmpty()) {
                for (int i = 0; i < blocks.size(); i++) {
                    Set<String> blockZh = zhBigrams(blocks.get(i).content);
                    Set<String> inter = new HashSet<>(queryZh);
                    inter.retainAll(blockZh);
                    if (inter.size() >= 2) {
                        for (String t : perBlock.get(i)) {
                            if (!enQueryTerms.contains(t)) candidates.merge(t, inter.size(), Integer::sum);
                        }
                    }
                }
            }
            this.bridgeTerms = candidates.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                    .limit(15)
                    .map(Map.Entry::getKey)
                    .collect(java.util.stream.Collectors.toSet());
        }

        double score(Block block) {
            double score = 0;
            String lower = block.content.toLowerCase(Locale.ROOT);

            Set<String> blockZh = zhBigrams(block.content);
            if (!queryZh.isEmpty()) {
                Set<String> inter = new HashSet<>(queryZh);
                inter.retainAll(blockZh);
                score += (inter.size() / (double) queryZh.size()) * 0.40;
            }

            Set<String> blockEn = enTerms(block.content);
            Set<String> matchedEn = new HashSet<>(blockEn);
            matchedEn.retainAll(enQueryTerms);
            if (!matchedEn.isEmpty()) {
                double idfScore = 0;
                for (String t : matchedEn) idfScore += idf.getOrDefault(t, 1.0);
                score += Math.min(idfScore * 0.10, 0.25);
            }

            Set<String> matchedBridge = new HashSet<>(blockEn);
            matchedBridge.retainAll(bridgeTerms);
            if (!matchedBridge.isEmpty()) {
                double bridgeScore = 0;
                for (String t : matchedBridge) bridgeScore += idf.getOrDefault(t, 1.0);
                score += Math.min(bridgeScore * 0.05, 0.15);
            }

            Set<String> sharedIn = new HashSet<>(blockEn);
            sharedIn.retainAll(sharedTerms);
            if (!sharedIn.isEmpty()) {
                double sharedScore = 0;
                for (String t : sharedIn) sharedScore += idf.getOrDefault(t, 1.0);
                score += Math.min(sharedScore * 0.02, 0.10);
            }

            score += ((block.index + 1) / (double) total) * 0.05;
            score += ROLE_WEIGHTS.getOrDefault(block.role, 0.4) * 0.03;

            int signals = 0;
            for (String s : IMPORTANT_SIGNALS) if (lower.contains(s)) signals++;
            score += Math.min(signals * 0.02, 0.05);

            String content = block.content.trim();
            if (!content.isEmpty()) {
                if (content.contains("```") || content.contains("def ")) score += 0.03;
                if (content.contains("|") && content.contains("---")) score += 0.02;
                if (LIST_LINE.matcher(content).find()) score += 0.02;
            }
            return score;
        }

        boolean matchesQuery(Block block) {
            Set<String> blockZh = zhBigrams(block.content);
            Set<String> inter = new HashSet<>(queryZh);
            inter.retainAll(blockZh);
            if (!inter.isEmpty()) {
                return true;
            }
            Set<String> blockEn = enTerms(block.content);
            Set<String> enInter = new HashSet<>(enQueryTerms);
            enInter.retainAll(blockEn);
            return !enInter.isEmpty();
        }
    }

    private static Set<String> zhBigrams(String text) {
        Set<String> result = new HashSet<>();
        Matcher m = ZH_SEGMENT.matcher(text.toLowerCase(Locale.ROOT));
        while (m.find()) {
            String seg = m.group();
            for (int i = 0; i + 1 < seg.length(); i++) {
                result.add(seg.substring(i, i + 2));
            }
        }
        return result;
    }

    private static Set<String> enTerms(String text) {
        Set<String> result = new HashSet<>();
        Matcher m = EN_TERM.matcher(text);
        while (m.find()) {
            String term = m.group().toLowerCase(Locale.ROOT);
            if (!TECH_STOP_WORDS.contains(term)) result.add(term);
        }
        return result;
    }
}
