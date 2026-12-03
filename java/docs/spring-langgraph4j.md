# Using ShenlunForge from Spring and LangGraph4j

There is no Spring Boot starter and no LangGraph4j adapter. Publishing to Maven
Central makes the library **available** to any JVM project; wiring it in is a
few lines in your own code, shown below.

## Plain Spring service

```java
@Service
public class ContextService {

    public List<Message> prepare(List<Message> history, String question) {
        CompressionResult result = ShenlunForge.compress(
                history,
                question,
                CompressionOptions.defaults(4000));
        return List.of(new Message("system", result.compressedText()));
    }
}
```

The rule-based path needs no API key and no network, so it can run inside any
request handler. Measured cost: ~40 ms for a 100k-token history.

## LangGraph4j node

LangGraph4j nodes are functions from state to state. A compression node is a
thin wrapper — it reads the history from state and writes the compressed text
back:

```java
public class CompressNode implements NodeAction {

    @Override
    public Map<String, Object> apply(Map<String, Object> state) {
        @SuppressWarnings("unchecked")
        List<Message> history = (List<Message>) state.get("history");
        String question = (String) state.get("question");

        CompressionResult result = ShenlunForge.compress(
                history, question, CompressionOptions.defaults(4000));

        return Map.of(
                "context", result.compressedText(),
                "droppedMessages", result.stats().droppedMessages());
    }
}
```

Register it before the model node:

```java
var graph = new StateGraph<>(AGENT_SCHEMA)
        .addNode("compress", new CompressNode())
        .addNode("model", new ModelNode())
        .addEdge("compress", "model")
        .addEdge(START, "compress")
        .compile();
```

Because the compressor returns plain text, it fits any framework whose node
interface is a function over state — Spring AI, LangGraph4j, or a hand-rolled
loop.

## What you would still write

| Piece | Who writes it | Why |
|---|---|---|
| Call `ShenlunForge.compress` | you | three lines, above |
| Map your framework's message type to `Message` | you | one small adapter |
| Decide the budget | you | `plan_compression` equivalent is Python-only today |

A Spring Boot starter that auto-configures the compressor and exposes an
`Advisor` is a reasonable 0.3.0 feature. It is not in 0.1.0 because the
framework integrations should follow a published, stable core rather than
precede it.
