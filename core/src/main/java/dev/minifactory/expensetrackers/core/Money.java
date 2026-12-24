package dev.minifactory.expensetrackers.core;

/** Rupee amounts held as paise. */
public final class Money {
    private Money() {
    }

    /**
     * Returns the amount in paise. Accepts grouping commas.
     *
     * @throws IllegalArgumentException for null, empty, zero, negative, non-numeric,
     *         more than two decimals or overflow
     */
    public static long parseMinor(String text) {
        throw new UnsupportedOperationException();
    }

    /** Formats paise with Indian grouping, e.g. 12345678 as "\u20B91,23,456.78". */
    public static String format(long amountMinor) {
        throw new UnsupportedOperationException();
    }
}
