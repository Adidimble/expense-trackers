package dev.minifactory.expensetrackers.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

public class SmsParserAdviceAndDottedBalanceTest {
    private static final String BANK = "VM-HDFCBK";

    private static void debit(String body, long amount, String merchant) {
        ParsedDebit p = SmsParser.parse(BANK, body, 5L).orElse(null);
        assertEquals(body, amount, p == null ? -1 : p.amountMinor());
        assertEquals(body, merchant, p.merchant());
    }

    private static void amount(String body, long amount) {
        ParsedDebit p = SmsParser.parse(BANK, body, 5L).orElse(null);
        assertEquals(body, amount, p == null ? -1 : p.amountMinor());
    }

    private static void ignored(String body) {
        assertFalse(body, SmsParser.parse(BANK, body, 5L).isPresent());
    }

    // Balance labels joined by full stops (find_081).

    @Test
    public void dottedBalanceLabelIsNotTheAmount() {
        amount("Rs.250.00 from A/c XX1234 is debited Avl.Bal Rs.9,000.00", 25000);
        amount("Rs.250.00 from A/c XX1234 is debited Avl.Bal:Rs.9,000.00", 25000);
        amount("Rs.250.00 from A/c XX1234 is debited Avbl.Bal Rs.9,000.00", 25000);
        amount("Rs.250.00 from A/c XX1234 is debited Avl.Bal. Rs.9,000.00", 25000);
        amount("Rs.250.00 from A/c XX1234 is debited Avl.Bal.Rs.9,000.00", 25000);
        amount("Rs.250.00 from A/c XX1234 is debited Avail.Bal Rs.9,000.00", 25000);
        ignored("A/c XX1234 debited, Avl.Bal Rs.9,000.00");
        amount("Rs.250.00 from A/c XX1234 is debited", 25000);
    }

    // "Not you?" advice (find_082).

    @Test
    public void notYouAdviceDoesNotRejectARealDebit() {
        debit("Rs 500 spent on card x4321 at AMAZON. Not you? Call us to get it reversed",
                50000, "AMAZON");
        ignored("Rs 500 spent on card x4321 at AMAZON has been reversed");
    }

    // "Never share" advice that names no OTP or PIN (find_083).

    @Test
    public void verificationCodeWarningDoesNotRejectARealDebit() {
        debit("Rs 500 spent on card x4321 at AMAZON. Never share your verification code.",
                50000, "AMAZON");
        ignored("Your verification code is 482913 for Rs 500 spent on card x4321 at AMAZON");
    }
}
