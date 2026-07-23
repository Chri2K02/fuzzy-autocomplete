package com.kearns.autocomplete;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

/**
 * The public API of the engine and the only class callers normally touch.
 *
 * <p>It ties the three data structures together:
 * <ul>
 *   <li>{@link #suggest} — prefix completion via the {@link Trie}, ranked by
 *       weight with a bounded-heap {@link TopKRanker}.</li>
 *   <li>{@link #fuzzy} — typo-tolerant lookup via {@link FuzzyMatcher}, ranked
 *       closest-first and then by weight.</li>
 * </ul>
 *
 * <p>All terms are stored and queried in lower case, so matching is
 * case-insensitive.
 */
public class Autocomplete {

    private final Trie trie = new Trie();
    private final FuzzyMatcher fuzzyMatcher = new FuzzyMatcher(trie);

    /** Add or update a term with a ranking weight (e.g. its usage frequency). */
    public void add(String term, long weight) {
        if (term == null) {
            throw new IllegalArgumentException("term must not be null");
        }
        trie.insert(term.toLowerCase(), weight);
    }

    /** Number of distinct terms indexed. */
    public int size() {
        return trie.size();
    }

    /** True if the exact term (case-insensitive) is indexed. */
    public boolean contains(String term) {
        return term != null && trie.contains(term.toLowerCase());
    }

    /**
     * Return up to {@code k} suggestions that start with {@code prefix}, ranked
     * by weight (ties broken alphabetically). A null or empty prefix ranks the
     * whole dictionary.
     *
     * @throws IllegalArgumentException if k is not positive
     */
    public List<Suggestion> suggest(String prefix, int k) {
        if (k <= 0) {
            throw new IllegalArgumentException("k must be positive");
        }
        String p = prefix == null ? "" : prefix.toLowerCase();
        return TopKRanker.topK(trie.collect(p), k);
    }

    /**
     * Return up to {@code k} terms within {@code maxEdits} edits of {@code word},
     * ranked closest-first, then by weight, then alphabetically.
     *
     * @throws IllegalArgumentException if word is null, maxEdits is negative, or k is not positive
     */
    public List<FuzzyResult> fuzzy(String word, int maxEdits, int k) {
        if (word == null) {
            throw new IllegalArgumentException("word must not be null");
        }
        if (k <= 0) {
            throw new IllegalArgumentException("k must be positive");
        }
        List<FuzzyResult> matches = fuzzyMatcher.search(word.toLowerCase(), maxEdits);
        matches.sort(Comparator.comparingInt(FuzzyResult::distance)
                .thenComparing(Comparator.comparingLong(FuzzyResult::weight).reversed())
                .thenComparing(FuzzyResult::term));
        return matches.size() > k ? List.copyOf(matches.subList(0, k)) : matches;
    }

    /**
     * Build an index from a corpus file. Each non-blank line is
     * {@code term,weight}; a line with no comma is treated as a term with
     * weight 1. Malformed weights cause the line to be skipped.
     */
    public static Autocomplete fromCorpus(Path file) throws IOException {
        Autocomplete engine = new Autocomplete();
        for (String raw : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String line = raw.strip();
            if (line.isEmpty()) {
                continue;
            }
            int comma = line.lastIndexOf(',');
            String term;
            long weight;
            if (comma < 0) {
                term = line;
                weight = 1L;
            } else {
                term = line.substring(0, comma).strip();
                try {
                    weight = Long.parseLong(line.substring(comma + 1).strip());
                } catch (NumberFormatException e) {
                    continue; // skip malformed weight
                }
            }
            if (!term.isEmpty()) {
                engine.add(term, weight);
            }
        }
        return engine;
    }
}
