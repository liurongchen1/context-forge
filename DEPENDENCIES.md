# Dependencies and Licenses

Verified **2026-10-16** against installed package metadata
(`<name>-<version>.dist-info/METADATA`), the PyPI JSON API, and — where PyPI
declares nothing — the upstream repository's license file via the GitHub API.

## Project license

**MIT**, no additional terms. See [LICENSE](LICENSE).

## Runtime dependencies

Two, both required by `pip install shenlun-forge`:

| Package | License | Used for |
|---|---|---|
| `pydantic` ≥2.0 | **MIT** | Data models |
| `tiktoken` ≥0.5.0 | **MIT** | Token counting |

Pulled in transitively:

| Package | License | Pulled in by |
|---|---|---|
| `pydantic-core` | **MIT** | `pydantic` |
| `annotated-types` | **MIT** | `pydantic` |
| `typing-extensions` | **PSF-2.0** | `pydantic` |
| `requests` | **Apache-2.0** | `tiktoken` |
| `regex` | **Apache-2.0 AND CNRI-Python** | `tiktoken` |

`regex` carries the Python-2.0-style CNRI clause alongside Apache-2.0. Both are
permissive and OSI-approved; the combination is a consequence of the package
being derived from CPython's `re` module.

## Optional dependencies

Installed only when the corresponding extra is requested. Every one is
permissive; none is copyleft.

| Extra | Package | License | Used for |
|---|---|---|---|
| `openai` | `openai` | **Apache-2.0** | `acs` / `hcs` strategies |
| `embedding` | `fastembed` | **Apache-2.0** | Semantic retrieval |
| `langchain` | `langchain-core` | **MIT** | LangChain adapter |
| `llamaindex` | `llama-index-core` | **MIT** | LlamaIndex adapter |
| `full` | `anthropic` | **MIT** | Anthropic-compatible provider |

Notable transitive dependencies of these extras:

| Package | License | Pulled in by |
|---|---|---|
| `onnxruntime` | **MIT** | `fastembed` |
| `numpy` | **BSD-3-Clause** | `fastembed` |
| `huggingface-hub` | **Apache-2.0** | `fastembed` |

Notes on verification:

- `llama-index-core` declares no license in its PyPI metadata. Its upstream
  repository (`run-llama/llama_index`) reports **MIT** through the GitHub
  license API. If your organisation requires a declaration from the package
  index itself, treat this one as needing your own check.
- `numpy` declares **BSD-3-Clause** via its PyPI classifier rather than a
  license expression.

## Development dependencies

Not installed by users. Used to build and test the project:

| Package | License |
|---|---|
| `pytest`, `pytest-asyncio` | **MIT** |
| `build` | **MIT** |
| `twine` | **Apache-2.0** |

## Data

| Dataset | License | How it is used |
|---|---|---|
| [LongMemEval](https://huggingface.co/datasets/xiaowu0162/longmemeval-cleaned) | **MIT** | Public evaluation dataset; the conversion script is in `benchmarks/adapt_longmemeval.py`. Not redistributed in this repository. |

Conversation data used for the project's own evaluations comes from a private
production environment. It is **not** committed to this repository, not
included in the published packages, and not redistributed in any form. Only
aggregate numbers appear in the documentation, and the commands that produce
them are published so that anyone with their own data can reproduce the method.

## Compliance summary

- **No copyleft.** No GPL, LGPL or AGPL code is linked or redistributed — as a
  dependency, transitively, or vendored.
- **No license of the project restricts commercial use.** MIT grants it
  explicitly.
- **No CLA.** Contributions are accepted under the project's own license.
- **Attribution.** The project redistributes no third-party source code. Where
  third-party code is imported, its license travels with the installed
  distribution as its own metadata.

## Keeping this file honest

This file is checked when dependencies change. If you find a package whose
license is different from what is listed — especially one that is more
restrictive — open an issue. A wrong entry here is a compliance problem, not a
documentation nit.
