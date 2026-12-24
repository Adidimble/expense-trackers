package dev.minifactory.expensetrackers.core;

/** Identity of an SMS, used to avoid recording it twice. */
public final class SmsKey {
    private SmsKey() {
    }

    /** SHA-256 hex of the message, with the sent time truncated to the second. */
    public static String of(String sender, String body, long sentAtMillis) {
        throw new UnsupportedOperationException();
    }
}
