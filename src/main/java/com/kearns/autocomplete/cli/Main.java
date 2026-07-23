package com.kearns.autocomplete.cli;

import com.kearns.autocomplete.Autocomplete;
import com.kearns.autocomplete.FuzzyResult;
import com.kearns.autocomplete.Suggestion;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

/**
 * Command-line front end for the engine.
 *
 * <pre>
 * Usage:
 *   Main [corpus]                              interactive REPL
 *   Main [corpus] suggest &lt;prefix&gt; [k]         one-shot prefix query
 *   Main [corpus] fuzzy   &lt;word&gt; [maxEdits] [k] one-shot fuzzy query
 *
 * corpus defaults to data/words.txt.
 * </pre>
 *
 * In the REPL, type a prefix to autocomplete it. Prefix a line with {@code ~} to
 * run a fuzzy (typo-tolerant) lookup instead, e.g. {@code ~exampel}.
 */
public final class Main {

    private static final String DEFAULT_CORPUS = "data/words.txt";
    private static final int DEFAULT_K = 10;
    private static final int DEFAULT_MAX_EDITS = 2;

    private Main() {
    }

    public static void main(String[] args) throws IOException {
        Path corpus = Path.of(args.length > 0 ? args[0] : DEFAULT_CORPUS);
        System.err.println("Loading corpus from " + corpus + " ...");
        Autocomplete engine = Autocomplete.fromCorpus(corpus);
        System.err.println("Indexed " + engine.size() + " terms.");

        if (args.length <= 1) {
            repl(engine);
            return;
        }

        String mode = args[1].toLowerCase();
        switch (mode) {
            case "suggest" -> {
                requireArg(args, 2, "suggest <prefix> [k]");
                int k = args.length > 3 ? Integer.parseInt(args[3]) : DEFAULT_K;
                printSuggestions(engine.suggest(args[2], k));
            }
            case "fuzzy" -> {
                requireArg(args, 2, "fuzzy <word> [maxEdits] [k]");
                int maxEdits = args.length > 3 ? Integer.parseInt(args[3]) : DEFAULT_MAX_EDITS;
                int k = args.length > 4 ? Integer.parseInt(args[4]) : DEFAULT_K;
                printFuzzy(engine.fuzzy(args[2], maxEdits, k));
            }
            default -> {
                System.err.println("Unknown mode: " + mode + " (expected 'suggest' or 'fuzzy')");
                System.exit(2);
            }
        }
    }

    private static void repl(Autocomplete engine) throws IOException {
        System.out.println("Type a prefix to autocomplete. Prefix with '~' for fuzzy search "
                + "(e.g. ~exampel). Blank line or Ctrl-D to quit.");
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            String line;
            while (true) {
                System.out.print("> ");
                System.out.flush();
                line = in.readLine();
                if (line == null) {
                    break;
                }
                line = line.strip();
                if (line.isEmpty()) {
                    break;
                }
                if (line.startsWith("~")) {
                    String word = line.substring(1).strip();
                    if (!word.isEmpty()) {
                        printFuzzy(engine.fuzzy(word, DEFAULT_MAX_EDITS, DEFAULT_K));
                    }
                } else {
                    printSuggestions(engine.suggest(line, DEFAULT_K));
                }
            }
        }
        System.out.println("bye");
    }

    private static void printSuggestions(List<Suggestion> suggestions) {
        if (suggestions.isEmpty()) {
            System.out.println("  (no matches)");
            return;
        }
        for (Suggestion s : suggestions) {
            System.out.printf("  %-20s %d%n", s.term(), s.weight());
        }
    }

    private static void printFuzzy(List<FuzzyResult> results) {
        if (results.isEmpty()) {
            System.out.println("  (no matches)");
            return;
        }
        for (FuzzyResult r : results) {
            String edits = r.distance() == 1 ? "1 edit" : r.distance() + " edits";
            System.out.printf("  %-20s %-9s weight=%d%n", r.term(), "(" + edits + ")", r.weight());
        }
    }

    private static void requireArg(String[] args, int index, String usage) {
        if (args.length <= index) {
            System.err.println("Usage: Main [corpus] " + usage);
            System.exit(2);
        }
    }
}
