# Security Policy

## Reporting a vulnerability

Do not open a public issue. Use GitHub's private vulnerability reporting on the
repository (Security → Report a vulnerability), or email the maintainer address
in `pyproject.toml`.

Include what you can: what you did, what happened, what you expected, and the
version (`shenlun-forge version`). A proof of concept is welcome and never
required.

**Acknowledgement within 72 hours.** If a fix is needed it will be released as a
patch version, and the report will be credited unless you ask otherwise.

## Scope

This is a text-processing library. It has no network listener, no privileged
operations, and it does not execute the content it processes. The realistic
issues are therefore narrow, and worth being precise about:

| In scope | Why |
|---|---|
| Dependency vulnerabilities with a reachable path | `pydantic`, `tiktoken`, and the optional `fastembed`, `openai`, `langchain-core`, `llama-index-core` |
| Crashes reachable from untrusted input | A malformed message list, a pathological history, a `max_tokens` value that is not what the API expects |
| Data leakage | Anything that causes conversation content to be written somewhere the caller did not ask for |
| LLM prompt injection with a security consequence | Content inside a history that changes what the compression step does to other content |

## Out of scope

- **Content of the conversations you compress.** The library processes text; it
  does not decide what is safe to process. If a model replies with something
  harmful, that is the model's behaviour, not the compressor's.
- **Anything requiring an attacker to control the calling code.** Passing a
  hostile `messages` list to your own process is not a vulnerability.
- Reports produced only by a scanner, with no reachable path described.

## A note specific to this project

The evaluation tooling under `benchmarks/` is designed to run against **real
conversation data**, usually exported from a production database. Two rules
apply to anything shared in an issue or pull request:

1. **Anonymise before sharing.** Conversation exports contain user text, file
   paths, hostnames, credentials that were pasted into a chat, and worse. The
   repository's own evaluation data is not committed for this reason; only the
   public dataset and a synthetic sample are.
2. **Connection strings and API keys never belong in a report.** If you need to
   show a database query, show the query, not the DSN.

If you have already pasted something sensitive into an issue, say so — the
thread can be edited and, in a bad case, deleted. That is a normal thing to
report and not a thing to hide.

## Supported versions

The latest published version on PyPI receives fixes. Older versions do not get
backports; the fix ships in the next patch release.
