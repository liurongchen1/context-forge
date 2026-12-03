#!/usr/bin/env python3
"""导出 Java 实现必须逐字段对齐的契约向量。

Python 是参考实现。Java 版跑同一批向量，只要有一个字段不同，两边的 CI 都会红。
这样"两份实现"就不是两份自由生长的代码，而是一份被另一份钉住。

    python java/tools/generate_contract_vectors.py

输出：java/src/test/resources/contract-vectors.json
"""

from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT))

from shenlun_forge import ShenlunForge
from shenlun_forge.types import count_tokens

OUT = ROOT / "java" / "src" / "test" / "resources" / "contract-vectors.json"

# 用户消息承载约束（端口、路径），助手消息承载 query 命中的技术细节。
# 只有这样，保不保护用户消息才会产生不同的保留集合。
USER_CONSTRAINT_DIALOGUE = [
    {"role": "user", "content": "目标是修好监控服务的三个模块：计费、告警和报表，这周内完成，不要拖到下周。"},
    {"role": "assistant", "content": "好的。我先读一遍这三个模块的现有代码，列一份改动清单再动手。"},
    {"role": "user", "content": "端口保持 :8643，不要改成 8080，线上防火墙只放行了 8643。"},
    {"role": "assistant", "content": "明白，8643 保持不变，我不会去动防火墙规则。"},
    {"role": "user", "content": "不要动 /srv/api/billing.py，冻结期还没结束，改动会被回滚。"},
    {"role": "assistant", "content": "收到，billing 那边我完全不碰，只读不写。"},
    {"role": "user", "content": "数据回填的进度怎么样了？昨天说跑了三分之一。"},
    {"role": "assistant", "content": "回填已经跑了 40%，检查点表在 /srv/data/checkpoint.db，重启后能接着跑。"},
    {"role": "user", "content": "监控告警发给谁？之前说过一次我忘了。"},
    {"role": "assistant", "content": "发到值班群，只有 P1 级别才打手机，别什么都往群里发。"},
    {"role": "user", "content": "测试要覆盖哪些模块？时间不够的话优先级怎么排。"},
    {"role": "assistant", "content": "优先分区边界、退款状态机和权限矩阵这三块，其他可以后面补。"},
]


def main() -> None:
    conversation = json.loads(
        (ROOT / "benchmarks" / "data" / "real_dev_conversation.json").read_text(
            encoding="utf-8"
        )
    )["conversation"]

    cases = [
        {
            "name": "small-talk-passthrough",
            "messages": [
                {"role": "user", "content": "我们用哪个数据库？"},
                {"role": "assistant", "content": "PostgreSQL，排除了 MongoDB。"},
            ],
            "query": "数据库定了吗？",
            "maxTokens": 4000,
            "options": {},
        },
        {
            "name": "chinese-short-compress",
            "messages": [
                {"role": "user", "content": f"第 {i} 条历史：讨论了服务配置和部署细节。"} for i in range(12)
            ],
            "query": "我们最后决定了什么？",
            "maxTokens": 300,
            "options": {},
        },
        {
            "name": "english-mixed",
            "messages": [
                {"role": "user" if i % 2 else "assistant",
                 "content": f"Message {i}: the deploy target is Fly.io, region sin, two machines."}
                for i in range(14)
            ],
            "query": "Where do we deploy?",
            "maxTokens": 200,
            "options": {},
        },
        {
            "name": "budget-truncate",
            "messages": [
                {"role": "user" if i % 2 else "assistant", "content": f"历史第 {i} 条 " * 30}
                for i in range(16)
            ] + [{"role": "assistant", "content": "最新一轮的完整回复内容 " * 300}],
            "query": "总结一下",
            "maxTokens": 500,
            "options": {"budget_overflow": "truncate"},
        },
        {
            "name": "budget-keep",
            "messages": [
                {"role": "user" if i % 2 else "assistant", "content": f"历史第 {i} 条 " * 30}
                for i in range(16)
            ] + [{"role": "assistant", "content": "最新一轮的完整回复内容 " * 300}],
            "query": "总结一下",
            "maxTokens": 500,
            "options": {"budget_overflow": "keep"},
        },
        {
            "name": "dropped-notice-off",
            "messages": [
                {"role": "user" if i % 2 else "assistant", "content": f"第 {i} 条历史，包含细节。" * 20}
                for i in range(20)
            ],
            "query": "总结一下这些历史",
            "maxTokens": 400,
            "options": {"dropped_notice": False},
        },
        {
            "name": "english-question-language",
            "messages": [
                {"role": "user" if i % 2 else "assistant", "content": f"Item {i}: details about the cache layer." * 12}
                for i in range(20)
            ],
            "query": "What did we decide about caching?",
            "maxTokens": 400,
            "options": {},
        },
        # 这一对必须出现不同的 keptIndices，否则等于没测保护逻辑。
        # 构造方式：用户消息放约束（端口、路径），助手消息放 query 命中的技术细节。
        {
            "name": "user-protection-off",
            "messages": USER_CONSTRAINT_DIALOGUE,
            "query": "回填进度和检查点在哪？",
            "maxTokens": 120,
            "options": {"protect_user_messages": False},
        },
        {
            "name": "user-protection-forced-on",
            "messages": USER_CONSTRAINT_DIALOGUE,
            "query": "回填进度和检查点在哪？",
            "maxTokens": 120,
            "options": {"protect_user_messages": True},
        },
        {
            "name": "recent-window-explicit",
            "messages": [
                {"role": "user" if i % 2 else "assistant", "content": f"第 {i} 条历史内容，用于测试最近窗口。" * 15}
                for i in range(24)
            ],
            "query": "我们讨论了什么？",
            "maxTokens": 600,
            "options": {"recent_window": 4},
        },
    ]

    vectors = []
    for case in cases:
        forge = ShenlunForge.create()
        result = forge.compress_sync(
            messages=case["messages"],
            current_query=case["query"],
            max_tokens=case["maxTokens"],
            **case["options"],
        )
        kept = sorted({i for block in result.blocks for i in block.original_indices})
        vectors.append({
            "name": case["name"],
            "input": case,
            "expected": {
                "keptIndices": kept,
                "originalTokens": result.original_tokens,
                "compressedTokens": result.compressed_tokens,
                "compressionRatio": round(result.compression_ratio, 6),
                "droppedMessages": result.stats["dropped_messages"],
                "droppedTokens": result.stats["dropped_tokens"],
                "userProtection": result.stats["user_protection"],
                "passthrough": result.stats["passthrough"],
                "overBudget": result.stats["over_budget"],
                "recentTruncated": result.stats["recent_truncated"],
                "compressedText": result.compressed_text,
            },
        })

    payload = {
        "generator": "shenlun_forge (Python reference implementation)",
        "pythonVersion": sys.version.split()[0],
        "countTokensSample": count_tokens("测试 token counting 12345"),
        "vectors": vectors,
    }
    OUT.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")

    print(f"wrote {OUT.relative_to(ROOT)}: {len(vectors)} vectors")
    for vector in vectors:
        e = vector["expected"]
        print(
            f"  {vector['name']:<26} kept={len(e['keptIndices']):>2} "
            f"tokens={e['compressedTokens']:>4} dropped={e['droppedMessages']:>2} "
            f"protect={e['userProtection']!s:<5} passthrough={e['passthrough']}"
        )


if __name__ == "__main__":
    main()
