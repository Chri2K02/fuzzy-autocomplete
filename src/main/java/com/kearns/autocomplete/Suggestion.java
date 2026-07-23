package com.kearns.autocomplete;

/**
 * A single autocomplete suggestion: a term and its ranking weight (typically a
 * usage frequency). Higher weight means the term should rank ahead of others.
 */
public record Suggestion(String term, long weight) {

    public Suggestion {
        if (term == null) {
            throw new IllegalArgumentException("term must not be null");
        }
    }
}
