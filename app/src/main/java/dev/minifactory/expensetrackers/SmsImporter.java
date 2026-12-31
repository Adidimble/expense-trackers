package dev.minifactory.expensetrackers;

import dev.minifactory.expensetrackers.core.ParsedDebit;
import dev.minifactory.expensetrackers.core.SmsKey;
import dev.minifactory.expensetrackers.core.SmsParser;

import java.util.Optional;

/** Turns one SMS into an expense, for both live arrival and inbox scan. */
public final class SmsImporter {
    private SmsImporter() {
    }

    /** Returns true if an expense was added. */
    public static boolean process(ExpenseStore store, String sender, String body, long sentAtMillis) {
        Optional<ParsedDebit> debit = SmsParser.parse(sender, body, sentAtMillis);
        if (!debit.isPresent()) {
            return false;
        }
        return store.addFromSms(debit.get(), SmsKey.of(sender, body, sentAtMillis));
    }
}
