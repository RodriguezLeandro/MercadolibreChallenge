package ar.leandro.patterns;

final class ClassificationService {
    private final PatternStore store;

    ClassificationService(PatternStore store) { this.store = store; }

    boolean classify(String[] rows) {
        var result = MatrixClassifier.classify(rows);
        store.recordOnce(result);
        return result.mutant();
    }

    PatternStore.Counts counts() { return store.counts(); }
}
