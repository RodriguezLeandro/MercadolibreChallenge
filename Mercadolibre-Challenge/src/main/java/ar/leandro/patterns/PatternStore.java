package ar.leandro.patterns;

interface PatternStore {
    /** A repeated key must leave both counters unchanged, even on concurrent writes. */
    void recordOnce(MatrixClassifier.Result result);
    Counts counts();

    record Counts(long mutants, long humans) {
        double ratio() { return humans == 0 ? 0.0 : (double) mutants / humans; }
    }

    final class Unavailable extends RuntimeException {
        Unavailable(Throwable cause) { super("Pattern storage unavailable", cause); }
    }
}
