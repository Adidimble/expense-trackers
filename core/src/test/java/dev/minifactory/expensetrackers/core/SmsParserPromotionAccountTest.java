package dev.minifactory.expensetrackers.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

public class SmsParserPromotionAccountTest {
    private static final String BANK = "VM-HDFCBK";
    private static final long SENT = 1700000000000L;

    private static void ignored(String body) {
        assertFalse(body, SmsParser.parse(BANK, body, SENT).isPresent());
    }

    // Beside a promotion, a debit sentence needs an account or card (find_089).

    @Test
    public void promotedSpendWithoutAccountIsIgnored() {
        ignored("Shop now! Rs 999 spent at MYNTRA gets free delivery.");
    }

    @Test
    public void promotedDebitWithoutAccountIsIgnored() {
        ignored("Use code SAVE50 today. Rs 450 debited for your Swiggy order.");
    }

    // Control: the same shape with a card is recorded.

    @Test
    public void promotedSpendWithCardIsRecorded() {
        String body = "Shop now! Rs 999.00 spent on card x4321 at MYNTRA.";
        ParsedDebit p = SmsParser.parse(BANK, body, SENT).orElse(null);
        assertEquals(body, 99900, p == null ? -1 : p.amountMinor());
        assertEquals(body, "MYNTRA", p.merchant());
        assertEquals(body, SENT, p.occurredAtMillis());
    }
}
