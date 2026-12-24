package dev.minifactory.expensetrackers.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

public class SmsParserTest {
    private static final String BANK = "VM-HDFCBK";

    private static void debit(String body, long amount, String merchant) {
        ParsedDebit p = SmsParser.parse(BANK, body, 5L).orElse(null);
        assertEquals(body, amount, p == null ? -1 : p.amountMinor());
        assertEquals(body, merchant, p.merchant());
    }

    private static void ignored(String... bodies) {
        for (String body : bodies) {
            assertFalse(body, SmsParser.parse(BANK, body, 5L).isPresent());
        }
    }

    @Test
    public void balanceBeforeTheDebitAmount() {
        debit("Avl Bal Rs 10,500.00. Rs 250 debited from A/c XX1234", 25000, "");
        debit("Avl Bal: INR 900.00, A/c XX1234 debited for INR 100.00", 10000, "");
        debit("Available limit on card x4321 is \u20B950,000. You spent \u20B9 75 at CCD.", 7500, "CCD");
        debit("Low balance alert: Rs 40 debited from A/c XX1234", 4000, "");
    }

    @Test
    public void boilerplateOnARealDebit() {
        debit("Rs 20 debited from A/c XX1234. Never share your OTP with anyone.", 2000, "");
        debit("Rs 20 spent at DMART. Not you? Call 18001234 to block. Do not share OTP", 2000, "DMART");
        debit("Rs 20 paid to Ravi.\nIf transaction failed, call us", 2000, "Ravi");
    }

    @Test
    public void merchantNamesWithExclusionWords() {
        debit("Rs 90 spent on card x1 at REFUND CAFE on 12-01-26", 9000, "REFUND CAFE");
        debit("Rs 90 sent to FAILED STARTUP BAR on 12-01-26", 9000, "FAILED STARTUP BAR");
    }

    @Test
    public void payeeNamedBeforeCredited() {
        debit("ICICI Bank Acct XX1 debited for Rs 500.00 on 12-Jan-26; SWIGGY credited. UPI:1",
                50000, "SWIGGY");
    }

    @Test
    public void foreignSpendWithARupeeLimit() {
        ignored("USD 20.00 spent on card x4321 at AMAZON. Avl Limit: Rs 50,000.00",
                "You spent $5 at STEAM. Available limit Rs 900",
                "KWD 3 spent on card x4321. Avl Lmt INR 900");
    }

    @Test
    public void notCompletedOrIncoming() {
        ignored("Rs 10 has not been debited", "Rs 10 to be auto-debited tomorrow",
                "Ramesh sent you Rs 10", "Rs 10 credited to A/c XX1 sent by Ramesh",
                "Payment of Rs 500 is due. Ignore if paid.",
                "Your txn of Rs 10 at AMAZON declined. Card was not charged");
    }

    @Test
    public void nullAndOversizedInput() {
        assertFalse(SmsParser.parse(null, "Rs 10 debited", 0).isPresent());
        assertFalse(SmsParser.parse(BANK, null, 0).isPresent());
        assertFalse(SmsParser.parse("", "Rs 10 debited", 0).isPresent());
        StringBuilder long_ = new StringBuilder("Rs 10 debited ");
        while (long_.length() <= 2000) {
            long_.append("x ");
        }
        ignored(long_.toString());
    }

    @Test
    public void keyFieldsCannotCollide() {
        assertNotEquals(SmsKey.of("ab", "c", 0), SmsKey.of("a", "bc", 0));
    }
}
