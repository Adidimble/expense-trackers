package dev.minifactory.expensetrackers.core;

import java.util.Optional;

/** Recognises bank debit messages. */
public final class SmsParser {
    private SmsParser() {
    }

    /** Returns the debit, or empty when the message is not an expense. */
    public static Optional<ParsedDebit> parse(String sender, String body, long sentAtMillis) {
        throw new UnsupportedOperationException();
    }
}
