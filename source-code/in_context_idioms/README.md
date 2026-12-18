# In Context: Clojure 1.13 & Information-Oriented Idioms — Example for "Practical Artificial Intelligence Programming With Clojure"

> **Attribution:** Inspired by Rich Hickey's Clojure/Conj 2026 keynote, *In Context*.

This example project demonstrates nine information-oriented Clojure idioms applied to practical AI, LLM, and RAG workflows—completely offline and with zero external dependencies beyond Clojure itself.

## What Is Demonstrated

### Clojure 1.13 Map Destructuring Directives & `selector`

1. **Fail Fast on Missing Keys (`:keys!`, `:strs!`, `&`)** — Validate required keys in LLM request maps and string-keyed JSON responses at function boundaries without manual `assert` checks.
2. **Collect Missing Requirements (`:missing`)** — Gather absent required keys (including nested keys) into a map instead of throwing so an agent can ask an LLM to retry a tool call.
3. **Prune Maps (`:select`) and Apply Deep Defaults (`:all`)** — Strip internal metadata before calling a strict REST API (`:select`), or fill in defaults across nested configs while preserving caller-supplied keys (`:all`).
4. **Preserve Unknown Fields (`:excess`)** — Separate known fields from provider-specific metadata in LLM responses without rejecting extra keys.
5. **Reusable Shapers (`clojure.core/selector`)** — Compile a map destructuring form into a first-class function for `map`, `filter`, or transducer pipelines.

### Idiomatic Information-Oriented Clojure (Current & 1.13+ Releases)

6. **Namespaced Keywords & Destructuring** — Combine facts from multiple contexts (`:doc/*`, `:search/*`, `:llm/*`) in one flat map without key collisions.
7. **Open Polymorphism (`defmulti` and `derive`)** — Dispatch LLM calls across an extensible provider hierarchy (`:provider/local`, `:provider/cloud`).
8. **Context-Independent Pipelines (Transducers)** — Reuse one chunk-cleaning transducer across `into`, `transduce`, and `eduction`.
9. **Concise Extraction & Map Transforms (`juxt` and `reduce-kv`)** — Rank search hits by multiple keys with `juxt` and strip `nil` values from parameter maps with `reduce-kv`.

## Prerequisites

| Tool | Version |
|------|---------|
| Java | 17+ (required by Clojure 1.13) |
| [Clojure CLI](https://clojure.org/guides/install_clojure) | 1.11+ |
| [Leiningen](https://leiningen.org) (optional) | 2.9+ |

This project pins `org.clojure/clojure` to `1.13.0-alpha12` in both `deps.edn` and `project.clj` so all nine sections run out of the box.

## Run

Run the interactive demonstration with the Clojure CLI:

    clojure -M:run

Or with Leiningen:

    lein run

## Test

Run the offline unit test suite with the Clojure CLI:

    clojure -M ../run_tests.clj

Or with Leiningen:

    lein test

## Architecture

![Generated image](architecture.png)

## Book and License

Book URI: https://leanpub.com/clojureai — you can read the book for free online at https://leanpub.com/clojureai/read

Copyright © 2021-2026 Mark Watson. All rights reserved.

This program and the accompanying materials are made available under the
terms of the Eclipse Public License 2.0 which is available at
http://www.eclipse.org/legal/epl-2.0.
