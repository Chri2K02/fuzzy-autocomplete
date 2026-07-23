package com.kearns.autocomplete;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class FuzzyMatcherTest {

    private static Trie trieOf(String... words) {
        Trie trie = new Trie();
        for (String w : words) {
            trie.insert(w, 1);
        }
        return trie;
    }

    private static Set<String> terms(List<FuzzyResult> results) {
        return results.stream().map(FuzzyResult::term).collect(Collectors.toSet());
    }

    @Test
    void distanceZeroFindsOnlyExactMatch() {
        FuzzyMatcher matcher = new FuzzyMatcher(trieOf("cat", "cot", "dog"));
        List<FuzzyResult> results = matcher.search("cat", 0);
        assertEquals(Set.of("cat"), terms(results));
        assertEquals(0, results.get(0).distance());
    }

    @Test
    void findsSubstitutionInsertionAndDeletionWithinOneEdit() {
        Trie trie = trieOf(
                "cat",   // exact
                "cot",   // substitution
                "cats",  // insertion
                "at",    // deletion
                "dog");  // far away
        Set<String> found = terms(new FuzzyMatcher(trie).search("cat", 1));
        assertEquals(Set.of("cat", "cot", "cats", "at"), found);
    }

    @Test
    void reportsCorrectDistance() {
        FuzzyMatcher matcher = new FuzzyMatcher(trieOf("kitten"));
        // kitten -> sitten -> sittin -> sitting is the classic distance of 3.
        List<FuzzyResult> results = matcher.search("sitting", 3);
        assertEquals(1, results.size());
        assertEquals(3, results.get(0).distance());
    }

    @Test
    void returnsNothingWhenNothingIsCloseEnough() {
        FuzzyMatcher matcher = new FuzzyMatcher(trieOf("elephant", "giraffe"));
        assertTrue(matcher.search("cat", 2).isEmpty());
    }

    @Test
    void rejectsBadArguments() {
        FuzzyMatcher matcher = new FuzzyMatcher(trieOf("cat"));
        assertThrows(IllegalArgumentException.class, () -> matcher.search(null, 1));
        assertThrows(IllegalArgumentException.class, () -> matcher.search("cat", -1));
    }

    /**
     * The core correctness guarantee: the pruned trie traversal must return
     * exactly the same set of matches as a naive brute-force Levenshtein scan
     * over every word, for many random dictionaries and queries.
     */
    @Test
    void matchesBruteForceOverRandomData() {
        Random random = new Random(12345);
        for (int trial = 0; trial < 50; trial++) {
            List<String> words = randomWords(random, 200);
            Trie trie = new Trie();
            for (String w : words) {
                trie.insert(w, 1);
            }
            FuzzyMatcher matcher = new FuzzyMatcher(trie);

            for (int q = 0; q < 20; q++) {
                String query = randomQuery(words, random);
                for (int maxEdits = 0; maxEdits <= 2; maxEdits++) {
                    Set<String> expected = bruteForce(words, query, maxEdits);
                    Set<String> actual = terms(matcher.search(query, maxEdits));
                    assertEquals(expected, actual,
                            "mismatch for query=" + query + " maxEdits=" + maxEdits);
                }
            }
        }
    }

    // --- helpers ---

    private static List<String> randomWords(Random random, int count) {
        Set<String> words = new HashSet<>();
        while (words.size() < count) {
            int len = 1 + random.nextInt(7);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < len; i++) {
                sb.append((char) ('a' + random.nextInt(5))); // small alphabet -> more near-collisions
            }
            words.add(sb.toString());
        }
        return List.copyOf(words);
    }

    private static String randomQuery(List<String> words, Random random) {
        // Half the time mutate an existing word; half the time a fresh random one.
        if (random.nextBoolean()) {
            char[] chars = words.get(random.nextInt(words.size())).toCharArray();
            if (chars.length > 0) {
                chars[random.nextInt(chars.length)] = (char) ('a' + random.nextInt(5));
            }
            return new String(chars);
        }
        int len = 1 + random.nextInt(7);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < len; i++) {
            sb.append((char) ('a' + random.nextInt(5)));
        }
        return sb.toString();
    }

    private static Set<String> bruteForce(List<String> words, String query, int maxEdits) {
        Set<String> out = new HashSet<>();
        for (String w : words) {
            if (levenshtein(query, w) <= maxEdits) {
                out.add(w);
            }
        }
        return out;
    }

    /** Straightforward O(m*n) edit distance, used only to validate the fast path. */
    private static int levenshtein(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev;
            prev = cur;
            cur = tmp;
        }
        return prev[b.length()];
    }
}
