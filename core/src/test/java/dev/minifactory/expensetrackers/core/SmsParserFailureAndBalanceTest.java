package dev.minifactory.expensetrackers.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

public class SmsParserFailureAndBalanceTest {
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

    // "Could not be processed" (find_073).

    @Test
    public void unprocessedDebitsAreIgnored() {
        ignored("Rs.500 debited from A/c XX1234 to VPA shop@icici could not be processed.",
                "Rs.500 debited from A/c XX1234 to VPA shop@icici could not be completed.",
                "Rs 500 spent on card x4321 at AMAZON could not be processed.",
                "Rs 500 spent on card x4321 at AMAZON cannot be completed.",
                "Rs 500 spent on card x4321 at AMAZON couldn't be processed.",
                "Rs 500 spent on card x4321 at AMAZON can not be processed.",
                "Rs 500 spent on card x4321 at AMAZON can't be successful.");
    }

    @Test
    public void completedDebitsAreStillRecorded() {
        debit("Rs.500 debited from A/c XX1234 to VPA shop@icici.", 50000, "shop@icici");
        debit("Rs 500 spent on card x4321 at AMAZON.", 50000, "AMAZON");
    }

    // "Balance in your account" (find_074, find_080).

    @Test
    public void balanceInYourAccountKeepsTheDebit() {
        debit("Rs.500 spent on card x4321 at AMAZON, balance in your account is Rs.900",
                50000, "AMAZON");
        debit("Rs.2000 withdrawn at ATM, balance in your a/c XX1234 is Rs.500.", 200000, "ATM");
        debit("Rs.500 spent on card x4321 at AMAZON, Avl Bal in your account is Rs.900",
                50000, "AMAZON");
    }

    @Test
    public void moneyIntoYourAccountIsStillIgnored() {
        ignored("Rs 500 transferred by RAHUL KUMAR into your account XX1234",
                "Rs 500 sent by RAHUL KUMAR into your account XX1234, "
                        + "balance in your account is Rs 900",
                "Rs 500 sent by RAHUL KUMAR has been credited to your A/c XX1234, "
                        + "balance in your account is Rs 900");
    }
}
