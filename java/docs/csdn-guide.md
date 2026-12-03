# 什么时候该压缩对话历史？ShenlunForge Java 版完整上手指南

> 适用读者：正在写 Java / Spring / LangGraph4j 智能体，历史越堆越长、token 账单越来越贵的开发者。
> 本文先说**什么时候不该用**，再说怎么用——大部分压缩库的文章只讲后者，这是一个缺陷。

---

## 一、先说结论：这个库解决什么问题

一个跑了几十轮的 Agent 会话，历史可能已经十万 token。模型装不下，或者装得下但每次都按量计费。

常见做法是"只留最近 N 条"。它的问题不是不好用，而是**失效方式很隐蔽**：

> 你在第 3 轮说"端口保持 8643，不要改"。跑到第 80 轮，模型突然把端口改成了 8080。
> 因为它从来没"忘记"，是它的上下文里**根本就没有那句话**。

ShenlunForge 做的事情是：

1. 按**当前这个问题**，从整段历史里挑出相关的内容，而不是按时间；
2. 挑不进去的部分，在结果末尾**明确告诉模型"还有多少没给你"**；
3. 整个过程不需要 API key、不需要联网，纯本地计算。

一句话：**它不是把历史变短，而是按问题决定留什么。**

---

## 二、什么情况**不要**用（重要）

先排除错误使用，比介绍功能更有价值。以下四种情况，用这个库不会带来收益，甚至更糟。

### 1. 历史本来就不长

如果一段对话总共不到 2000 token，压缩省下的钱还不够你读代码的时间。库里也有保护：
历史不足 200 token 时直接原样返回（`stats.passthrough() == true`）。

### 2. 答案总在最近几轮，预算也够

这是最常见的误判。如果你的场景是"用户问刚才在干什么"，答案就在末尾，
**直接截断已经接近最优**，不需要任何算法。

我们自己的实测也证明这一点：在 131 个真实工作任务点上，规则压缩与粗糙截断是**打平**的。
这个结论写进了项目的 README，没有藏起来。

### 3. 你要的是"跨文档检索"

这个库压缩的是**对话历史**，不是文档库。如果你要在一万个 PDF 里找答案，
那是 RAG 的领域，用向量数据库，不是这个库。

### 4. 你需要语义级摘要（当前 Java 版）

Java 版 0.1.0 只实现了**规则策略**（`simple`）：关键词匹配 + 按问题挑选。
它不调用大模型，所以**不会把三段对话概括成一句话**。
需要 LLM 语义摘要的话，当前要去用 Python 版（或者等 0.2.0）。

---

## 三、什么情况**应该**用

满足下面任意两条以上，这个库通常值回票价：

| 场景特征 | 为什么有效 |
|---|---|
| 会话超过 30 轮，历史超过 2 万 token | 截断一定会丢早期内容，而你还在按量付费 |
| 用户早期定过约束（目标、路径、端口、配置） | 这些内容在结尾附近通常已经消失 |
| 问题需要回到"很早之前说过的事" | 按相关性检索能找回来，按时间留不行 |
| 你在做 Agent 而不是单轮问答 | Agent 的历史里同时有大量一次性内容和少量永久约束 |
| 你需要向别人证明"压缩没有伤害回答质量" | 这个库自带评测工具和基线，可以量化 |

### 典型场景一：编码 / 运维助手

用户在第 5 轮说"不要动 `/srv/api/billing.py`，冻结期还没结束"。
第 60 轮时你问他一个关于部署的问题——如果他改了这个文件，事故就发生了。

### 典型场景二：多轮客服

用户第 3 轮说"我对花生过敏"，第 40 轮问"推荐个餐厅"。
截断会把过敏信息丢掉，而它比任何一条最近的消息都重要。

### 典型场景三：长会话的数据分析助手

用户第 10 轮定义了指标口径（"活跃用户指 7 天内登录过的"），第 80 轮要求按这个口径出报表。
口径一旦丢失，整个回答都是错的。

---

## 四、快速开始

### 1. 加依赖

Maven：

```xml
<dependency>
  <groupId>io.github.liurongchen1</groupId>
  <artifactId>shenlun-forge</artifactId>
  <version>0.1.0</version>
</dependency>
```

Gradle：

```groovy
implementation 'io.github.liurongchen1:shenlun-forge:0.1.0'
```

只依赖两个东西：`jtokkit`（token 计数）和 `jackson`（JSON）。没有传递性的重量级依赖。

### 2. 三行代码

```java
import io.github.liurongchen1.shenlunforge.*;

List<Message> history = List.of(
        new Message("user", "目标是把监控服务的三个模块修好。"),
        new Message("assistant", "好的，我先看代码。"),
        new Message("user", "端口保持 :8643，不要改。")
        // ... 后面还有几十轮
);

CompressionResult result = ShenlunForge.compress(
        history,
        "回填进度和检查点在哪？",       // 当前问题
        CompressionOptions.defaults(4000));  // 预算 4000 token

String contextForModel = result.compressedText();
```

把 `contextForModel` 拼进你的 prompt 里就行。

### 3. 看返回值

```java
result.compressedText()     // 给模型的文本
result.originalTokens()      // 原始 token 数
result.compressedTokens()    // 压缩后 token 数
result.keptIndices()         // 保留了哪几条原始消息
result.stats().droppedMessages()   // 有多少条没放进来
```

**`keptIndices()` 很关键**：它让你能追回原文。出问题时可以精确定位"第几条被丢了"。

---

## 五、四个核心设计（为什么这样设计）

### 1. 按问题挑，而不是按时间留

每条历史消息先跟当前问题打一个相关性分数（中文用 2-gram，英文用 IDF 加权的技术词），
预算优先给相关的内容。无关消息**不会**为了"填满预算"被重新塞回去。

实测（公开数据集 LongMemEval，96 条独立历史，平均 10 万 token）：

| 做法 | 答对率 |
|---|---|
| 只留最近的内容 | 19.8% |
| 按关键词挑 | 30.2% |
| 按语义挑（Python 版的 embedding 检索） | **44.8%** |

差距是**两倍多**，而且只在"答案不在末尾"时才出现——这一点必须说清楚。

### 2. 丢了什么，告诉模型

每条压缩结果末尾会附一行：

```
【压缩说明】另有 26 条较早历史未包含在上文（约 569 tokens）。
如果这里找不到答案，请说明缺口，不要臆测。
```

为什么重要？因为模型**不知道**你给它的摘要少了东西。它会理直气壮地说
"上下文里没有相关信息"，而实际上它只是没看到。

实测（131 点 + 163 点两批真实对话，开/关对照）：当压缩后还保留 20%–50% 的历史时，
这一行带来的回答质量提升是 **10.4 和 11.6 个百分点**。

如果不需要，`droppedNotice` 可以关掉，但 `stats().droppedMessages()` 仍然会告诉你真实数字。

### 3. 用户说的话，不按相关性排序

这条是从真实故障里总结出来的。

在智能体场景里，用户的一轮发言往往不是"内容"，而是**约束**：
"目标是 X"、"不要动 Y"、"周五上线"。按相关性排序会把它丢掉，因为当前问题可能没提它。

所以默认开启 `protectUserMessages`：用户消息排在预算前面，且整条保留或整条跳过，不留半句。

**但这条规则不是普适的**——在"用户提问、助手回答"的对话里，答案在助手侧，
优先保留用户消息反而挤掉答案。所以默认是 `AUTO`：统计硬信息（路径、端口、命令、配置值）
在用户侧占多大比例，超过阈值才启用。

### 4. 预算是个上限，不是目标

`maxTokens = 4000` 的意思是"最多 4000"，不是"必须凑满 4000"。
如果只有 5 条消息相关，就只返回 5 条。

最后一条消息自己就超过预算时，默认**整条保留**（`budgetOverflow = "keep"`），
并在 `stats().overBudget()` 里如实标记。如果你按预算计费，改成 `"truncate"` 即可。

---

## 六、实战：接进 Spring

```java
@Service
public class ContextService {

    public String buildContext(List<ChatMessage> messages, String question) {
        List<Message> history = messages.stream()
                .map(m -> new Message(m.getRole(), m.getContent()))
                .toList();

        CompressionResult result = ShenlunForge.compress(
                history, question, CompressionOptions.defaults(4000));

        // 建议记日志：这两个数字能告诉你压缩有没有失控
        log.info("context compressed {} -> {} tokens, dropped {} messages",
                result.originalTokens(),
                result.compressedTokens(),
                result.stats().droppedMessages());

        return result.compressedText();
    }
}
```

### 接进 LangGraph4j

LangGraph4j 的节点就是"状态进、状态出"的函数，包一层即可：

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
                "dropped", result.stats().droppedMessages());
    }
}
```

```java
var graph = new StateGraph<>(SCHEMA)
        .addNode("compress", new CompressNode())
        .addNode("model", new ModelNode())
        .addEdge(START, "compress")
        .addEdge("compress", "model")
        .compile();
```

放在模型节点之前，其他不变。

---

## 七、参数速查

```java
new CompressionOptions(
    4000,                              // maxTokens：预算
    0,                                 // recentWindow：保留最近几条原文，0 = 自适应
    "keep",                            // budgetOverflow："keep" 或 "truncate"
    true,                              // droppedNotice：是否附缺口说明
    CompressionOptions.UserProtection.AUTO   // AUTO / ON / OFF
);
```

| 参数 | 默认 | 什么时候改 |
|---|---|---|
| `maxTokens` | 4000 | 按你目标模型的窗口和预算设 |
| `recentWindow` | 0（自适应） | 想固定"最近 10 轮"就设 10 |
| `budgetOverflow` | `"keep"` | 按 token 计费、必须卡死预算时改 `"truncate"` |
| `droppedNotice` | `true` | 不需要那行说明就设 false（统计仍会给你） |
| `protectUserMessages` | `AUTO` | 明确知道自己场景时强制 ON / OFF |

---

## 八、性能（Java 版实测）

在 Intel Mac（JDK 26，编译到 Java 17）上测的：

| 历史规模 | 耗时（中位） | 输出 |
|---|---|---|
| 40 条消息 / 13.4 万 token | **87 ms** | ~4,400 token |
| 200 条消息 / 140 万 token（合成压力测试，远超真实会话） | **816 ms** | ~8,000 token |

纯 CPU，无网络，无 API key。可以放在每次请求前。

---

## 九、这个库不做什么（诚实清单）

1. **不保证提升任务成功率。** 现有指标测的是"关键信息还在不在"，不是"任务有没有完成"。
   我们没有做过端到端任务评测，所以也不声称能提升成功率。
2. **不擅长语义改写。** Java 0.1.0 是规则策略，不会把三段话概括成一句。
3. **不适合超短对话。** 历史不足 200 token 时直接原样返回。
4. **用户消息保护会误伤一类场景。** 在问答型历史里，强制开启会让效果变差，
   所以默认是自动判断。

写这些不是自谦，是因为**一个声称"什么都能做"的库，通常什么都做不好**。

---

## 十、和 Python 版的关系

Python 版（`pip install shenlun-forge`）已经有：

- `simple`：规则策略（Java 版已对齐）
- `acs`：LLM 四阶段流水线（Java 版 0.2.0 会加）
- embedding 语义检索（Java 版暂不提供）
- 完整评测工具（`benchmarks/`，Java 用户可以直接参考方法）

两个版本的行为由**契约向量**保证一致：同一批输入，两边必须产出同样的保留集合和 token 数。
这不是口头承诺，仓库里有一份 `contract-vectors.json` 和对应的测试，任何一边改坏都会 CI 失败。

---

## 十一、最后：三行代码试试

```java
CompressionResult result = ShenlunForge.compress(
        history, question, CompressionOptions.defaults(4000));
String context = result.compressedText();
```

不需要 key，不需要配置，跑一次就知道在你的数据上值不值。

如果不是你的场景，直接不用——这也是这个库的一个设计目标：
**让别人能快速判断它对自己没用，比说服所有人用它更有价值。**

---

*项目地址：<https://github.com/liurongchen1/shenlun-forge>（Gitee 镜像：<https://gitee.com/liu-rongchen/shenlun-forge>）*
*许可证：MIT*
