package dev.minifactory.expensetrackers.core;

import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** A table of realistic messages for each kind; every failure in a kind is reported at once. */
public class SmsParserMessageKindsTest {
    private static final long SENT = 1700000000000L;
    private static final String[] SENDERS = {
        "VM-HDFCBK", "AD-ICICIB", "VM-SBIINB", "JD-AXISBK", "VM-PAYTMB"
    };

    private static final class Debit {
        final String body;
        final long paise;
        final String merchant;

        Debit(String body, long paise, String merchant) {
            this.body = body;
            this.paise = paise;
            this.merchant = merchant;
        }
    }

    private static Debit debit(long paise, String merchant, String body) {
        return new Debit(body, paise, merchant);
    }

    private static String describe(ParsedDebit p) {
        return p == null ? "ignored"
                : p.amountMinor() + " '" + p.merchant() + "' at " + p.occurredAtMillis();
    }

    private static void allIgnored(String... bodies) {
        List<String> failures = new ArrayList<>();
        for (int i = 0; i < bodies.length; i++) {
            ParsedDebit p = SmsParser.parse(SENDERS[i % SENDERS.length], bodies[i], SENT)
                    .orElse(null);
            if (p != null) {
                failures.add(bodies[i] + " -> " + describe(p));
            }
        }
        assertTrue("Should be ignored:\n" + String.join("\n", failures), failures.isEmpty());
    }

    private static void allRecorded(Debit... debits) {
        List<String> failures = new ArrayList<>();
        for (int i = 0; i < debits.length; i++) {
            Debit d = debits[i];
            ParsedDebit p = SmsParser.parse(SENDERS[i % SENDERS.length], d.body, SENT)
                    .orElse(null);
            if (p == null || p.amountMinor() != d.paise || !p.merchant().equals(d.merchant)
                    || p.occurredAtMillis() != SENT) {
                failures.add(d.body + " -> " + describe(p));
            }
        }
        assertTrue("Should be recorded:\n" + String.join("\n", failures), failures.isEmpty());
    }

    @Test
    public void receiptsCreditsRefundsAndReversals() {
        allIgnored(
                "Payment of Rs 5,000 paid towards your Credit Card XX1234 has been successfully "
                        + "received.",
                "Payment successfully received: Rs 2,300 paid for Card XX4411.",
                "HDFC Bank has received your payment of Rs 8,000 paid via NetBanking for Card "
                        + "XX1234.",
                "Rs 1,200 transferred by ANIL KUMAR through NEFT were received in A/c XX9090.",
                "Thank you for your payment of Rs 3,000 paid towards Card XX5566.",
                "We have refunded Rs 299 charged on your card x4321.",
                "Rs 450 debited earlier from A/c XX1234 has been sent back to you.",
                "Amount of Rs 1,500 deducted on 12-01-26 is returned back into your bank account.",
                "RAVI VERMA has sent Rs 700 and it is now credited to your A/c XX1234.",
                "PRIYA NAIR paid Rs 350, which has been added to your Paytm wallet.",
                "We acknowledge receipt of Rs 4,000 paid against your loan account XX7788.",
                "Your money is back! Rs 620 debited on 03-01-26 has been refunded to A/c XX1234.",
                "Reversal processed for Rs 180 charged on card x4321.",
                "Rs 2,750 paid for Card XX4411, payment successfully received.",
                "Rs 6,100 paid on 09-01-26: ICICI Bank received your card payment.",
                "Rs 1,850 paid for Card XX1234 is done and SBI Card has received it.",
                "Receipt of Rs 900 paid for policy 88XX12 is confirmed.",
                "LIC acknowledges receipt: Rs 2,000 paid on 05-01-26.",
                "Rs 700 paid for Card XX1234, we\u2019ve received it.",
                "Rs 640 paid for Card XX1234 is being received by the bank.");
    }

    @Test
    public void requestsBillsAndDueReminders() {
        allIgnored(
                "A request for Rs 250 has been raised by ANKIT. The amount is debited only after "
                        + "you approve.",
                "NEHA has made a payment request. Rs 320 is debited from your A/c XX1234 on "
                        + "approval.",
                "You have a new money request from SURESH. Rs 150 is deducted on approval.",
                "ZOMATO raised a UPI request: Rs 410 is debited once you accept.",
                "A request for Rs 275 has been raised by ANKIT and is deducted from A/c XX1234 "
                        + "on approval.",
                "Your mobile bill of Rs 599 is generated. Amount charged is due on 12-01-26.",
                "Credit Card XX1234 statement has been generated: total Rs 12,450 charged, pay by "
                        + "05-02-26.",
                "Bill alert: Rs 2,100 charged for your piped gas is due on 15-01-26.",
                "Reminder: EMI of Rs 3,200 is due tomorrow and is debited from A/c XX1234.",
                "We have sent the bill for your broadband. Rs 943 charged for January.",
                "Electricity bill raised for consumer 55XX21: Rs 1,310 charged, due date "
                        + "18-01-26.");
    }

    @Test
    public void failedDeclinedAndReturnedPayments() {
        allIgnored(
                "Rs 500 debited from A/c XX1234 could not be successfully processed.",
                "Your UPI payment: Rs 320 sent to KIRAN did not go through.",
                "We were unable to process Rs 1,100 charged on card x4321.",
                "Rs 250 paid at DMART couldn\u2019t be processed.",
                "Your cheque: Rs 5,000 paid to RAVI has bounced.",
                "NEFT of Rs 2,000 transferred to ANIL was returned by the beneficiary bank.",
                "Rs 699 charged to card x4321 has not gone through.",
                "Rs 400 debited for recharge, but the transaction did not succeed.",
                "Rs 900 sent to 98XXXXXX10 bounced back to your wallet.",
                "Your card x4321 was charged Rs 150, however the payment wasn't completed.",
                "We could not complete your transfer. Rs 1,000 sent to MOHAN stays with you.",
                "Rs 260 paid via wallet has been declined.",
                "Rs 330 paid to MOHAN didn't go through.",
                "Rs 340 sent to FARHAN wasn\u2019t completed.",
                "Rs 350 transferred to GEETA hasn't gone through.",
                "Rs 360 paid to HARISH cannot currently be completed.",
                "Rs 370 paid to IRFAN unable to be processed.");
    }

    @Test
    public void oneTimeCodes() {
        allIgnored(
                "OTP for this txn is 482913. Rs 500 spent on card x4321.",
                "Use 482913 as your OTP. Rs 900 paid to ZEPTO awaits it.",
                "482913 is the code to authorise Rs 750 spent at CROMA.",
                "Your transaction code is 551204 for Rs 1,200 charged on card x4321.",
                "Enter passkey 7731 to confirm Rs 99 paid to NETMEDS.",
                "Rs 2,000 transferred to RAJ needs your secret code 908172.",
                "Rs 350 spent on card x4321. If not you, ignore this. OTP=482913",
                "Rs 640 debited from A/c XX1234. If this was not you, call us. Your OTP for the "
                        + "transaction is 662014.",
                "Code 443322: use it to complete Rs 150 paid at PVR.",
                "Rs 800 sent to MEERA? Verify using code 120934.",
                "889900 is ur code for Rs 60 paid at CHAI POINT.",
                "Rs 275 charged on card x4321. If not done by you, note passkey: 6612.",
                "Rs 310 spent on card x4321. If not you, ignore this: code 774411",
                "Rs 315 spent on card x4321. If not you, do nothing, else use 515253 as your "
                        + "OTP.");
    }

    @Test
    public void advertsAndOffers() {
        allIgnored(
                "Cashback of Rs 100 is yours when Rs 999 is spent at BIGBASKET this weekend.",
                "Spend and win! Rs 10,000 spent on your card means a free trip.",
                "A Rs 500 voucher for every Rs 5,000 spent on your card.",
                "10X rewards on every Rs 100 spent at SHOPPERS STOP.",
                "Personal loan offer: Rs 3,00,000 sent to your bank in 10 mins. Click to apply.",
                "Save up to 40% on dining. Min spend Rs 1,500 paid with your Axis card.",
                "Upgrade to Platinum! Annual fee of Rs 999 charged is waived for you.",
                "Win an iPhone! Each Rs 500 paid via Paytm is one entry.",
                "Weekend offer: Rs 75 back on Rs 300 paid at CAFE COFFEE DAY.",
                "Your friend spent Rs 2,000 and got a scratch card. T&C apply.",
                "Need cash? Rs 5,000 sent to your bank in 10 mins. Click here.",
                "Min spend Rs 1,500 paid with your Axis card gets a free dessert.",
                "Up to Rs 500 back when Rs 2,000 is spent on your card.",
                "Up to 15% back when Rs 900 is paid with your card.");
    }

    @Test
    public void plainDebitsAreRecorded() {
        allRecorded(
                debit(45000, "chaiwala@ybl", "Rs 450.00 debited from A/c XX5521 on 14-01-26 to "
                        + "VPA chaiwala@ybl. UPI Ref 601122334455."),
                debit(231050, "RELIANCE SMART", "INR 2,310.50 spent on ICICI Bank Card XX8003 on "
                        + "02-Feb-26 at RELIANCE SMART. Avl Lmt INR 64,000."),
                debit(500000, "SBI ATM MG ROAD", "Rs 5000 withdrawn at SBI ATM MG ROAD from A/c "
                        + "XX1102 on 03Jan26. Avl Bal Rs 8,200."),
                debit(12000, "METRO RECHARGE", "Paid Rs 120 to METRO RECHARGE from Paytm Wallet. "
                        + "Updated Balance Rs 340."),
                debit(1500000, "SUNITA DEVI",
                        "You have transferred Rs 15,000 from A/c XX7781 to SUNITA DEVI via IMPS."),
                debit(8900, "", "Your wallet has been charged Rs 89 for a ride with RAPIDO."),
                debit(6500, "kirana.store@okaxis", "Sent Rs.65.00 from Kotak Bank AC X4410 to "
                        + "kirana.store@okaxis on 09-01-26."),
                debit(199900, "HOTSTAR subscription",
                        "Rs 1,999 deducted from A/c XX3030 towards HOTSTAR subscription."),
                debit(750000, "SOCIETY MAINT", "Dear Customer, Acct XX902 is debited with Rs "
                        + "7,500.00 on 11-Jan-26. Info: SOCIETY MAINT."),
                debit(64000, "DOMINOS",
                        "Your Axis Bank Card XX6677 was used for Rs 640 at DOMINOS on 05-01-26."));
    }

    @Test
    public void debitsWithReceiptOrRefundWordsAreRecorded() {
        allRecorded(
                debit(38000, "REFUND EXPRESS CAFE",
                        "Rs 380 spent on card x4321 at REFUND EXPRESS CAFE."),
                debit(21000, "PAYMENT RECEIVED STORES",
                        "Rs 210 paid from A/c XX1234 to PAYMENT RECEIVED STORES on 04-01-26."),
                debit(90000, "ravi@okhdfc", "Rs 900 debited from A/c XX1234 to VPA ravi@okhdfc. "
                        + "The payee has received it."));
    }

    @Test
    public void debitsWithRequestOrBillWordsAreRecorded() {
        allRecorded(
                debit(64000, "BILL MART", "Rs 640 paid to BILL MART from A/c XX1234."),
                debit(145000, "BESCOM bill", "Rs 1,450 debited from A/c XX1234 towards BESCOM "
                        + "bill on 06-01-26. Your next bill is generated on 05-02-26."),
                debit(30000, "REQUEST FOODS", "Rs 300 spent on card x4321 at REQUEST FOODS."),
                debit(52000, "", "Rs 520 paid from A/c XX1234 for your water bill due on "
                        + "10-01-26."),
                debit(61000, "",
                        "Rs 610 paid from A/c XX1234 for the gas bill which is due today."));
    }

    @Test
    public void debitsWithFailureWordsAreRecorded() {
        allRecorded(
                debit(15000, "RETURN GIFTS HUB",
                        "Rs 150 spent on card x4321 at RETURN GIFTS HUB."),
                debit(50000, "shop@upi", "Rs 500 debited from A/c XX1234 to VPA shop@upi. If the "
                        + "transaction did not go through, call 1800123456."),
                debit(7500, "BOUNCE RENTALS", "Rs 75 paid to BOUNCE RENTALS from A/c XX1234."));
    }

    @Test
    public void debitsWithCodeWordsAreRecorded() {
        allRecorded(
                debit(82000, "ZARA", "Rs 820 spent on card x4321 at ZARA. Never share your OTP or "
                        + "security code."),
                debit(9900, "gpay@okaxis", "Rs 99 debited from A/c XX1234 to VPA gpay@okaxis. Not "
                        + "approved by you? Call 18002586161."),
                debit(110000, "CODE CRAFT ACADEMY",
                        "Rs 1,100 debited from A/c XX1234. Info: CODE CRAFT ACADEMY."),
                debit(47000, "IKEA", "Rs 470 spent on card x4321 at IKEA. SBI never asks for "
                        + "your passkey."),
                debit(48000, "CROMA",
                        "Rs 480 spent on card x4321 at CROMA. Auth code 004512."),
                debit(43000, "DECATHLON", "Rs 430 spent on card x4321 at DECATHLON. Merchant code "
                        + "5411."));
    }

    @Test
    public void debitsWithOfferWordsAreRecorded() {
        allRecorded(
                debit(56000, "CASHBACK BAZAAR", "Rs 560 spent on card x4321 at CASHBACK BAZAAR."),
                debit(89900, "myntra@ybl", "Rs.899 debited from A/c XX1234 to VPA myntra@ybl. "
                        + "Shop now for the best offers."),
                debit(27000, "WIN WIN SUPERMARKET",
                        "Rs 270 paid to WIN WIN SUPERMARKET from A/c XX1234."),
                debit(99900, "OFFER WORLD", "Rs 999 spent on card x4321 at OFFER WORLD."),
                debit(34000, "PVR", "Rs 340 spent on card x4321 at PVR. Win vouchers on every "
                        + "Rs 500 spent!"));
    }
}
