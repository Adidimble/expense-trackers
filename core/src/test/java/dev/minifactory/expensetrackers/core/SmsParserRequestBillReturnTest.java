package dev.minifactory.expensetrackers.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Optional;
import org.junit.Test;

/** Payment requests, bill-sent notices and returned transfers are not expenses. */
public class SmsParserRequestBillReturnTest {
    private static final long SENT = 1700000000000L;
    private static final String BANK = "VM-HDFCBK";
    private static final String BILLER = "AD-AIRTEL";

    private static void assertIgnored(String body) {
        assertIgnored(BANK, body);
    }

    private static void assertIgnored(String sender, String body) {
        assertFalse(SmsParser.parse(sender, body, SENT).isPresent());
    }

    private static ParsedDebit assertAmount(long amount, String body) {
        Optional<ParsedDebit> debit = SmsParser.parse(BANK, body, SENT);
        assertTrue(debit.isPresent());
        assertEquals(amount, debit.get().amountMinor());
        assertEquals(SENT, debit.get().occurredAtMillis());
        return debit.get();
    }

    private static void assertRecorded(long amount, String merchant, String body) {
        assertEquals(merchant, assertAmount(amount, body).merchant());
    }

    @Test
    public void sentAPaymentRequestIsIgnored() {
        assertIgnored("RAMESH sent a payment request of Rs 500. Approve it in your UPI app.");
    }

    @Test
    public void sentYouARequestIsIgnored() {
        assertIgnored("RAMESH has sent you a request for Rs 500 on UPI.");
    }

    @Test
    public void debitMentioningAPaymentRequestIsRecorded() {
        assertRecorded(50000L, "ramesh@upi",
                "Rs 500.00 debited from A/c XX1234 to ramesh@upi for your payment request.");
    }

    @Test
    public void billSentToEmailIsIgnored() {
        assertIgnored(BILLER, "Your bill of Rs 799 has been sent to your email. Pay by 05-02-26.");
    }

    @Test
    public void statementSentToMobileIsIgnored() {
        assertIgnored("Statement for Rs 4,500.00 was sent to your registered mobile number.");
    }

    @Test
    public void invoiceSentIsIgnored() {
        assertIgnored(BILLER, "Your invoice of Rs 799 has been sent. Pay by 05-02-26.");
    }

    @Test
    public void billWithThousandsSeparatorSentIsIgnored() {
        assertIgnored(BILLER, "Your bill of Rs 1,799 has been sent. Pay by 05-02-26.");
    }

    @Test
    public void otherThingSentToEmailIsIgnored() {
        assertIgnored("Payment advice for Rs 500 has been sent to your email.");
    }

    @Test
    public void moneySentForABillIsRecorded() {
        assertRecorded(79900L, "AIRTEL", "Rs 799.00 sent to AIRTEL from A/c XX1234 for bill.");
    }

    @Test
    public void debitWithReceiptSentToEmailIsRecorded() {
        assertRecorded(79900L, "airtel@upi",
                "Rs 799.00 debited from A/c XX1234 to airtel@upi. Receipt sent to your email.");
    }

    @Test
    public void moneyTowardsABillThatWasSentIsRecorded() {
        assertAmount(79900L, "Rs 799.00 towards your bill was sent from A/c XX1234.");
    }

    @Test
    public void transferReturnedToAccountIsIgnored() {
        assertIgnored("Rs.500 sent to ramesh@upi has been returned to your A/c XX1234.");
    }

    @Test
    public void debitReturnedToAccountIsIgnored() {
        assertIgnored(
                "Rs 500 debited from A/c XX1234 to ramesh@upi has been returned to your account.");
    }

    @Test
    public void sentMoneyThatWasReturnedIsIgnored() {
        assertIgnored("Rs 500 sent to RAMESH KUMAR was returned.");
    }

    @Test
    public void debitReturnedToSourceIsIgnored() {
        assertIgnored("Rs 500 debited from A/c XX1234 returned to source.");
    }

    @Test
    public void chequeReturnedChargeIsRecorded() {
        assertAmount(29500L, "Rs 295.00 debited from A/c XX1234 towards cheque returned charges.");
    }

    @Test
    public void plainTransferIsRecorded() {
        assertRecorded(50000L, "ramesh@upi", "Rs.500 sent to ramesh@upi from A/c XX1234.");
    }
}
