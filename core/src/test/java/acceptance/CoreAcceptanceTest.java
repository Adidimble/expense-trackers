package acceptance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import dev.minifactory.expensetrackers.core.Category;
import dev.minifactory.expensetrackers.core.Expense;
import dev.minifactory.expensetrackers.core.ExpenseMath;
import dev.minifactory.expensetrackers.core.Money;
import dev.minifactory.expensetrackers.core.ParsedDebit;
import dev.minifactory.expensetrackers.core.SmsKey;
import dev.minifactory.expensetrackers.core.SmsParser;
import dev.minifactory.expensetrackers.core.Source;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.Test;

public class CoreAcceptanceTest {
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final String BANK = "VM-HDFCBK";
    private static final long SENT = 1768212000000L;

    private static long at(int y, int mo, int d, int h, int mi, ZoneId zone) {
        return LocalDateTime.of(y, mo, d, h, mi).atZone(zone).toInstant().toEpochMilli();
    }

    private static Expense expense(long id, long amount, long when) {
        return new Expense(id, amount, "m" + id, Category.OTHER, when, Source.MANUAL);
    }

    private static void assertDebit(String body, long amount, String merchant) {
        Optional<ParsedDebit> parsed = SmsParser.parse(BANK, body, SENT);
        assertTrue("expected an expense: " + body, parsed.isPresent());
        assertEquals(body, amount, parsed.get().amountMinor());
        assertEquals(body, merchant, parsed.get().merchant());
        assertEquals(body, SENT, parsed.get().occurredAtMillis());
    }

    private static void assertIgnored(String sender, String... bodies) {
        for (String body : bodies) {
            assertFalse("expected no expense from " + sender + ": " + body,
                    SmsParser.parse(sender, body, SENT).isPresent());
        }
    }

    // AC-3: the values of an expense

    @Test
    public void test_AC_3_expense_keeps_its_values() {
        Expense e = new Expense(7, 25000, "tea", Category.FOOD, SENT, Source.MANUAL);
        assertEquals(7L, e.id());
        assertEquals(25000L, e.amountMinor());
        assertEquals("tea", e.merchant());
        assertEquals(Category.FOOD, e.category());
        assertEquals(SENT, e.occurredAtMillis());
        assertEquals(Source.MANUAL, e.source());
    }

    @Test
    public void test_AC_3_categories_are_the_fixed_list_in_order() {
        ParsedDebit anchor = new ParsedDebit(1, "", SENT);
        assertEquals(1L, anchor.amountMinor());
        assertEquals(Arrays.asList("FOOD", "GROCERIES", "TRANSPORT", "SHOPPING", "BILLS", "HEALTH",
                "ENTERTAINMENT", "OTHER"), Arrays.asList(Arrays.stream(Category.values())
                .map(Enum::name).toArray(String[]::new)));
    }

    @Test
    public void test_AC_3_valid_amounts_parse_to_paise() {
        assertEquals(25000L, Money.parseMinor("250"));
        assertEquals(25050L, Money.parseMinor("250.5"));
        assertEquals(25005L, Money.parseMinor("250.05"));
        assertEquals(1L, Money.parseMinor("0.01"));
        assertEquals(149900L, Money.parseMinor("1,499.00"));
        assertEquals(12345678L, Money.parseMinor("1,23,456.78"));
        assertEquals(Long.MAX_VALUE, Money.parseMinor("92233720368547758.07"));
    }

    // AC-4: invalid amounts

    @Test
    public void test_AC_4_empty_or_null_amount_is_rejected() {
        assertThrows(IllegalArgumentException.class, () -> Money.parseMinor(""));
        assertThrows(IllegalArgumentException.class, () -> Money.parseMinor(null));
    }

    @Test
    public void test_AC_4_zero_and_negative_amounts_are_rejected() {
        for (String text : new String[] {"0", "0.00", "-1", "-250.00"}) {
            assertThrows(text, IllegalArgumentException.class, () -> Money.parseMinor(text));
        }
    }

    @Test
    public void test_AC_4_non_numbers_are_rejected() {
        for (String text : new String[] {"abc", "12abc", "1.2.3", ".", ","}) {
            assertThrows(text, IllegalArgumentException.class, () -> Money.parseMinor(text));
        }
    }

    @Test
    public void test_AC_4_more_than_two_decimals_is_rejected() {
        for (String text : new String[] {"1.234", "0.001"}) {
            assertThrows(text, IllegalArgumentException.class, () -> Money.parseMinor(text));
        }
    }

    @Test
    public void test_AC_4_overflow_is_rejected() {
        for (String text : new String[] {"92233720368547758.08", "999999999999999999999"}) {
            assertThrows(text, IllegalArgumentException.class, () -> Money.parseMinor(text));
        }
    }

    // AC-5: formatting, ordering and month total

    @Test
    public void test_AC_5_format_uses_rupees_with_indian_grouping() {
        assertEquals("\u20B91,23,456.78", Money.format(12345678L));
        assertEquals("\u20B9250.00", Money.format(25000L));
        assertEquals("\u20B90.00", Money.format(0L));
        assertEquals("\u20B90.05", Money.format(5L));
        assertEquals("\u20B91,000.00", Money.format(100000L));
        assertEquals("\u20B999,999.99", Money.format(9999999L));
        assertEquals("\u20B91,00,000.00", Money.format(10000000L));
        assertEquals("\u20B91,23,45,678.90", Money.format(1234567890L));
    }

    @Test
    public void test_AC_5_month_total_sums_only_that_month_and_year() {
        List<Expense> list = Arrays.asList(
                expense(1, 100, at(2026, 1, 1, 0, 0, IST)),
                expense(2, 200, at(2026, 1, 31, 23, 59, IST)),
                expense(3, 400, at(2025, 12, 31, 23, 59, IST)),
                expense(4, 800, at(2026, 2, 1, 0, 0, IST)),
                expense(5, 1600, at(2025, 1, 15, 12, 0, IST)));
        assertEquals(300L, ExpenseMath.monthTotal(list, YearMonth.of(2026, 1), IST));
    }

    @Test
    public void test_AC_5_month_total_follows_the_given_time_zone() {
        List<Expense> list = Collections.singletonList(expense(1, 500, at(2026, 2, 1, 2, 0, IST)));
        assertEquals(500L, ExpenseMath.monthTotal(list, YearMonth.of(2026, 2), IST));
        assertEquals(0L, ExpenseMath.monthTotal(list, YearMonth.of(2026, 2), ZoneId.of("UTC")));
        assertEquals(500L, ExpenseMath.monthTotal(list, YearMonth.of(2026, 1), ZoneId.of("UTC")));
    }

    @Test
    public void test_AC_5_month_total_of_nothing_is_zero() {
        assertEquals(0L, ExpenseMath.monthTotal(new ArrayList<>(), YearMonth.of(2026, 1), IST));
    }

    @Test
    public void test_AC_5_newest_first_returns_a_new_sorted_list() {
        Expense old = expense(1, 1, at(2025, 6, 1, 9, 0, IST));
        Expense mid = expense(2, 2, at(2026, 1, 1, 9, 0, IST));
        Expense young = expense(3, 3, at(2026, 1, 2, 9, 0, IST));
        List<Expense> input = new ArrayList<>(Arrays.asList(mid, old, young));
        List<Expense> sorted = ExpenseMath.newestFirst(input);
        assertEquals(Arrays.asList(young, mid, old), sorted);
        assertEquals(Arrays.asList(mid, old, young), input);
        assertTrue(sorted != input);
        assertTrue(ExpenseMath.newestFirst(new ArrayList<>()).isEmpty());
    }

    // AC-9 / AC-10: debit messages

    @Test
    public void test_AC_9_alphanumeric_sender_debit_has_amount_merchant_and_sent_time() {
        for (String sender : new String[] {"VM-HDFCBK", "AD-ICICIB", "HDFCBK"}) {
            Optional<ParsedDebit> p = SmsParser.parse(sender,
                    "Sent Rs.80.00 From HDFC Bank A/C x1234 To RAMESH TEA STALL On 12/01/26", 12345000L);
            assertTrue(sender, p.isPresent());
            assertEquals(8000L, p.get().amountMinor());
            assertEquals("RAMESH TEA STALL", p.get().merchant());
            assertEquals(12345000L, p.get().occurredAtMillis());
        }
    }

    @Test
    public void test_AC_10_upi_debit_to_vpa() {
        assertDebit("Rs.250.00 debited from A/c XX1234 on 12-01-26 to VPA swiggy@icici. "
                + "UPI Ref 601234567890", 25000L, "swiggy@icici");
    }

    @Test
    public void test_AC_10_card_spend() {
        assertDebit("INR 1,499.00 spent on HDFC Bank Card x4321 at AMAZON on 2026-01-12",
                149900L, "AMAZON");
    }

    @Test
    public void test_AC_10_account_debit_credited_to_another_account() {
        assertDebit("Your A/c X9876 is debited for Rs 500 on 12Jan26 and credited to a/c X1111 "
                + "(UPI Ref no 601234567891)", 50000L, "a/c X1111");
    }

    @Test
    public void test_AC_10_sent_to_named_payee() {
        assertDebit("Sent Rs.80.00 From HDFC Bank A/C x1234 To RAMESH TEA STALL On 12/01/26",
                8000L, "RAMESH TEA STALL");
    }

    @Test
    public void test_AC_10_atm_withdrawal_ignores_available_balance() {
        assertDebit("Rs 2000 withdrawn at ATM from A/c XX1234. Avl Bal Rs 10,500.00",
                200000L, "ATM");
    }

    @Test
    public void test_AC_10_amount_with_indian_grouping() {
        assertDebit("Rs.1,23,456.78 debited from A/c XX1234 on 12-01-26 to VPA shop@ybl. "
                + "UPI Ref 601234567892", 12345678L, "shop@ybl");
    }

    @Test
    public void test_AC_10_foreign_currency_is_ignored() {
        assertIgnored(BANK, "USD 20.00 spent on HDFC Bank Card x4321 at AMAZON on 2026-01-12");
    }

    // AC-11: everything that is not an expense

    @Test
    public void test_AC_11_otp_is_ignored() {
        assertIgnored(BANK,
                "123456 is your OTP for txn of Rs 250.00 at AMAZON on card x4321. Do not share it.",
                "OTP 654321 to debit Rs.500.00 from A/c XX1234. Valid for 10 minutes.");
    }

    @Test
    public void test_AC_11_credit_receipt_and_refund_are_ignored() {
        assertIgnored(BANK,
                "Rs.5,000.00 credited to A/c XX1234 on 12-01-26. UPI Ref 601234567890",
                "You have received Rs 300 from ramesh@okaxis in A/c XX1234",
                "Refund of Rs 499.00 from AMAZON has been credited to your Card x4321");
    }

    @Test
    public void test_AC_11_failed_declined_and_reversed_are_ignored() {
        assertIgnored(BANK,
                "Transaction of Rs 250.00 from A/c XX1234 to VPA swiggy@icici failed.",
                "Your txn of INR 1,499.00 on HDFC Bank Card x4321 at AMAZON was declined.",
                "Rs.250.00 debited from A/c XX1234 has been reversed.");
    }

    @Test
    public void test_AC_11_future_debits_and_due_notices_are_ignored() {
        assertIgnored(BANK,
                "Rs.500.00 will be debited from A/c XX1234 on 15-01-26 towards NETFLIX.",
                "Total amount due on HDFC Bank Card x4321 is Rs 5,000.00. Minimum due Rs 250. "
                        + "Pay by 20-01-26.");
    }

    @Test
    public void test_AC_11_payment_requests_and_mandates_are_ignored() {
        assertIgnored(BANK,
                "swiggy@icici has requested Rs 250.00 from you. On approval your A/c XX1234 "
                        + "will be debited.",
                "UPI mandate of Rs 199.00 for SPOTIFY created successfully on A/c XX1234.");
    }

    @Test
    public void test_AC_11_balance_statement_is_ignored() {
        assertIgnored(BANK, "Avl Bal in A/c XX1234 as on 12-01-26 is Rs 10,500.00");
    }

    @Test
    public void test_AC_11_marketing_is_ignored() {
        assertIgnored(BANK,
                "Get a pre-approved personal loan of Rs 5,00,000 at low interest. Apply now!",
                "Spend Rs 5,000 on your HDFC Bank Card and get Rs 500 cashback. T&C apply.");
    }

    @Test
    public void test_AC_11_sender_without_letters_is_ignored() {
        String debit = "Rs.250.00 debited from A/c XX1234 on 12-01-26 to VPA swiggy@icici. "
                + "UPI Ref 601234567890";
        assertIgnored("+919876543210", debit);
        assertIgnored("9876543210", debit);
        assertIgnored("56767", debit);
    }

    @Test
    public void test_AC_11_empty_and_unrelated_text_is_ignored() {
        assertIgnored(BANK, "", "   ", "Your statement is ready. Visit the branch for details.");
    }

    // AC-13: duplicate key

    @Test
    public void test_AC_13_key_is_sha256_hex_and_stable_within_a_second() {
        String key = SmsKey.of(BANK, "body", SENT);
        assertTrue(key, key.matches("[0-9a-fA-F]{64}"));
        assertEquals(key, SmsKey.of(BANK, "body", SENT));
        assertEquals(key, SmsKey.of(BANK, "body", SENT + 999));
    }

    @Test
    public void test_AC_13_key_differs_by_time_sender_and_body() {
        String key = SmsKey.of(BANK, "body", SENT);
        assertNotEquals(key, SmsKey.of(BANK, "body", SENT + 1000));
        assertNotEquals(key, SmsKey.of(BANK, "body", SENT - 1));
        assertNotEquals(key, SmsKey.of("AD-ICICIB", "body", SENT));
        assertNotEquals(key, SmsKey.of(BANK, "body2", SENT));
    }
}
