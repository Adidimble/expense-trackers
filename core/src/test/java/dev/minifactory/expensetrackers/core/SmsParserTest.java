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
    public void marketingIsNotADebit() {
        for (String body : new String[] {
                "Flat Rs.200 off on your purchase of Rs.999 at Myntra. Shop now!",
                "Flat Rs 500 off on orders paid online. Shop now!",
                "Customers who spent Rs 5000 won a voucher"}) {
            assertFalse(body, SmsParser.parse("AD-MYNTRA", body, 5L).isPresent());
        }
    }

    @Test
    public void futureDebits() {
        ignored("Upcoming debit of Rs.649 from A/c XX1234 towards NETFLIX on 15-01-26.",
                "Your A/c XX1234 is scheduled for a debit of Rs.649 on 15-01-26.");
    }

    @Test
    public void failedAfterTheMerchant() {
        ignored("Transaction of Rs 500 debited at AMAZON failed as your card is blocked",
                "Transaction of Rs 500 debited at AMAZON declined as your card is blocked");
    }

    @Test
    public void incomingToTheAccount() {
        ignored("Rs 5000 has been transferred to your A/c XX1234 by NEFT",
                "Rs 5000 paid to your account XX1234",
                "Rs 5000 sent to your A/c XX1234");
        debit("Rs 5000 transferred from your A/c XX1234", 500000, "");
        debit("Rs 5000 has been debited in your A/c XX1234", 500000, "");
    }

    @Test
    public void creditedToYourAccountAfterTheVerb() {
        ignored("Rs.500.00 sent by RAHUL KUMAR has been credited to your A/c XX1234",
                "Rs 500 transferred by X credited to your account",
                "Rs 500 transferred by RAHUL KUMAR is credited to your account XX1234",
                "Your A/c XX1234 is credited with Rs 500 sent by RAHUL KUMAR",
                "Rs 500 sent by RAHUL KUMAR is credited to ur HDFC Bank savings A/cXX1234");
        debit("Your A/c X9876 is debited for Rs 500 on 12Jan26 and credited to a/c X1111 "
                + "(UPI Ref no 601234567891)", 50000, "a/c X1111");
        debit("Rs 500.00 debited from A/c XX1234 and credited to ramesh@upi", 50000,
                "ramesh@upi");
        debit("Rs.200.00 Dr. from A/C XXXXXX1234 and Cr. to paytmqr@paytm. Ref:634512345678. "
                + "AvlBal:Rs5012.10", 20000, "paytmqr@paytm");
    }

    @Test
    public void paidBySomeoneElseIntoAnAccount() {
        ignored("INR 1,200.00 paid by SWIGGY has been credited to A/c XX1234",
                "Rs 500 sent by RAHUL KUMAR credited to A/c XX1234 on 20-12-26",
                "Rs 500 transferred by ANITA and credited in account XX1234");
        debit("Rs 500 paid by UPI from A/c XX1234 and credited to a/c XX9876", 50000,
                "a/c XX9876");
        debit("Rs 500 transferred by IMPS and credited to a/c XX9876", 50000, "a/c XX9876");
        debit("Rs 500 paid by you has been credited to a/c XX9876", 50000, "a/c XX9876");
        debit("Rs 500 transferred by NET BANKING from A/c XX1234", 50000, "");
    }

    @Test
    public void bareAmounts() {
        String body = "Dear UPI user A/C X1234 debited by 250.0 on date 12Jan26 trf to RAMESH "
                + "Refno 601234567890. If not u? call 1800111109. -SBI";
        ParsedDebit p = SmsParser.parse("VM-SBIUPI", body, 5L).orElse(null);
        assertEquals(25000, p == null ? -1 : p.amountMinor());
        assertEquals("RAMESH", p.merchant());
        ignored("A/c X1234 debited by 12Jan26", "A/c X1234 debited by 20.00 USD");
    }

    @Test
    public void otpWordingAloneRejects() {
        debit("Rs 500 spent on card x1 at AMAZON", 50000, "AMAZON");
        ignored("123456 is OTP. Rs 500 spent on card x1 at AMAZON",
                "123456 is your one-time password. Rs 500 spent on card x1 at AMAZON",
                "123456 is your verification code. Rs 500 spent on card x1 at AMAZON");
    }

    @Test
    public void eachStatusWordAloneRejects() {
        String control = "Rs 250 debited from A/c XX1234 to VPA swiggy@icici";
        debit(control + ".", 25000, "swiggy@icici");
        for (String word : new String[] {"failed", "failure", "declined", "unsuccessful",
                "rejected", "cancelled", "insufficient"}) {
            ignored(control + " " + word + ".");
        }
    }

    private static final String DR_CR = "Rs.200.00 Dr. from A/C XXXXXX1234 and Cr. to "
            + "paytmqr@paytm. Ref:634512345678. AvlBal:Rs5012.10";

    @Test
    public void drCrDebit() {
        for (String body : new String[] {DR_CR,
                DR_CR.replace("Dr.", "Dr").replace("Cr.", "Cr")}) {
            ParsedDebit p = SmsParser.parse("VM-BOBTXN", body, 1234L).orElse(null);
            assertEquals(body, 20000, p == null ? -1 : p.amountMinor());
            assertEquals(body, "paytmqr@paytm", p.merchant());
            assertEquals(body, 1234L, p.occurredAtMillis());
        }
    }

    @Test
    public void drAsATitleIsNotAMarker() {
        // The merchant is not asserted: the existing rules cut it at the title's full stop.
        ParsedDebit p = SmsParser.parse(BANK, "Rs 300 paid to Dr. Sharma from A/c XX1234", 5L)
                .orElse(null);
        assertEquals(30000, p == null ? -1 : p.amountMinor());
    }

    @Test
    public void drCrIncomingFutureOrFailed() {
        ignored("Rs.500.00 Cr. to your A/C XXXXXX1234 from ramesh@upi. Ref:634512345679. "
                        + "AvlBal:Rs5512.10",
                "Rs.500.00 Cr. to A/C XXXXXX1234 and Dr. from ramesh@upi. Ref:634512345679. "
                        + "AvlBal:Rs5512.10",
                "Rs.200.00 will be Dr. from A/C XXXXXX1234 on 15-01-26",
                "Rs.200.00 Dr. from A/C XXXXXX1234 and Cr. to paytmqr@paytm failed. "
                        + "Ref:634512345678");
    }

    @Test
    public void drCrFromANumberSender() {
        assertFalse(SmsParser.parse("+919876543210", DR_CR, 5L).isPresent());
    }

    @Test
    public void creditedBack() {
        ignored("Rs 500 debited from A/c XX1234 on 12-01-26 has been credited back to your "
                        + "account.",
                "Rs 500 debited from A/c XX1234, amount credited back",
                "Rs 500 debited at AMAZON credited back");
        debit("Your A/c X9876 is debited for Rs 500 on 12Jan26 and credited to a/c X1111 "
                + "(UPI Ref no 601234567891)", 50000, "a/c X1111");
    }

    @Test
    public void merchantEndsBeforeAnAmount() {
        debit("Paid to Swiggy Rs.250 via UPI", 25000, "Swiggy");
        debit("A/c XX1234 debited towards LIC premium of Rs 5000", 500000, "LIC premium");
    }

    // Each excluded wording is the only difference from a control that is recorded.

    @Test
    public void refundWordingAloneRejects() {
        ignored("Refund of Rs 499 for your order paid on card x4321 is processed");
        debit("Rs 499 for your order paid on card x4321 is processed", 49900, "");
    }

    @Test
    public void weHaveReceivedAloneRejects() {
        ignored("Rs 499 debited from A/c XX1234 and we have received it");
        debit("Rs 499 debited from A/c XX1234", 49900, "");
    }

    @Test
    public void isReceivedAloneRejects() {
        ignored("Payment of Rs 499 debited from A/c XX1234 is received");
        debit("Payment of Rs 499 debited from A/c XX1234", 49900, "");
    }

    @Test
    public void wasReceivedAloneRejects() {
        ignored("Payment of Rs 499 debited from A/c XX1234 was received");
        debit("Payment of Rs 499 debited from A/c XX1234", 49900, "");
    }

    @Test
    public void beenReceivedAloneRejects() {
        ignored("Payment of Rs 499 debited from A/c XX1234 has been received");
        debit("Payment of Rs 499 debited from A/c XX1234", 49900, "");
    }

    @Test
    public void promotionalFooterOnARealDebit() {
        String spend = "Rs.500 spent on HDFC Bank Card x4321 at AMAZON on 2026-01-12. ";
        for (String footer : new String[] {"Get 10% off on your next order",
                "Avail a discount on your next order", "Your coupon is waiting",
                "Use code SAVE10", "Shop now!", "Shop now at MYNTRA"}) {
            debit(spend + footer, 50000, "AMAZON");
        }
    }

    @Test
    public void promotionWithoutAnAccountDebit() {
        ignored("Get 10% off on purchase of Rs 500 at AMAZON",
                "Flat 20% off this week. Purchase of Rs 999 at MYNTRA gets free delivery.");
    }

    @Test
    public void badlyGroupedAmount() {
        ignored("Rs 12,50 debited from A/c XX1234");
    }

    // The rupee amount sits beside the verb, so only the foreign-currency rule can reject these.
    @Test
    public void foreignCurrencyAloneRejects() {
        ignored("USD 20.00 (Rs 1,700.00) spent on card x4321 at AMAZON",
                "$20.00 (Rs 1,700.00) spent on card x4321 at AMAZON");
        debit("Rs 1,700.00 spent on card x4321 at AMAZON", 170000, "AMAZON");
    }

    // The only rupee amount is a balance, labelled before it in one case and after it in the other.
    @Test
    public void balanceAloneIsNeverTheAmount() {
        ignored("A/c XX1234 debited, Avl Bal Rs 10,500.00",
                "A/c XX1234 debited, Rs 10,500.00 is the available balance");
        debit("A/c XX1234 debited by Rs 500.00, Avl Bal Rs 10,500.00", 50000, "");
    }

    @Test
    public void merchantComesFromTheDebitSentence() {
        debit("Sent Rs.80.00 From HDFC Bank A/C x1234 To RAMESH TEA STALL On 12/01/26. "
                + "For queries write at support@hdfcbank.com", 8000, "RAMESH TEA STALL");
        debit("Rs 500.00 debited from A/c XX1234. For queries write at support@hdfcbank.com",
                50000, "");
        debit("Rs 500.00 debited from A/c XX1234. Info: AMAZON", 50000, "AMAZON");
    }

    @Test
    public void otpSafetyFooterOnARealDebit() {
        String spend = "Rs.250.00 debited from A/c XX1234 to VPA swiggy@icici. ";
        ParsedDebit p = SmsParser.parse("VM-SBIINB",
                spend + "SBI never asks for your OTP or PIN.", 5L).orElse(null);
        assertEquals(25000, p == null ? -1 : p.amountMinor());
        assertEquals("swiggy@icici", p.merchant());
        debit(spend + "Bank will not ask for OTP, PIN or CVV.", 25000, "swiggy@icici");
        debit(spend + "Please do not share your OTP with anyone.", 25000, "swiggy@icici");
        debit("Rs.250.00 debited from A/c XX1234, SBI never asks for your OTP", 25000, "");
    }

    @Test
    public void realOtpMessagesStayIgnored() {
        ignored("123456 is your OTP for purchase of Rs 500.00 at AMAZON on card x4321. "
                        + "SBI never asks for your OTP.",
                "OTP is 123456 for Rs 500.00 to be debited from A/c XX1234. "
                        + "Do not share your OTP with anyone.",
                "Do not share OTP 123456 with anyone. Rs 500.00 spent on card x4321 at AMAZON "
                        + "needs this OTP.");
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
