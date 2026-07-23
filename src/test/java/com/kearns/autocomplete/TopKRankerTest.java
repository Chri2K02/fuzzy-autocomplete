package com.kearns.autocomplete;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class TopKRankerTest {

    private static List<String> termsOf(List<Suggestion> suggestions) {
        return suggestions.stream().map(Suggestion::term).collect(Collectors.toList());
    }

    @Test
    void keepsHighestWeightsInDescendingOrder() {
        List<Suggestion> input = List.of(
                new Suggestion("low", 10),
                new Suggestion("high", 100),
                new Suggestion("mid", 50));
        assertEquals(List.of("high", "mid"), termsOf(TopKRanker.topK(input, 2)));
    }

    @Test
    void tiesBrokenAlphabetically() {
        List<Suggestion> input = List.of(
                new Suggestion("banana", 5),
                new Suggestion("apple", 5),
                new Suggestion("cherry", 5));
        // Equal weights: alphabetical order, and the alphabetically-earliest two win.
        assertEquals(List.of("apple", "banana"), termsOf(TopKRanker.topK(input, 2)));
    }

    @Test
    void returnsFewerThanKWhenNotEnoughCandidates() {
        List<Suggestion> input = List.of(new Suggestion("only", 1));
        assertEquals(1, TopKRanker.topK(input, 5).size());
    }

    @Test
    void emptyInputReturnsEmpty() {
        assertTrue(TopKRanker.topK(List.of(), 3).isEmpty());
    }

    @Test
    void streamingOfferMatchesBatch() {
        TopKRanker ranker = new TopKRanker(2);
        ranker.offer(new Suggestion("a", 1));
        ranker.offer(new Suggestion("b", 3));
        ranker.offer(new Suggestion("c", 2));
        ranker.offer(new Suggestion("d", 5));
        assertEquals(List.of("d", "b"), termsOf(ranker.result()));
    }

    @Test
    void rejectsNonPositiveK() {
        assertThrows(IllegalArgumentException.class, () -> new TopKRanker(0));
        assertThrows(IllegalArgumentException.class, () -> new TopKRanker(-1));
    }
}
