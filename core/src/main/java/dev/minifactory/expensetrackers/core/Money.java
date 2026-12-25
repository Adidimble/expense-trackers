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
        if (text == null) {
            throw new IllegalArgumentException("Amount is missing");
        }
        String s = text.trim();
        // Commas only group whole rupees, and the last group has exactly three digits.
        if (s.indexOf(',') >= 0
                && !s.matches("\\d{1,3}(?:,\\d{2,3})*,\\d{3}(?:\\.\\d*)?")) {
            throw new IllegalArgumentException("Misplaced comma");
        }
        long value = 0;
        int digits = 0;
        int decimals = -1; // -1 until the decimal point is seen
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') {
                if (decimals >= 0 && ++decimals > 2) {
                    throw new IllegalArgumentException("More than two decimals");
                }
                value = append(value, c - '0');
                digits++;
            } else if (c == '.' && decimals < 0) {
                decimals = 0;
            } else if (c != ',') {
                throw new IllegalArgumentException("Not a number");
            }
        }
        if (digits == 0) {
            throw new IllegalArgumentException("Not a number");
        }
        for (int i = Math.max(decimals, 0); i < 2; i++) {
            value = append(value, 0);
        }
        if (value == 0) {
            throw new IllegalArgumentException("Amount must be more than zero");
        }
        return value;
    }

    private static long append(long value, int digit) {
        if (value > (Long.MAX_VALUE - digit) / 10) {
            throw new IllegalArgumentException("Amount is too large");
        }
        return value * 10 + digit;
    }

    /** Formats paise with Indian grouping, e.g. 12345678 as "\u20B91,23,456.78". */
    public static String format(long amountMinor) {
        // Long.toString is locale independent.
        String digits = Long.toString(amountMinor);
        boolean negative = amountMinor < 0;
        if (negative) {
            digits = digits.substring(1);
        }
        while (digits.length() < 3) {
            digits = "0" + digits;
        }
        String rupees = digits.substring(0, digits.length() - 2);
        StringBuilder out = new StringBuilder(negative ? "-\u20B9" : "\u20B9");
        for (int i = 0; i < rupees.length(); i++) {
            int left = rupees.length() - i;
            // A comma before the last three digits, then before every two further left.
            if (i > 0 && left >= 3 && left % 2 == 1) {
                out.append(',');
            }
            out.append(rupees.charAt(i));
        }
        return out.append('.').append(digits.substring(digits.length() - 2)).toString();
    }
}
