package com.kearns.autocomplete;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Keeps only the top {@code k} suggestions by weight out of an arbitrarily large
 * stream of candidates, using a bounded min-heap.
 *
 * <p>Why a heap instead of sorting everything? A prefix like "s" can match tens
 * of thousands of terms, but the UI only shows a handful. Sorting all matches is
 * O(n log n); keeping a size-k min-heap is O(n log k), and k is tiny. The heap's
 * smallest element (its head) is the weakest suggestion currently kept, so a new
 * candidate only displaces it when it is strictly better.
 *
 * <p>Ties (equal weight) are broken alphabetically so results are deterministic.
 */
public class TopKRanker {

    /**
     * Ordering where "greater" means "more deserving of a top-k slot": higher
     * weight wins, and on equal weight the alphabetically earlier term wins.
     * As a min-heap this puts the least-deserving suggestion at the head.
     */
    private static final Comparator<Suggestion> BY_RANK =
            Comparator.comparingLong(Suggestion::weight)
                    .thenComparing(Comparator.comparing(Suggestion::term).reversed());

    private final int k;
    private final PriorityQueue<Suggestion> heap;

    public TopKRanker(int k) {
        if (k <= 0) {
            throw new IllegalArgumentException("k must be positive");
        }
        this.k = k;
        this.heap = new PriorityQueue<>(BY_RANK);
    }

    /** Offer a candidate; it is retained only if it belongs in the current top k. */
    public void offer(Suggestion candidate) {
        if (heap.size() < k) {
            heap.offer(candidate);
        } else if (BY_RANK.compare(candidate, heap.peek()) > 0) {
            heap.poll();
            heap.offer(candidate);
        }
    }

    /** The retained suggestions, sorted best-first (weight desc, then term asc). */
    public List<Suggestion> result() {
        List<Suggestion> out = new ArrayList<>(heap);
        out.sort(Comparator.comparingLong(Suggestion::weight).reversed()
                .thenComparing(Suggestion::term));
        return out;
    }

    /** Convenience: rank a whole collection in one call. */
    public static List<Suggestion> topK(Collection<Suggestion> candidates, int k) {
        TopKRanker ranker = new TopKRanker(k);
        for (Suggestion candidate : candidates) {
            ranker.offer(candidate);
        }
        return ranker.result();
    }
}
