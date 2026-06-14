package dev.forgelight.registry;

import java.util.Optional;

/**
 * Raised when {@code forgelight.yaml} is malformed or fails validation. Carries
 * a precise, human-readable message and, where the location is known, the 1-based
 * line and column it points at — so the operator gets an actionable error rather
 * than a generic parse failure (acceptance criterion).
 */
public class InvalidRegistryException extends RuntimeException {

    private final String source;
    private final int line;
    private final int column;

    /** An error with no known location (e.g. a missing top-level section). */
    public InvalidRegistryException(String source, String detail) {
        this(source, detail, -1, -1);
    }

    /** An error pinned to a 1-based line/column in the source. */
    public InvalidRegistryException(String source, String detail, int line, int column) {
        super(format(source, detail, line, column));
        this.source = source;
        this.line = line;
        this.column = column;
    }

    /** An error wrapping an underlying cause (e.g. a Jackson parse failure). */
    public InvalidRegistryException(String source, String detail, int line, int column, Throwable cause) {
        super(format(source, detail, line, column), cause);
        this.source = source;
        this.line = line;
        this.column = column;
    }

    private static String format(String source, String detail, int line, int column) {
        StringBuilder sb = new StringBuilder(source == null ? "forgelight.yaml" : source);
        if (line > 0) {
            sb.append(':').append(line);
            if (column > 0) {
                sb.append(':').append(column);
            }
        }
        return sb.append(": ").append(detail).toString();
    }

    /** The config source (file path or logical name). */
    public String source() {
        return source;
    }

    /** The 1-based line, if known. */
    public Optional<Integer> line() {
        return line > 0 ? Optional.of(line) : Optional.empty();
    }

    /** The 1-based column, if known. */
    public Optional<Integer> column() {
        return column > 0 ? Optional.of(column) : Optional.empty();
    }

    /** Whether this error is pinned to a source location. */
    public boolean hasLocation() {
        return line > 0;
    }
}
