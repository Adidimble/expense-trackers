package dev.minifactory.expensetrackers.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

public class SmsParserAlertWordingTest {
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

    // Offers (find_062).

    @Test
    public void offersAreNotDebits() {
        ignored("Earn 5X points on purchase of Rs.2000 or more with your HDFC Card.",
                "Get 10% cashback on purchase of Rs 1500 with your HDFC Bank Card.",
                "Get Rs 200 cashback when you have spent Rs 5000 or more on your HDFC Card.");
    }

    @Test
    public void offerFooterKeepsTheRealDebit() {
        debit("Rs 500.00 spent on HDFC Bank Card x4321 at AMAZON on 2026-01-12. "
                + "Earn 5X points on purchase of Rs.2000 or more.", 50000, "AMAZON");
    }

    // Each of the next samples holds only one of the offer phrases.

    @Test
    public void earnAloneIsAnOffer() {
        ignored("Earn a voucher when Rs 5000 is spent on your HDFC Card.");
        debit("Rs 500 spent at DMART, voucher earned", 50000, "DMART");
    }

    @Test
    public void orMoreAloneIsAnOffer() {
        ignored("Rs 5000 or more spent on your card wins a voucher.");
    }

    @Test
    public void orAboveAloneIsAnOffer() {
        ignored("Rs 5000 or above spent on your card wins a voucher.");
    }

    @Test
    public void cashbackOnAloneIsAnOffer() {
        ignored("Cashback on Rs 1500 spent with your card.");
    }

    @Test
    public void getCashbackIsAnOffer() {
        ignored("Get cashback for Rs 5000 spent on your card.");
    }

    @Test
    public void getPointsIsAnOffer() {
        ignored("Get 500 points for Rs 5000 spent on your card.");
    }

    @Test
    public void getRewardIsAnOffer() {
        ignored("Get a reward for Rs 5000 spent on your card.",
                "Get extra rewards for Rs 5000 spent on your card.");
    }

    @Test
    public void getOffIsAnOffer() {
        ignored("Get 200 off when Rs 5000 is spent on your card.");
    }

    @Test
    public void getFlatIsAnOffer() {
        ignored("Get a flat 200 back when Rs 5000 is spent on your card.");
    }

    // Withdrawal and Txn wording (find_063).

    @Test
    public void atmWithdrawalAndTxnAreDebits() {
        debit("ATM withdrawal of Rs 2000 from A/c XX1234", 200000, "ATM");
        debit("Txn Rs.500.00 On HDFC Bank Card 1234 At AMAZON by UPI", 50000, "AMAZON");
        debit("TXN of INR 500 on HDFC Bank Card 1234 at AMAZON", 50000, "AMAZON");
    }

    @Test
    public void excludedWithdrawalsAndTxns() {
        ignored("123456 is the OTP for Txn of Rs 500.00 on HDFC Bank Card 1234 at AMAZON",
                "Txn of Rs 500.00 on HDFC Bank Card 1234 at AMAZON declined",
                "ATM withdrawal of Rs 2000 from A/c XX1234 failed",
                "Upcoming withdrawal of Rs 2000 from A/c XX1234",
                "Upcoming ATM withdrawal of Rs 2000 from A/c XX1234",
                "Enjoy free ATM withdrawal of Rs 2000 with your new card");
    }

    @Test
    public void nounPhrasesNeedAnAccountOrCardNumber() {
        ignored("Purchase of Rs 750 at DMART",
                "Withdrawal of Rs 750 is free with your card",
                "Txn of Rs 750 at DMART");
    }

    @Test
    public void txnMoneyComingInOrStillToHappen() {
        debit("UPI Txn of Rs 500 from A/c XX1234", 50000, "");
        ignored("UPI Txn of Rs 500 received in A/c XX1234",
                "Txn of Rs 500 credited to A/c XX1234",
                "Txn of Rs 500 on Card x4321 will be debited tomorrow");
    }

    // One sample per verb, with no other debit verb in it (find_068).

    @Test
    public void deducted() {
        debit("Rs 500 deducted from A/c XX1234 towards NETFLIX", 50000, "NETFLIX");
    }

    @Test
    public void charged() {
        debit("Rs 199 charged on Card x4321 at SPOTIFY", 19900, "SPOTIFY");
    }

    @Test
    public void usedFor() {
        debit("Card x4321 used for Rs 300 at BIGBASKET", 30000, "BIGBASKET");
    }

    @Test
    public void usedAt() {
        debit("Your Card x4321 was used at ZOMATO for Rs 450", 45000, "ZOMATO");
    }

    @Test
    public void debitOf() {
        debit("Debit of Rs 649 from A/c XX1234 towards NETFLIX", 64900, "NETFLIX");
    }

    @Test
    public void purchaseOf() {
        debit("Purchase of Rs 750 at DMART on Card x4321", 75000, "DMART");
    }

    // Each request wording is the only difference from a control (find_069).

    @Test
    public void hasRequestedAloneRejects() {
        ignored("RAHUL has requested money: Rs 500 paid from A/c XX1234 on approval");
        debit("RAHUL money: Rs 500 paid from A/c XX1234 on approval", 50000, "");
    }

    @Test
    public void isRequestingAloneRejects() {
        ignored("RAHUL is requesting money: Rs 500 paid from A/c XX1234 on approval");
        debit("RAHUL money: Rs 500 paid from A/c XX1234 on approval", 50000, "");
    }

    @Test
    public void collectRequestAloneRejects() {
        ignored("UPI collect request from RAHUL: Rs 500 paid from A/c XX1234 on approval");
        debit("UPI from RAHUL: Rs 500 paid from A/c XX1234 on approval", 50000, "");
    }

    // The amount nearest the verb (find_070).

    @Test
    public void otherAmountBeforeTheDebit() {
        debit("Cashback of Rs 10 earned, Rs 500 spent at DMART", 50000, "DMART");
    }

    @Test
    public void otherAmountAfterTheDebit() {
        debit("Rs 500 spent at DMART, cashback of Rs 10 earned", 50000, "DMART");
    }
}
