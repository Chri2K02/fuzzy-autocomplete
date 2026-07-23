package com.kearns.autocomplete;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A prefix tree (trie) that stores weighted terms.
 *
 * <p>Each edge is a single character; a path from the root to a node spells a
 * prefix, and a node flagged as a word marks the end of a stored term. This is
 * the backbone of the engine: prefix completion walks to a node and gathers the
 * subtree below it, and fuzzy matching (see {@link FuzzyMatcher}) walks the same
 * structure while tracking edit distance.
 *
 * <p>Children are held in a {@link HashMap} keyed by character. An array indexed
 * by letter would be marginally faster for a strict a–z alphabet, but the map
 * keeps the code simple and works for any character set.
 */
public class Trie {

    /** A node in the trie. Package-private so {@link FuzzyMatcher} can traverse it. */
    static final class Node {
        final Map<Character, Node> children = new HashMap<>();
        boolean isWord;
        long weight;
    }

    private final Node root = new Node();
    private int size;

    /**
     * Insert a term with a ranking weight. Re-inserting an existing term keeps
     * the higher of the two weights.
     *
     * @throws IllegalArgumentException if the term is null or empty
     */
    public void insert(String term, long weight) {
        if (term == null || term.isEmpty()) {
            throw new IllegalArgumentException("term must not be null or empty");
        }
        Node current = root;
        for (int i = 0; i < term.length(); i++) {
            current = current.children.computeIfAbsent(term.charAt(i), c -> new Node());
        }
        if (!current.isWord) {
            size++;
        }
        current.isWord = true;
        current.weight = Math.max(current.weight, weight);
    }

    /** Number of distinct terms stored. */
    public int size() {
        return size;
    }

    /** True if the exact term is stored. */
    public boolean contains(String term) {
        Node node = findNode(term);
        return node != null && node.isWord;
    }

    /**
     * Collect every term that starts with {@code prefix}, together with its
     * weight. An empty prefix returns all stored terms. Order is unspecified —
     * callers that want ranking should feed the result through
     * {@link TopKRanker}.
     */
    public List<Suggestion> collect(String prefix) {
        String p = prefix == null ? "" : prefix;
        List<Suggestion> out = new ArrayList<>();
        Node start = findNode(p);
        if (start == null) {
            return out;
        }
        collectFrom(start, new StringBuilder(p), out);
        return out;
    }

    /** The root node, exposed package-privately for {@link FuzzyMatcher}. */
    Node root() {
        return root;
    }

    private Node findNode(String path) {
        Node current = root;
        for (int i = 0; i < path.length(); i++) {
            current = current.children.get(path.charAt(i));
            if (current == null) {
                return null;
            }
        }
        return current;
    }

    private void collectFrom(Node node, StringBuilder path, List<Suggestion> out) {
        if (node.isWord) {
            out.add(new Suggestion(path.toString(), node.weight));
        }
        for (Map.Entry<Character, Node> entry : node.children.entrySet()) {
            path.append(entry.getKey());
            collectFrom(entry.getValue(), path, out);
            path.deleteCharAt(path.length() - 1);
        }
    }
}
