package dev.minifactory.expensetrackers.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

public class SmsParserCodeAndDeclineTest {
    private static final String BANK = "VM-HDFCBK";
    private static final long SENT = 1700000000000L;

    private static void debit(String body, long amount, String merchant) {
        ParsedDebit p = SmsParser.parse(BANK, body, SENT).orElse(null);
        assertEquals(body, amount, p == null ? -1 : p.amountMinor());
        assertEquals(body, merchant, p.merchant());
    }

    private static void ignored(String body) {
        assertFalse(body, SmsParser.parse(BANK, body, SENT).isPresent());
    }

    // One-time codes not called "OTP" (find_094).

    @Test
    public void secureCodeIsIgnored() {
        ignored("123456 is your secure code for purchase of Rs 250.00 at AMAZON on card x4321. "
                + "Do not share it.");
    }

    @Test
    public void securityCodeIsIgnored() {
        ignored("Use security code 482913 for txn of Rs 250.00 at AMAZON on card x4321.");
    }

    @Test
    public void oneTimePasscodeIsIgnored() {
        ignored("482913 is your one-time passcode for txn of Rs 250.00 at AMAZON on card x4321.");
    }

    @Test
    public void numberThatIsYourCodeIsIgnored() {
        ignored("482913 is your transaction code for purchase of Rs 250.00 at AMAZON "
                + "on card x4321.");
    }

    @Test
    public void plainSpendIsRecorded() {
        debit("Rs 250.00 spent on card x4321 at AMAZON.", 25000, "AMAZON");
    }

    @Test
    public void spendWithDoNotShareAdviceIsRecorded() {
        debit("Rs 250.00 spent on card x4321 at AMAZON. "
                + "Never share your security code with anyone.", 25000, "AMAZON");
    }

    @Test
    public void plainTxnIsRecorded() {
        debit("Txn of Rs 250.00 on card x4321 at AMAZON.", 25000, "AMAZON");
    }

    @Test
    public void spendWithNeverAsksAdviceIsRecorded() {
        // Advice naming an organisation is not covered by the older warning rule.
        debit("Rs 250.00 spent on card x4321 at AMAZON. SBI never asks for your security code.",
                25000, "AMAZON");
    }

    // Declines worded "denied" or "not approved" (find_095).

    @Test
    public void wasNotApprovedIsIgnored() {
        ignored("Txn of Rs 500.00 on HDFC Bank Card x4321 at AMAZON was not approved.");
    }

    @Test
    public void hasBeenDeniedIsIgnored() {
        ignored("Txn of Rs 500.00 on HDFC Bank Card x4321 at AMAZON has been denied.");
    }

    @Test
    public void hasNotBeenApprovedIsIgnored() {
        ignored("Txn of Rs 500.00 on card x4321 at AMAZON has not been approved.");
    }

    @Test
    public void deniedIsIgnored() {
        ignored("Txn of Rs 500.00 on card x4321 at AMAZON denied.");
    }

    @Test
    public void completedTxnIsRecorded() {
        debit("Txn of Rs 500.00 on HDFC Bank Card x4321 at AMAZON.", 50000, "AMAZON");
    }

    @Test
    public void debitWithIfNotApprovedAdviceIsRecorded() {
        debit("Rs 500.00 debited from A/c XX1234 to VPA swiggy@icici. "
                + "If not approved by you, call 18001234567.", 50000, "swiggy@icici");
    }
}
