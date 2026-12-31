package dev.minifactory.expensetrackers.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

public class SmsParserPromotionPhraseTest {
    private static final String BANK = "VM-HDFCBK";
    private static final long SENT = 1700000000000L;

    private static void ignored(String body) {
        assertFalse(body, SmsParser.parse(BANK, body, SENT).isPresent());
    }

    // Each message holds one promotional phrase and a spend with no account or card, so
    // that phrase alone decides that nothing is recorded (find_100).

    @Test
    public void percentOff() {
        ignored("20% off this week. Rs 999 spent at MYNTRA.");
    }

    @Test
    public void rupeesOff() {
        ignored("Rs 200 off this week. Rs 999 spent at MYNTRA.");
    }

    @Test
    public void flatRupees() {
        ignored("Flat Rs 200 for members. Rs 999 spent at MYNTRA.");
    }

    @Test
    public void coupon() {
        ignored("Coupon inside. Rs 999 spent at MYNTRA.");
    }

    @Test
    public void discount() {
        ignored("Discount week! Rs 999 spent at MYNTRA.");
    }

    @Test
    public void buyNow() {
        ignored("Buy now! Rs 999 spent at MYNTRA.");
    }

    @Test
    public void orderNow() {
        ignored("Order now! Rs 999 spent at MYNTRA.");
    }

    @Test
    public void onOrders() {
        ignored("Gift on orders this week. Rs 999 spent at MYNTRA.");
    }

    @Test
    public void onYourNextPurchaseOf() {
        ignored("Gift on your next purchase of shoes. Rs 999 spent at MYNTRA.");
    }

    // Control: the same shape without a promotional phrase is recorded.

    @Test
    public void spendAfterAPlainSentenceIsRecorded() {
        String body = "Hello from the bank. Rs 999 spent at MYNTRA.";
        ParsedDebit p = SmsParser.parse(BANK, body, SENT).orElse(null);
        assertEquals(body, 99900, p == null ? -1 : p.amountMinor());
        assertEquals(body, SENT, p.occurredAtMillis());
    }
}
