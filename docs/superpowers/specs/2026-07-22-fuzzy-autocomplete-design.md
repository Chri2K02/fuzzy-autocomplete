# fuzzy-autocomplete — Design Spec

**Date:** 2026-07-22
**Status:** Approved (brainstorming complete)

## One-liner

A Java autocomplete + fuzzy-search engine built on classic data structures: a
trie for prefix completion, a bounded min-heap for top-k ranking, and a pruned
Levenshtein trie traversal for typo tolerance. Shipped as a small Maven library
with a CLI and a benchmark harness.

## Purpose & constraints

- **Purpose:** portfolio piece demonstrating data-structures & algorithms skill
  in Java, to sit alongside the Python `pyflock` project and broaden the language
  mix on the author's GitHub profile.
- **Believability first.** The project should read as strong, clean work by a
  capable junior developer — well-structured, well-tested, clearly explained — not
  as over-engineered or copied. This drives several choices below (Maven over
  exotic build tools, a simple readable benchmark harness over JMH, `HashMap`-based
  trie nodes over an array-mapped trie).
- **Success criteria:** `mvn test` is green on a clean checkout; the CLI loads the
  bundled corpus and answers prefix + fuzzy queries; the benchmark prints real
  numbers the README can quote.

## Locked decisions

| Decision | Choice |
|---|---|
| Language / build | Java 17, Maven (single module) |
| Surface | Library + CLI + benchmark harness (no web framework) |
| Capabilities | Prefix autocomplete, top-k ranking by weight, fuzzy typo tolerance |
| Fuzzy algorithm | Bounded edit-distance (Levenshtein) DFS over the trie, with pruning |
| Ranking | Size-k min-heap (`PriorityQueue`) |
| Corpus | Bundled public-domain English word-frequency list (`term,weight` per line) |
| Testing | JUnit 5, plus brute-force cross-check for the fuzzy matcher |
| Benchmarks | Custom warmup + timed-run harness printing ns/op, throughput, build time |

## Architecture

```
   CLI (Main)  ── loads corpus, runs an interactive / one-shot query loop
       │
       ▼
   Autocomplete (facade)
     add(term, weight) · suggest(prefix, k) · fuzzy(word, maxEdits, k)
       │
   ┌───┴────────────┬─────────────────────┐
   ▼                ▼                     ▼
  Trie          TopKRanker            FuzzyMatcher
 (prefix        (min-heap keeps       (bounded Levenshtein
  storage)       best k by weight)     traversal over the Trie)
```

Four small single-purpose classes behind one facade. Each is understandable and
unit-testable in isolation.

## Project layout

```
fuzzy-autocomplete/
  pom.xml
  README.md
  LICENSE
  data/
    words.txt                      # bundled corpus: "term,weight" per line
  src/main/java/com/kearns/autocomplete/
    Autocomplete.java              # facade / public API
    Trie.java                      # trie nodes + insert / prefix-collect
    TopKRanker.java                # bounded min-heap, best k by weight
    FuzzyMatcher.java              # bounded-edit-distance traversal over the Trie
    Suggestion.java                # record: (term, weight)
    cli/Main.java                  # load corpus, interactive + one-shot query
    cli/Benchmark.java             # warmup + timed runs; prints ns/op & memory
  src/test/java/com/kearns/autocomplete/
    TrieTest.java
    TopKRankerTest.java
    FuzzyMatcherTest.java
    AutocompleteTest.java          # end-to-end through the facade
```

## Class responsibilities & data flow

- **`Trie`** — insert a term with a weight; collect all terms under a prefix.
  Nodes hold `HashMap<Character, Node>` children and a weight on terminal nodes.
  (HashMap children chosen for clarity over a fancier array-mapped trie.)
- **`TopKRanker`** — consume candidate `Suggestion`s and keep only the top *k* by
  weight using a size-*k* min-heap. Demonstrates why a heap beats sorting all
  candidates.
- **`FuzzyMatcher`** — depth-first traversal of the trie carrying one row of the
  Levenshtein DP matrix; prune any branch whose row minimum exceeds `maxEdits`.
  Returns candidates within the edit budget.
- **`Autocomplete` (facade)** — the only class the CLI touches:
  - `suggest(prefix, k)` → Trie prefix-collect → TopKRanker
  - `fuzzy(word, maxEdits, k)` → FuzzyMatcher → TopKRanker

**Example — `suggest("th", 5)`:** Trie walks to the `th` node → collects
descendant terms → TopKRanker keeps the 5 highest-weighted →
`[the, that, this, they, there]`.

## Testing

- JUnit 5 unit tests per class + end-to-end facade tests.
- Edge cases: empty prefix, no matches, prefix that is itself a complete word,
  fuzzy at edit distance 0 / 1 / 2, deterministic tie-breaking, `k` larger than
  the number of results.
- **Correctness cross-check:** `FuzzyMatcher` output is verified in tests against a
  brute-force Levenshtein scan over the entire word list, proving the pruned
  traversal returns identical results.

## Benchmarks

`cli/Benchmark.java`: load the full corpus, warm up the JIT, then time N random
prefix and fuzzy queries. Reports index build time, `ns/op`, throughput, and rough
memory footprint. The README quotes the measured numbers.

## Explicitly out of scope (YAGNI)

- Web framework / REST API (a separate Spring Boot project is planned instead).
- Inverted index / multi-word full-text search (keeps this a tight DSA piece).
- Levenshtein automaton (DFA) — the pruned trie traversal is sufficient and more
  believable.
- Persistence / on-disk index; the index is built in memory from the corpus file.
- Concurrency / thread-safety guarantees (single-threaded CLI use).
