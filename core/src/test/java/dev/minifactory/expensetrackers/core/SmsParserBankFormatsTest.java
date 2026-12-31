package dev.minifactory.expensetrackers.core;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** Alerts in the wording of particular banks. Every failure in a test is reported at once. */
public class SmsParserBankFormatsTest {
    /** Each row is the expected result, then the message. */
    private static void check(String... rows) {
        List<String> wrong = new ArrayList<>();
        for (int i = 0; i < rows.length; i += 2) {
            String got = SmsParser.parse("VM-HDFCBK", rows[i + 1], 0L)
                    .map(p -> Money.format(p.amountMinor()) + " " + p.merchant())
                    .orElse("ignored").trim();
            if (!got.equals(rows[i])) {
                wrong.add(got + " <- " + rows[i + 1]);
            }
        }
        assertEquals(String.join("\n", wrong), 0, wrong.size());
    }

    @Test
    public void moneyTransfers() {
        check("\u20B9500.00 RAHUL SHARMA", "Money Transfer:Rs 500.00 from HDFC Bank A/c **1234 on "
                        + "12-01-26 to RAHUL SHARMA UPI: 601234567890 Not you? Call 18002586161",
                "ignored", "Money Transfer: Rs 500.00 to your HDFC Bank A/c **1234 from RAHUL");
    }

    @Test
    public void numberedCardTransactions() {
        check("\u20B92,000.00", "Dear Customer, transaction number 1234 for Rs.2000.00 by SBI Debit "
                        + "Card X1234 done at 12345678 on 12Jan26 at 10:20:30.",
                "ignored", "Dear Customer, transaction number 1234 for Rs.2000.00 by SBI Debit "
                        + "Card X1234 at 12345678 declined.");
    }

    @Test
    public void debitAsAHeading() {
        check("\u20B9250.00 SWIGGY", "Debit Alert: Rs 250.00 from A/c XX1234 to SWIGGY on 12-01-26",
                "\u20B9250.00 SWIGGY", "Debit Alert! Rs 250.00 from A/c XX1234 to SWIGGY on 12-01-26",
                "\u20B9250.00", "Debit INR 250.00 A/c XX1234 12-01-26",
                "\u20B9250.00 SWIGGY", "A/c XX1234 debited amt. Rs 250 to SWIGGY",
                "ignored", "Debit Alert: Rs 250.00 will be debited from A/c XX1234 on 12-01-26",
                "ignored", "Debit card offer: Rs 250 for new users of Card XX1234");
    }

    @Test
    public void theMonthOfMayIsNotAMaybe() {
        check("\u20B9500.00 DMART", "Rs 500 on 12 May debited from A/c XX1234 to DMART",
                "\u20B9500.00 DMART", "Your A/c XX1234 on 03-May debited with Rs 500 towards DMART",
                "\u20B9500.00 DMART", "Rs 500 on 12th May debited from A/c XX1234 to DMART",
                "ignored", "Rs 500 may be debited from A/c XX1234 on 12-01-26",
                "ignored", "Rs 50 may be debited from A/c XX1234 on 12-01-26",
                "ignored", "Rs 50 may soon be debited from A/c XX1234 on 12-01-26");
    }

    @Test
    public void rupeeAmountsWithTheForeignPriceInBrackets() {
        check("\u20B94,150.00 OPENAI", "INR 4,150.00 (USD 50.00) spent on HDFC Bank Card x4321 at "
                        + "OPENAI on 2026-01-12",
                "\u20B94,150.00 OPENAI", "Rs 4,150 ($50) spent on Card x4321 at OPENAI on 2026-01-12",
                "ignored", "USD 50.00 spent on Card x4321 at OPENAI on 2026-01-12");
    }

    @Test
    public void instalmentsThatWerePaid() {
        check("\u20B93,200.00", "EMI due of Rs 3,200 has been debited from A/c XX1234",
                "ignored", "EMI due of Rs 3,200 will be debited from A/c XX1234",
                "ignored", "Rs 0 debited from A/c XX1234. Amount due Rs 3,200.");
    }

    @Test
    public void merchantsOfAxisAndIciciAlerts() {
        check("\u20B9250.00 SWIGGY", "INR 250.00 debited\nA/c no. XX1234\n12-01-26, 10:20:30\n"
                        + "UPI/P2M/601234567890/SWIGGY\nNot you? SMS BLOCKUPI Cust ID to "
                        + "919951860002\nAxis Bank",
                "\u20B9250.00 SWIGGY", "Spent INR 250\nAxis Bank Card no. XX1234\n12-01-26 10:20:30 "
                        + "IST\nSWIGGY\nAvl Limit: INR 50000\nNot you? SMS BLOCK 1234 to 919951860002",
                "\u20B9250.00 Amazon Pay", "INR 250.00 spent using ICICI Bank Card XX1234 on 12-Jan-26 "
                        + "on Amazon Pay. Avl Limit: INR 50,000.00. If not you, call 1800 2662");
    }

    @Test
    public void adviceIsNotAMerchant() {
        check("\u20B9250.00", "A/c XX1234 debited INR 250.00 Dt 12-01-26 10:20 thru "
                        + "UPI:601234567890.Bal INR 1000.00 CR.Not u?Fwd this SMS to 9264092640 to "
                        + "block UPI.-PNB",
                "\u20B9250.00", "Rs 250 debited from A/c XX1234 on 12-01-26. To stop UPI services SMS "
                        + "STOP to 9264092640");
    }

    @Test
    public void merchantNamesWithDigitsAndTitles() {
        check("\u20B9250.00 7-ELEVEN", "Rs 250 spent on Card x4321 at 7-ELEVEN on 12-01-26",
                "\u20B9250.00", "Rs 250 spent on Card x4321 at 10:20 on 12-01-26",
                "\u20B9250.00 Mr. RAHUL SHARMA",
                "Rs 250 sent from A/c XX1234 to Mr. RAHUL SHARMA on 12-01-26");
    }

    @Test
    public void mandatesThatWereOnlySetUp() {
        check("ignored", "E-mandate registered for NETFLIX: monthly debit of Rs 499 from A/c XX1234",
                "ignored", "Your UPI mandate is created for debit of Rs 499 from A/c XX1234 towards "
                        + "NETFLIX",
                "ignored", "You have successfully set up AutoPay towards NETFLIX for max debit of Rs "
                        + "649 from A/c XX1234",
                "\u20B9199.00 NETFLIX", "Rs.199.00 has been debited from A/c XX1234 towards NETFLIX for "
                        + "UPI-Mandate. Ref 601234567890",
                "\u20B9199.00 NETFLIX", "Debit of Rs 199 from A/c XX1234 towards NETFLIX as per your "
                        + "mandate is successful");
    }

    @Test
    public void debitsThatAreAboutToHappen() {
        check("ignored", "Rs 500 will soon be debited from A/c XX1234 for NETFLIX",
                "ignored", "Rs 500 will shortly be debited from A/c XX1234");
    }

    @Test
    public void spendingSummaries() {
        check("ignored", "You have spent Rs 12,450 this month on Card XX1234",
                "ignored", "Total amount spent on Card XX1234 in January is Rs 12,450",
                "ignored", "Rs 12,450 spent on Card XX1234 in the last 30 days",
                "\u20B9250.00 AMAZON", "Rs 250 spent on Card XX1234 at AMAZON. You have spent Rs 12,450 "
                        + "this month.");
    }
}
