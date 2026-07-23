package com.kearns.autocomplete;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Finds stored terms within a bounded Levenshtein (edit) distance of a query,
 * by walking the {@link Trie} while incrementally computing the edit-distance
 * dynamic-programming matrix.
 *
 * <p>The classic edit-distance algorithm fills an (m+1)&times;(n+1) table one row
 * per character of one string. Here the "rows" are shared down the trie: every
 * node reuses its parent's row to compute its own, so a whole shared prefix is
 * scored once instead of once per word. Crucially, if the minimum value in a
 * node's row already exceeds the edit budget, no descendant can come back under
 * budget, so that entire branch is pruned. That pruning is what makes fuzzy
 * lookups fast over a large dictionary.
 */
public class FuzzyMatcher {

    private final Trie trie;

    public FuzzyMatcher(Trie trie) {
        if (trie == null) {
            throw new IllegalArgumentException("trie must not be null");
        }
        this.trie = trie;
    }

    /**
     * Return every stored term whose edit distance from {@code query} is at most
     * {@code maxEdits}. Results are unranked; the caller decides ordering.
     *
     * @throws IllegalArgumentException if query is null or maxEdits is negative
     */
    public List<FuzzyResult> search(String query, int maxEdits) {
        if (query == null) {
            throw new IllegalArgumentException("query must not be null");
        }
        if (maxEdits < 0) {
            throw new IllegalArgumentException("maxEdits must not be negative");
        }

        List<FuzzyResult> results = new ArrayList<>();
        int n = query.length();

        // Row 0 of the DP matrix: transforming the empty prefix into query's
        // first i characters costs i deletions.
        int[] firstRow = new int[n + 1];
        for (int i = 0; i <= n; i++) {
            firstRow[i] = i;
        }

        StringBuilder path = new StringBuilder();
        for (Map.Entry<Character, Trie.Node> entry : trie.root().children.entrySet()) {
            visit(entry.getValue(), entry.getKey(), query, firstRow, maxEdits, path, results);
        }
        return results;
    }

    private void visit(Trie.Node node, char letter, String query, int[] previousRow,
                       int maxEdits, StringBuilder path, List<FuzzyResult> results) {
        int n = query.length();
        int[] currentRow = new int[n + 1];
        // Column 0: transforming the current trie prefix into the empty query
        // costs one deletion per character, i.e. previousRow[0] + 1.
        currentRow[0] = previousRow[0] + 1;

        int rowMin = currentRow[0];
        for (int i = 1; i <= n; i++) {
            int insertCost = currentRow[i - 1] + 1;
            int deleteCost = previousRow[i] + 1;
            int replaceCost = previousRow[i - 1] + (query.charAt(i - 1) == letter ? 0 : 1);
            currentRow[i] = Math.min(insertCost, Math.min(deleteCost, replaceCost));
            rowMin = Math.min(rowMin, currentRow[i]);
        }

        path.append(letter);
        if (node.isWord && currentRow[n] <= maxEdits) {
            results.add(new FuzzyResult(path.toString(), node.weight, currentRow[n]));
        }
        // Prune: descend only if some cell is still within budget. If every cell
        // already exceeds maxEdits, no longer word below can recover.
        if (rowMin <= maxEdits) {
            for (Map.Entry<Character, Trie.Node> entry : node.children.entrySet()) {
                visit(entry.getValue(), entry.getKey(), query, currentRow, maxEdits, path, results);
            }
        }
        path.deleteCharAt(path.length() - 1);
    }
}
