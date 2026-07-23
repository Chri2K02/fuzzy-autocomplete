package com.kearns.autocomplete;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AutocompleteTest {

    private static List<String> termsOf(List<Suggestion> suggestions) {
        return suggestions.stream().map(Suggestion::term).collect(Collectors.toList());
    }

    private static Autocomplete sample() {
        Autocomplete engine = new Autocomplete();
        engine.add("the", 1000);
        engine.add("that", 800);
        engine.add("this", 600);
        engine.add("they", 400);
        engine.add("there", 200);
        engine.add("dog", 50);
        return engine;
    }

    @Test
    void suggestRanksByWeight() {
        assertEquals(List.of("the", "that", "this"), termsOf(sample().suggest("th", 3)));
    }

    @Test
    void suggestRespectsK() {
        assertEquals(2, sample().suggest("th", 2).size());
    }

    @Test
    void suggestIsCaseInsensitive() {
        assertEquals(termsOf(sample().suggest("th", 5)), termsOf(sample().suggest("TH", 5)));
    }

    @Test
    void suggestUnknownPrefixIsEmpty() {
        assertTrue(sample().suggest("zzz", 5).isEmpty());
    }

    @Test
    void fuzzyFindsTypo() {
        // "thet" is one edit from both "the" (insertion) and "that" (substitution).
        List<FuzzyResult> results = sample().fuzzy("thet", 1, 5);
        List<String> terms = results.stream().map(FuzzyResult::term).collect(Collectors.toList());
        assertTrue(terms.contains("the"));
        assertTrue(terms.contains("that"));
    }

    @Test
    void fuzzyRanksClosestFirstThenWeight() {
        Autocomplete engine = new Autocomplete();
        engine.add("cat", 10);        // distance 1 from "cet" (e->a)
        engine.add("cats", 100_000);  // distance 2 from "cet" but much heavier
        List<FuzzyResult> results = engine.fuzzy("cet", 2, 5);
        // Closest match must come first even though "cats" has a higher weight.
        assertEquals("cat", results.get(0).term());
        assertEquals(1, results.get(0).distance());
    }

    @Test
    void invalidArgumentsRejected() {
        Autocomplete engine = sample();
        assertThrows(IllegalArgumentException.class, () -> engine.suggest("th", 0));
        assertThrows(IllegalArgumentException.class, () -> engine.fuzzy("th", 1, 0));
        assertThrows(IllegalArgumentException.class, () -> engine.fuzzy(null, 1, 5));
        assertThrows(IllegalArgumentException.class, () -> engine.add(null, 1));
    }

    @Test
    void loadsFromCorpusFile(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("corpus.txt");
        Files.writeString(file, """
                the,1000
                that,800
                bareword
                malformed,notanumber

                dog,50
                """);
        Autocomplete engine = Autocomplete.fromCorpus(file);
        // "bareword" counts (weight defaults to 1); the malformed-weight line is skipped.
        assertEquals(4, engine.size());
        assertTrue(engine.contains("the"));
        assertTrue(engine.contains("bareword"));
        assertTrue(engine.contains("dog"));
    }
}
