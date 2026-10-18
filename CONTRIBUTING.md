# Contributing to ShenlunForge

Thanks for considering it. This document is short on purpose — the rules that
matter here are unusual enough that they are worth stating plainly.

## What is most useful

1. **A result that contradicts ours.** This project publishes what failed as
   well as what worked, and a reproducible counter-example is more valuable than
   a feature. Run `benchmarks/qa_eval.py` or `benchmarks/replay_curve.py` on
   your own conversations; if the README's claims do not hold on your data, that
   is a bug report about the claims.
2. **A number without a command is not a contribution.** Every figure in the
   documentation must have a command that reproduces it. If you cannot produce
   the command, say so and we will work it out together.
3. **Bug reports with a minimal reproduction.** See the issue templates.

## What we will probably decline

- Making an unmeasured path the default. "It should be better" is a hypothesis;
  `benchmarks/README.md` records several plausible ideas that measurement did
  not support.
- Anything that requires an API key for the default path to work. The
  rule-based path staying free and offline is a design constraint, not an
  accident.

## Development setup

```bash
git clone https://github.com/liurongchen1/shenlun-forge
cd shenlun-forge
python -m venv venv
./venv/bin/pip install -e ".[dev]"
```

Optional extras are only needed for the corresponding features:
`.[openai]` for the LLM strategies, `.[embedding]` for semantic retrieval
(~95MB model), `.[langchain]` / `.[llamaindex]` for the adapters.

## Before you open a pull request

```bash
./venv/bin/python -m pytest tests/ -q          # the full suite, no API key needed
./venv/bin/python scripts/check_version.py     # version has a single source
```

CI runs the same tests on Python 3.9 through 3.13. Python 3.9 is the floor, so
avoid syntax that needs 3.10+ (`match`, `X | Y` in evaluated positions).

If your change touches the compressor, the retriever or the formatter, the
behavioural tests in `tests/test_behaviour.py` are the contract — they encode
what the README promises. If a change is meant to alter one of those promises,
change the test and the README in the same pull request, and say why.

If you are claiming an improvement, bring the measurement:

```bash
python benchmarks/qa_eval.py --set <your-set.json> --strategies truncate,simple
python benchmarks/replay_regression.py --label your-label <ids>   # vs baseline
```

Note the noise floor before quoting a difference: `benchmarks/README.md`
documents that ±2 points is the re-run swing at the overall level, and that the
independent unit is the conversation, not the question.

## Commit messages

One line for what changed, then why it should be believed. The existing history
is the guide — a commit that changes a default says which measurement justifies
it, and one that does not is expected to say that no measurement was needed.

Prefixes in use: `feat:`, `fix:`, `docs:`, `test:`, `release:`, `perf:`,
`refactor:`. No issue number required.

## Pull requests

- Small and focused beats large and complete. A 20-line change with a
  measurement behind it reviews in minutes.
- Expect a review within **14 days**. If it has been longer, ping the thread —
  it is a mistake, not a decision.
- Do not bump the version or edit `CHANGELOG.md` to add a release heading; the
  maintainer does that at release time. Adding an entry under `Unreleased` is
  welcome.

## Reporting bugs

Use the issue templates. The most common cause of "it compressed badly" is a
history that should not have been compressed at all — `plan_compression()`
answers that before compression runs, and `stats["passthrough"]` tells you when
the result was returned unchanged.

## Security

Do not open a public issue for a vulnerability. See [SECURITY.md](SECURITY.md).

## License

Contributions are accepted under the MIT License, the same terms as the
project. There is no CLA.
