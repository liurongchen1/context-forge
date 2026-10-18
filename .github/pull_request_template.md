## What this changes

<!-- One or two sentences. What is different after this pull request? -->

## Why

<!-- The problem, not the patch. Link an issue if there is one. -->

## Does it change behaviour?

<!-- Delete what does not apply. -->

- [ ] No — bug fix, documentation, test, or refactor with identical output
- [ ] Yes — a default changes, an output changes, or a documented promise changes

If yes, the measurement that justifies it, and the command that reproduces it:

```
# python benchmarks/qa_eval.py --set ... --strategies ...
```

If the measurement is inconclusive, say so here. An inconclusive result is a
reason to make the change opt-in, not a reason to leave it out — but the pull
request should say which it is rather than implying a result that was not
obtained.

## Checks

- [ ] `python -m pytest tests/ -q` passes (the full suite, no API key needed)
- [ ] `python scripts/check_version.py` passes
- [ ] Documentation updated if a promise changed — the README is the contract
- [ ] If a figure was added or changed, the command that produces it is included

## Notes for the reviewer

<!-- Anything that would take a reviewer longer to work out than to read. -->
