# Governance

This document describes how decisions get made today. It is deliberately
small, because the project is small — describing a committee that does not
exist would be worse than describing what actually happens.

## Current structure

ShenlunForge is maintained by its originating organisation. One maintainer
holds merge and release authority. Everyone else participates as a
contributor.

| Role | Who | Can |
|---|---|---|
| Maintainer | Project maintainer, named in `pyproject.toml` | Merge to `main`, cut releases, publish to PyPI/GitHub/Gitee, decide on design disputes |
| Contributor | Anyone | Open issues, propose changes via pull request, review pull requests |

There is no CLA and no voting body. Contributions are accepted under MIT.

## How decisions are made

**Ordinary changes** (bug fixes, documentation, new tests, refactors with no
behaviour change): decided in the pull request. Lazy consensus — if nobody
objects with a reason, it merges.

**Behaviour changes** (a default changes, an output changes, a documented
promise changes): require a measurement in the pull request. The project has a
recorded history of plausible ideas that did not survive measurement, so the
bar is evidence rather than enthusiasm. If the measurement is inconclusive, the
change is expected to say so and either wait for more data or be opt-in.

**Releases**: at the maintainer's discretion. There is no fixed cadence;
versions are cut when there is something worth cutting. Version numbers are a
single source of truth in `shenlun_forge/_version.py`, and the process is in
[RELEASING.md](RELEASING.md).

**Disagreements**: argued in the issue or pull request with evidence. If a
decision cannot be reached that way, the maintainer decides and records the
reasoning in the issue, so that it can be revisited later with the original
argument intact.

## What "governance" means for this project specifically

The unusual rule is the one about claims. Every performance figure in the
documentation must be reproducible by someone who is not us, using commands in
`benchmarks/`. Two consequences follow:

- A claim we cannot reproduce is removed from the documentation, even if it is
  flattering and even if a maintainer believes it.
- Failed experiments are documented rather than deleted. `benchmarks/README.md`
  currently records four approaches that were measured and rejected.

This is a policy, not a formality: it is the reason the project can say anything
about compression quality without asking to be taken on faith.

## Scope of maintenance

The maintainer is responsible for:

- responding to issues within 7 days and pull requests within 14 days;
- keeping CI green on the supported Python versions (3.9–3.13);
- running the pre-release evaluation before tagging (`RELEASING.md`);
- keeping the documented claims in sync with what the benchmarks show —
  including removing claims that no longer hold.

## Growing the maintainer set

The project will add maintainers when there is someone with a sustained record
of contributions who wants the role. The criteria, stated in advance so it is
not a judgement call later:

- several merged pull requests touching different parts of the project;
- at least one contribution that corrected the project's own claims, or came
  with a measurement that changed a decision;
- willingness to apply the evidence rule above to their own work.

There is no timetable. If you are interested, say so in an issue.

## Changing this document

Open a pull request. Governance changes are the one category where the
maintainer will not merge without a public comment period of at least seven
days.
