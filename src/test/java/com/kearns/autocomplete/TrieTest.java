package com.kearns.autocomplete;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class TrieTest {

    private static Set<String> terms(List<Suggestion> suggestions) {
        return suggestions.stream().map(Suggestion::term).collect(Collectors.toSet());
    }

    @Test
    void insertAndContains() {
        Trie trie = new Trie();
        trie.insert("cat", 1);
        assertTrue(trie.contains("cat"));
        assertFalse(trie.contains("ca"));   // prefix, not a stored word
        assertFalse(trie.contains("cats"));
    }

    @Test
    void sizeCountsDistinctWords() {
        Trie trie = new Trie();
        trie.insert("cat", 1);
        trie.insert("car", 1);
        trie.insert("cat", 5); // duplicate: not counted again
        assertEquals(2, trie.size());
    }

    @Test
    void duplicateInsertKeepsHigherWeight() {
        Trie trie = new Trie();
        trie.insert("cat", 3);
        trie.insert("cat", 9);
        trie.insert("cat", 4);
        assertEquals(9, trie.collect("cat").get(0).weight());
    }

    @Test
    void collectReturnsAllTermsUnderPrefix() {
        Trie trie = new Trie();
        trie.insert("car", 1);
        trie.insert("card", 1);
        trie.insert("care", 1);
        trie.insert("dog", 1);
        assertEquals(Set.of("car", "card", "care"), terms(trie.collect("car")));
    }

    @Test
    void collectIncludesPrefixThatIsItselfAWord() {
        Trie trie = new Trie();
        trie.insert("car", 1);
        trie.insert("cart", 1);
        assertTrue(terms(trie.collect("car")).contains("car"));
    }

    @Test
    void collectEmptyPrefixReturnsEverything() {
        Trie trie = new Trie();
        trie.insert("a", 1);
        trie.insert("b", 1);
        trie.insert("c", 1);
        assertEquals(3, trie.collect("").size());
    }

    @Test
    void collectUnknownPrefixReturnsEmpty() {
        Trie trie = new Trie();
        trie.insert("cat", 1);
        assertTrue(trie.collect("xyz").isEmpty());
    }

    @Test
    void insertRejectsNullOrEmpty() {
        Trie trie = new Trie();
        assertThrows(IllegalArgumentException.class, () -> trie.insert(null, 1));
        assertThrows(IllegalArgumentException.class, () -> trie.insert("", 1));
    }
}
