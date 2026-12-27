package dev.minifactory.expensetrackers.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Optional;
import org.junit.Test;

/** A one-time code stated after "If not you" advice rejects the message. */
public class SmsParserCodeAfterAdviceTest {
    private static final long SENT = 1700000000000L;
    private static final String DEBIT =
            "Txn of INR 5,000.00 on HDFC Bank Card x4321 at AMAZON. ";

    private static Optional<ParsedDebit> parse(String tail) {
        return SmsParser.parse("VM-HDFCBK", DEBIT + tail, SENT);
    }

    private static void assertIgnored(String tail) {
        assertFalse(parse(tail).isPresent());
    }

    private static void assertRecorded(String tail) {
        Optional<ParsedDebit> debit = parse(tail);
        assertTrue(debit.isPresent());
        assertEquals(500000L, debit.get().amountMinor());
        assertEquals("AMAZON", debit.get().merchant());
        assertEquals(SENT, debit.get().occurredAtMillis());
    }

    @Test
    public void otpIsNumberAfterAdviceIsIgnored() {
        assertIgnored("If not initiated by you, call 18002586161. OTP is 482913");
    }

    @Test
    public void numberIsYourOtpAfterAdviceIsIgnored() {
        assertIgnored("Not you? Call 18002586161. 482913 is your OTP");
    }

    @Test
    public void otpColonNumberAfterAdviceIsIgnored() {
        assertIgnored(
                "If not you, call 18002586161. OTP: 482913. Do not share it with anyone.");
    }

    @Test
    public void helpAdviceIsRecorded() {
        assertRecorded("If not initiated by you, call 18002586161.");
    }

    @Test
    public void neverShareOtpAdviceIsRecorded() {
        assertRecorded("Not you? Call 18002586161. Never share your OTP with anyone.");
    }

    @Test
    public void blockCardAdviceIsRecorded() {
        assertRecorded("Not you? SMS BLOCK 4321 to 5676712. OTP should never be shared.");
    }
}
