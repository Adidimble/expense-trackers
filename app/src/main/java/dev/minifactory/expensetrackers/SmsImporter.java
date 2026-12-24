package dev.minifactory.expensetrackers;

/** Turns one SMS into an expense, for both live arrival and inbox scan. */
public final class SmsImporter {
    private SmsImporter() {
    }

    /** Returns true if an expense was added. */
    public static boolean process(ExpenseStore store, String sender, String body, long sentAtMillis) {
        throw new UnsupportedOperationException();
    }
}
