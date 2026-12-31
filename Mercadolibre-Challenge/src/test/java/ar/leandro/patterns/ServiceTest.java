package ar.leandro.patterns;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ServiceTest {
    private static final String[] POSITIVE = {"AAAA","CCCC","TCTG","GTAC"};

    @Test void countsAcrossDirectionsAndSameDirection() {
        var s = new ClassificationService(new MemoryStore());
        assertFalse(s.classify(new String[]{"ACGT","GTAC","TGCA","CATG"}));
        assertFalse(s.classify(new String[]{"AAAA","CGTC","TCTG","GTAC"}));
        assertTrue(s.classify(POSITIVE));
        assertTrue(s.classify(new String[]{"ACTG","ACGT","ACTA","ACGC"}));
        assertTrue(s.classify(new String[]{"ATTC","TACC","TCAT","CTTA"}));
        assertTrue(s.classify(new String[]{"AAAA","CGTA","TCTA","GTCA"}));
        assertEquals(new PatternStore.Counts(4,2), s.counts());
        assertEquals(2.0, s.counts().ratio());
    }

    @Test void overlappingWindowsOnlyCountOnceWithinARun() {
        assertFalse(MatrixClassifier.classify(new String[]{"AAAAA","CGTAC","TCTGT","GTACG","TGAAC"}).mutant());
    }

    @Test void rejectBeforeWriting() {
        var s = new ClassificationService(new MemoryStore());
        for (String[] invalid : new String[][]{null, {}, {null}, {"123","456"}, {"AG","AA","TT"},
                {"a"}, {"X"}, {"AAAA","CCCC","TCTG","XAAA"}, new String[1025]}) {
            assertThrows(IllegalArgumentException.class, () -> s.classify(invalid));
        }
        assertEquals(new PatternStore.Counts(0,0), s.counts());
    }

    @Test void concurrentMemoryWrites() throws Exception {
        assertOnlyOnce(new MemoryStore(), 32);
    }

    static void assertOnlyOnce(PatternStore store, int n) throws Exception {
        var s = new ClassificationService(store);
        var start = new CyclicBarrier(n);
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                results.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return s.classify(POSITIVE.clone());
                }));
            }
            for (var result : results) assertTrue(result.get(20, TimeUnit.SECONDS));
        }
        assertEquals(new PatternStore.Counts(1,0), s.counts());
        assertEquals(0.0, s.counts().ratio());
    }
}
