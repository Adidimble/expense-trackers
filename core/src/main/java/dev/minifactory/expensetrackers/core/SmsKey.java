package dev.minifactory.expensetrackers.core;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Identity of an SMS, used to avoid recording it twice. */
public final class SmsKey {
    private SmsKey() {
    }

    /** SHA-256 hex of the message, with the sent time truncated to the second. */
    public static String of(String sender, String body, long sentAtMillis) {
        // Length prefixes keep different sender/body splits distinct.
        String encoded = field(sender) + field(body) + Math.floorDiv(sentAtMillis, 1000L);
        byte[] hash;
        try {
            hash = MessageDigest.getInstance("SHA-256")
                    .digest(encoded.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
        StringBuilder hex = new StringBuilder(hash.length * 2);
        for (byte b : hash) {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16));
            hex.append(Character.forDigit(b & 0xF, 16));
        }
        return hex.toString();
    }

    private static String field(String value) {
        return value == null ? "-1:" : value.length() + ":" + value;
    }
}
