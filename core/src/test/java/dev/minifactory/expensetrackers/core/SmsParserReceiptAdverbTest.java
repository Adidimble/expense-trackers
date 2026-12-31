package dev.minifactory.expensetrackers.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Optional;
import org.junit.Test;

/** A payment receipt is not an expense, even with an adverb before "received". */
public class SmsParserReceiptAdverbTest {
    private static final long SENT = 1700000000000L;
    private static final String BANK = "VM-HDFCBK";

    private static void assertIgnored(String body) {
        assertFalse(SmsParser.parse(BANK, body, SENT).isPresent());
    }

    private static void assertRecorded(long amount, String merchant, String body) {
        Optional<ParsedDebit> debit = SmsParser.parse(BANK, body, SENT);
        assertTrue(debit.isPresent());
        assertEquals(amount, debit.get().amountMinor());
        assertEquals(merchant, debit.get().merchant());
        assertEquals(SENT, debit.get().occurredAtMillis());
    }

    @Test
    public void hasBeenSuccessfullyReceivedIsIgnored() {
        assertIgnored("Payment of Rs 5,000 paid towards your Credit Card XX1234 "
                + "has been successfully received.");
    }

    @Test
    public void isDulyReceivedIsIgnored() {
        assertIgnored("Rs 5,000 paid towards your Credit Card XX1234 is duly received.");
    }

    @Test
    public void wasAlreadyReceivedIsIgnored() {
        assertIgnored("Rs 5,000 paid towards your Credit Card XX1234 was already received.");
    }

    @Test
    public void weHaveSuccessfullyReceivedIsIgnored() {
        assertIgnored("Rs 5,000 paid towards your Credit Card XX1234, "
                + "which we have successfully received.");
    }

    @Test
    public void paymentToAStoreIsRecorded() {
        assertRecorded(50000L, "RAMESH STORES",
                "Rs 500.00 paid to RAMESH STORES from A/c XX1234.");
    }

    @Test
    public void debitSuccessfullyCompletedIsRecorded() {
        assertRecorded(50000L, "ramesh@upi",
                "Rs 500.00 debited from A/c XX1234 to VPA ramesh@upi. "
                        + "Payment successfully completed.");
    }
}
