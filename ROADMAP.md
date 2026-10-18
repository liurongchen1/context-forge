# Roadmap

What is planned, what is not, and what has already been ruled out. The "not
doing" section is the useful one — it is cheaper to read a decision than to
rediscover it.

Maintained together with the measurements in [benchmarks/README.md](benchmarks/README.md).
An item moves when a measurement moves it, not on a schedule.

## Committed

### Plugin interface, formally specified
`register_strategy()` works and is tested, but the contract it implies —
what a strategy receives, what it must return, what the framework guarantees
around it — is documented only by example. Writing it down is a prerequisite
for anyone building a retriever or formatter that is not ours.

### English documentation parity
`docs/tutorial.md` is Chinese-only and `docs/faq.md` is English-only. Both are
referenced from the README of the other language.

### 1.0
When the two items above land and the API has been stable across one release
cycle without a behaviour change. Not before: a 1.0 that moves defaults again
the following month means nothing.

## Planned

### End-to-end task evaluation
Every current metric measures **context fidelity** — whether the information a
model needs is still present. None measures whether the task got completed. The
project has been careful to say so (see "What these numbers do not say" in
`benchmarks/README.md`), which is honest but not satisfying.

What it would take: a task suite where success is externally checkable, run
end to end with and without compression. This is expensive and slow, which is
why it has not happened yet.

### Observability for operators
Today `stats` tells you what a single compression dropped. An operator running
this in production wants the aggregate: how much is being dropped across
requests, which conversations are affected, and whether answer quality moved
when a threshold changed. The replay tooling in `benchmarks/` is the prototype;
turning it into something you can run continuously is the work.

### Integrations
LangChain and LlamaIndex adapters exist. Further framework integrations are
welcome as contributions rather than roadmap items — the maintainers will
maintain what they build, not what they merely merge.

## Not doing

Each of these was measured and rejected. The measurement is in
`benchmarks/README.md`; re-opening one requires new evidence, not a new
argument.

### Automatic routing between retrieval strategies
Two candidate signals were tested against 67 real conversations. Both
correlated with "truncation would have won" at around −0.05 to −0.09, and
routing on them scored *worse* than always truncating. The value of retrieval
is a function of how far the answer sits from the end of the history, which is
not a property of the query. There is no signal to find — this is settled, not
pending better tuning.

### Claiming a task-success improvement
The project does not and will not claim that compression improves task
outcomes, because that has not been measured. Once the end-to-end evaluation
above exists, this changes — the claim follows the measurement, not the other
way around.

### A hosted gateway that requires an API key
A paid hosted compression service would make the default path require
credentials, which breaks reproducible evaluation by third parties and makes
the local-first, offline-capable rule-based path impossible to keep honest.
Commercial offerings can exist alongside the library; they cannot be the way
the library works.

### `hcs` as a recommended strategy
Six evaluations across two datasets and two content types produced no
significant win (best case: 45.9% vs 46.0%, p=1.00) while costing an extra LLM
call per compression. It remains in the code for anyone who wants it and is no
longer recommended or reached by the automatic strategy selection.

## Recently completed

- **0.5.0** — user turns protected from compression, decided per conversation by
  where the hard information sits; `shenlun_forge.facts`; replay curve and
  regression tooling with a recorded baseline.
- **0.4.0** — the summary states what it left out; `shenlun-forge demo`.
- **0.3.x** — evaluation tooling, published claims reduced to what the
  measurements support.

## How to influence this

Open an issue. Measured counter-examples to anything above move fastest — see
[CONTRIBUTING.md](CONTRIBUTING.md).
