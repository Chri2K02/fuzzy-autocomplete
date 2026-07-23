package com.kearns.autocomplete.cli;

import com.kearns.autocomplete.Autocomplete;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A small, self-contained benchmark harness.
 *
 * <p>It is deliberately simple rather than a full framework: it warms the JIT up
 * with a few thousand throwaway iterations (so we time compiled code, not the
 * interpreter), then times a large batch of realistic queries and reports
 * nanoseconds per operation and throughput. A running checksum is printed so the
 * JIT can't optimise the work away as dead code.
 *
 * <p>Run with: {@code mvn -q exec:java -Dexec.mainClass=com.kearns.autocomplete.cli.Benchmark}
 */
public final class Benchmark {

    private static final String DEFAULT_CORPUS = "data/words.txt";
    private static final long SEED = 42L;

    private Benchmark() {
    }

    public static void main(String[] args) throws IOException {
        Path corpus = Path.of(args.length > 0 ? args[0] : DEFAULT_CORPUS);

        // --- Index build time ---
        long buildStart = System.nanoTime();
        Autocomplete engine = Autocomplete.fromCorpus(corpus);
        long buildNanos = System.nanoTime() - buildStart;

        System.out.printf("Corpus:        %s%n", corpus);
        System.out.printf("Terms indexed: %,d%n", engine.size());
        System.out.printf("Build time:    %.1f ms%n", buildNanos / 1_000_000.0);
        System.out.printf("Heap in use:   %.1f MB (approx, after GC)%n", usedHeapMb());
        System.out.println();

        // Words used to generate realistic prefixes and typos.
        String[] words = loadWords(corpus);
        Random random = new Random(SEED);

        benchmarkSuggest(engine, words, random, 200_000);
        benchmarkFuzzy(engine, words, random, 1, 20_000);
        benchmarkFuzzy(engine, words, random, 2, 5_000);
    }

    private static void benchmarkSuggest(Autocomplete engine, String[] words, Random random, int ops) {
        // Warm up.
        long warm = 0;
        for (int i = 0; i < 20_000; i++) {
            warm += engine.suggest(randomPrefix(words, random), 10).size();
        }

        long checksum = warm;
        long start = System.nanoTime();
        for (int i = 0; i < ops; i++) {
            checksum += engine.suggest(randomPrefix(words, random), 10).size();
        }
        long elapsed = System.nanoTime() - start;
        report("suggest(prefix, k=10)", ops, elapsed, checksum);
    }

    private static void benchmarkFuzzy(Autocomplete engine, String[] words, Random random,
                                       int maxEdits, int ops) {
        long warm = 0;
        for (int i = 0; i < Math.min(2_000, ops); i++) {
            warm += engine.fuzzy(randomTypo(words, random), maxEdits, 10).size();
        }

        long checksum = warm;
        long start = System.nanoTime();
        for (int i = 0; i < ops; i++) {
            checksum += engine.fuzzy(randomTypo(words, random), maxEdits, 10).size();
        }
        long elapsed = System.nanoTime() - start;
        report("fuzzy(word, maxEdits=" + maxEdits + ", k=10)", ops, elapsed, checksum);
    }

    private static void report(String label, int ops, long elapsedNanos, long checksum) {
        double nsPerOp = (double) elapsedNanos / ops;
        double opsPerSec = ops / (elapsedNanos / 1_000_000_000.0);
        System.out.printf("%-38s %,10d ops  %8.0f ns/op  %,12.0f ops/sec%n",
                label, ops, nsPerOp, opsPerSec);
        // Consume the checksum so the loop can't be optimised away.
        if (checksum == Long.MIN_VALUE) {
            System.out.println("unreachable " + checksum);
        }
    }

    private static String randomPrefix(String[] words, Random random) {
        String word = words[random.nextInt(words.length)];
        int len = Math.min(word.length(), 1 + random.nextInt(3));
        return word.substring(0, len);
    }

    private static String randomTypo(String[] words, Random random) {
        String word = words[random.nextInt(words.length)];
        if (word.isEmpty()) {
            return word;
        }
        char[] chars = word.toCharArray();
        int pos = random.nextInt(chars.length);
        chars[pos] = (char) ('a' + random.nextInt(26));
        return new String(chars);
    }

    private static String[] loadWords(Path corpus) throws IOException {
        List<String> words = new ArrayList<>();
        for (String raw : Files.readAllLines(corpus, StandardCharsets.UTF_8)) {
            String line = raw.strip();
            if (line.isEmpty()) {
                continue;
            }
            int comma = line.lastIndexOf(',');
            words.add(comma < 0 ? line : line.substring(0, comma).strip());
        }
        return words.toArray(new String[0]);
    }

    private static double usedHeapMb() {
        Runtime runtime = Runtime.getRuntime();
        runtime.gc();
        return (runtime.totalMemory() - runtime.freeMemory()) / (1024.0 * 1024.0);
    }
}
