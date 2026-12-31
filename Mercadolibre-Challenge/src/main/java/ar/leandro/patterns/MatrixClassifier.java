package ar.leandro.patterns;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** A match is a block of four equal symbols. Blocks on the same line do not overlap. */
final class MatrixClassifier {
    static final int MAX_SIDE = 1024;
    private static final int[][] DIRECTIONS = {{0,1}, {1,0}, {1,1}, {1,-1}};

    record Result(String key, boolean mutant) {}

    static Result classify(String[] rows) {
        if (rows == null || rows.length == 0 || rows.length > MAX_SIDE) throw invalid();
        MessageDigest digest = digest();
        for (String row : rows) {
            if (row == null || row.length() != rows.length) throw invalid();
            for (int j = 0; j < row.length(); j++) {
                char symbol = row.charAt(j);
                if ("ACGT".indexOf(symbol) < 0) throw invalid();
                digest.update((byte) symbol);
            }
        }
        // Every valid input is square, so its flattened length fixes its shape.
        return new Result(HexFormat.of().formatHex(digest.digest()), hasTwoBlocks(rows));
    }

    private static boolean hasTwoBlocks(String[] rows) {
        int count = 0;
        int n = rows.length;
        for (int[] direction : DIRECTIONS) {
            int dr = direction[0], dc = direction[1];
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    // Walk each complete line from its boundary exactly once.
                    if (inside(i - dr, j - dc, n)) continue;
                    int run = 0;
                    char previous = 0;
                    for (int r = i, c = j; inside(r,c,n); r += dr, c += dc) {
                        char current = rows[r].charAt(c);
                        run = current == previous ? run + 1 : 1;
                        previous = current;
                        if (run == 4) {
                            if (++count == 2) return true;
                            run = 0;
                        }
                    }
                }
            }
        }
        return false;
    }

    private static boolean inside(int r, int c, int n) {
        return r >= 0 && c >= 0 && r < n && c < n;
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Se esperaba una matriz cuadrada de A, C, G o T de lado 1 a " + MAX_SIDE);
    }

    private static MessageDigest digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
