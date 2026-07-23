package com.kearns.autocomplete;

/**
 * A fuzzy-match result: a term, its ranking weight, and the edit (Levenshtein)
 * distance from the query. Distance is kept so results can be ranked
 * closest-first and shown to the user (e.g. "colour (1 edit)").
 */
public record FuzzyResult(String term, long weight, int distance) {

    public FuzzyResult {
        if (term == null) {
            throw new IllegalArgumentException("term must not be null");
        }
        if (distance < 0) {
            throw new IllegalArgumentException("distance must not be negative");
        }
    }
}
