package ar.leandro.patterns;

import java.util.HashSet;
import java.util.Set;

/** Local demo only. Both counters and membership share the same critical section. */
final class MemoryStore implements PatternStore {
    private final Set<String> seen = new HashSet<>();
    private long mutants;

    @Override public synchronized void recordOnce(MatrixClassifier.Result result) {
        if (seen.add(result.key()) && result.mutant()) mutants++;
    }

    @Override public synchronized Counts counts() {
        return new Counts(mutants, seen.size() - mutants);
    }
}
