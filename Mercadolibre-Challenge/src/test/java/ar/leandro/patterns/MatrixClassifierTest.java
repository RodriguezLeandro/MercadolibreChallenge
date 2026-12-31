package ar.leandro.patterns;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MatrixClassifierTest {
    private static final Pattern BLOCK = Pattern.compile("AAAA|CCCC|GGGG|TTTT");

    @Test
    void matchesAnIndependentReferenceOnTwelveThousandMatrices() {
        var random = new Random(2026);
        for (int sample = 0; sample < 12_000; sample++) {
            int side = 1 + random.nextInt(14);
            var rows = new String[side];
            for (int i = 0; i < side; i++) {
                var row = new StringBuilder(side);
                for (int j = 0; j < side; j++) {
                    row.append("ACGT".charAt(random.nextInt(4)));
                }
                rows[i] = row.toString();
            }
            assertEquals(reference(rows), MatrixClassifier.classify(rows).mutant(),
                    () -> Arrays.toString(rows));
        }
    }

    // Group cells by line equation, independently of the production traversal.
    // Matcher.find() skips over each matched block, so runs cannot overlap.
    private static boolean reference(String[] rows) {
        var lines = new HashMap<String, StringBuilder>();
        for (int i = 0; i < rows.length; i++) {
            for (int j = 0; j < rows.length; j++) {
                for (String id : List.of("r" + i, "c" + j, "d" + (i - j), "a" + (i + j))) {
                    lines.computeIfAbsent(id, key -> new StringBuilder()).append(rows[i].charAt(j));
                }
            }
        }
        int matches = 0;
        for (var line : lines.values()) {
            var matcher = BLOCK.matcher(line);
            while (matcher.find()) {
                if (++matches == 2) return true;
            }
        }
        return false;
    }
}
