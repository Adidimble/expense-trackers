package acceptance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.AlertDialog;
import android.app.Application;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.text.InputType;
import android.view.View;
import android.widget.Adapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;

import dev.minifactory.expensetrackers.EditExpenseActivity;
import dev.minifactory.expensetrackers.ExpenseStore;
import dev.minifactory.expensetrackers.InboxScanner;
import dev.minifactory.expensetrackers.MainActivity;
import dev.minifactory.expensetrackers.R;
import dev.minifactory.expensetrackers.SmsImporter;
import dev.minifactory.expensetrackers.SmsReceiver;
import dev.minifactory.expensetrackers.core.Category;
import dev.minifactory.expensetrackers.core.Expense;
import dev.minifactory.expensetrackers.core.ParsedDebit;
import dev.minifactory.expensetrackers.core.Source;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
public class AppAcceptanceTest {
    private static final String BANK = "VM-HDFCBK";
    private static final String UPI = "Rs.250.00 debited from A/c XX1234 on 12-01-26 to VPA "
            + "swiggy@icici. UPI Ref 601234567890";
    private static final String CARD =
            "INR 1,499.00 spent on HDFC Bank Card x4321 at AMAZON on 2026-01-12";
    private static final String OTP =
            "123456 is your OTP for txn of Rs 250.00 at AMAZON on card x4321. Do not share it.";
    private static final long SENT = 1768212000000L;

    private Application app;
    private final List<ExpenseStore> stores = new ArrayList<>();

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        FakeSmsProvider.ROWS.clear();
    }

    @After
    public void tearDown() {
        for (ExpenseStore s : stores) {
            s.close();
        }
    }

    // ---- helpers ----

    private ExpenseStore store() {
        ExpenseStore s = new ExpenseStore(app);
        stores.add(s);
        return s;
    }

    private static void idle() {
        ShadowLooper.idleMainLooper();
    }

    private static ActivityController<MainActivity> main() {
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        idle();
        return c;
    }

    private static void reopen(ActivityController<MainActivity> c) {
        c.pause().resume();
        idle();
    }

    private ActivityController<EditExpenseActivity> edit(long id) {
        Intent i = new Intent(app, EditExpenseActivity.class)
                .putExtra(EditExpenseActivity.EXTRA_EXPENSE_ID, id);
        ActivityController<EditExpenseActivity> c =
                Robolectric.buildActivity(EditExpenseActivity.class, i).setup();
        idle();
        return c;
    }

    private static void click(android.app.Activity a, int id) {
        a.findViewById(id).performClick();
        idle();
    }

    /** Sets raw text, bypassing any keyboard filter, so that validation itself is exercised. */
    private static void type(android.app.Activity a, int id, String text) {
        EditText field = a.findViewById(id);
        field.setInputType(InputType.TYPE_CLASS_TEXT);
        field.setText(text);
    }

    private static String text(android.app.Activity a, int id) {
        return ((TextView) a.findViewById(id)).getText().toString();
    }

    private static Adapter adapter(MainActivity a) {
        Adapter adapter = ((ListView) a.findViewById(R.id.expense_list)).getAdapter();
        assertNotNull("expense list has no adapter", adapter);
        return adapter;
    }

    private static Expense item(MainActivity a, int position) {
        return (Expense) adapter(a).getItem(position);
    }

    private static View row(MainActivity a, int position) {
        return adapter(a).getView(position, null, (ListView) a.findViewById(R.id.expense_list));
    }

    private static String rowText(View row, int id) {
        return ((TextView) row.findViewById(id)).getText().toString();
    }

    private static void assertTotal(MainActivity a, String formatted) {
        String shown = text(a, R.id.month_total);
        assertTrue("total was '" + shown + "', expected " + formatted, shown.contains(formatted));
    }

    private static void pickDate(android.app.Activity a, int buttonId, LocalDate date) {
        click(a, buttonId);
        Dialog d = ShadowDialog.getLatestDialog();
        assertTrue("date picker not shown", d instanceof DatePickerDialog && d.isShowing());
        DatePickerDialog picker = (DatePickerDialog) d;
        picker.updateDate(date.getYear(), date.getMonthValue() - 1, date.getDayOfMonth());
        picker.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        idle();
    }

    private static LocalDate dateOf(long millis) {
        return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private static long startOfMonth(int monthsFromNow) {
        return YearMonth.now().plusMonths(monthsFromNow).atDay(1)
                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 1000;
    }

    private static Expense manual(long amount, String merchant, Category category, long when) {
        return new Expense(0, amount, merchant, category, when, Source.MANUAL);
    }

    private static void assertExpense(Expense e, long amount, String merchant, Category category,
                                      long when, Source source) {
        assertNotNull(e);
        assertEquals(amount, e.amountMinor());
        assertEquals(merchant, e.merchant());
        assertEquals(category, e.category());
        assertEquals(when, e.occurredAtMillis());
        assertEquals(source, e.source());
    }

    private static void registerInbox() {
        Robolectric.buildContentProvider(FakeSmsProvider.class).create("sms");
    }

    private static void inbox(String address, String body, long dateSent, long date) {
        FakeSmsProvider.ROWS.add(new Object[] {
                (long) FakeSmsProvider.ROWS.size() + 1, date, dateSent, body, address});
    }

    private int scan(ExpenseStore s) {
        return InboxScanner.scan(app.getContentResolver(), s);
    }

    private static void awaitCount(MainActivity a, int count) throws InterruptedException {
        long deadline = System.nanoTime() + 5_000_000_000L;
        while (System.nanoTime() < deadline) {
            idle();
            Adapter adapter = ((ListView) a.findViewById(R.id.expense_list)).getAdapter();
            if (adapter != null && adapter.getCount() == count) {
                return;
            }
            Thread.sleep(20);
        }
        assertEquals(count, adapter(a).getCount());
    }

    // ---- SMS PDU construction (SMS-DELIVER, UCS-2 body) ----

    private static int swappedBcd(int v) {
        return ((v % 10) << 4) | (v / 10);
    }

    private static void writeAddress(ByteArrayOutputStream out, String sender) {
        if (sender.startsWith("+")) {
            String digits = sender.substring(1);
            out.write(digits.length());
            out.write(0x91);
            for (int i = 0; i < digits.length(); i += 2) {
                int low = digits.charAt(i) - '0';
                int high = i + 1 < digits.length() ? digits.charAt(i + 1) - '0' : 0xF;
                out.write((high << 4) | low);
            }
            return;
        }
        // Upper-case letters, digits and '-' have the same codes in the GSM 7-bit alphabet.
        int bits = sender.length() * 7;
        byte[] packed = new byte[(bits + 7) / 8];
        for (int i = 0; i < bits; i++) {
            if (((sender.charAt(i / 7) >> (i % 7)) & 1) != 0) {
                packed[i / 8] |= (byte) (1 << (i % 8));
            }
        }
        out.write((bits + 3) / 4);
        out.write(0xD0);
        out.write(packed, 0, packed.length);
    }

    private static byte[] pdu(String sender, String part, long sentAt, int total, int seq) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(0x00);
        out.write(total > 1 ? 0x44 : 0x04);
        writeAddress(out, sender);
        out.write(0x00);
        out.write(0x08);
        ZonedDateTime t = Instant.ofEpochMilli(sentAt).atZone(ZoneOffset.UTC);
        for (int v : new int[] {t.getYear() % 100, t.getMonthValue(), t.getDayOfMonth(),
                t.getHour(), t.getMinute(), t.getSecond()}) {
            out.write(swappedBcd(v));
        }
        out.write(0x00);
        byte[] body = part.getBytes(StandardCharsets.UTF_16BE);
        out.write(body.length + (total > 1 ? 6 : 0));
        if (total > 1) {
            for (int v : new int[] {0x05, 0x00, 0x03, 0x2A, total, seq}) {
                out.write(v);
            }
        }
        out.write(body, 0, body.length);
        return out.toByteArray();
    }

    /** Delivers a message to the receiver, split into parts as a long SMS would be. */
    private void receive(String sender, String body, long sentAt) {
        int size = body.length() <= 70 ? 70 : 67;
        int total = (body.length() + size - 1) / size;
        Object[] pdus = new Object[total];
        for (int i = 0; i < total; i++) {
            String part = body.substring(i * size, Math.min(body.length(), (i + 1) * size));
            pdus[i] = pdu(sender, part, sentAt, total, i + 1);
        }
        Intent intent = new Intent("android.provider.Telephony.SMS_RECEIVED");
        intent.putExtra("pdus", pdus);
        intent.putExtra("format", "3gpp");
        new SmsReceiver().onReceive(app, intent);
        idle();
    }

    // ---- AC-1, AC-2 ----

    @Test
    public void test_AC_1_launcher_opens_main_screen_with_form_and_list() throws Exception {
        PackageManager pm = app.getPackageManager();
        Intent launch = pm.getLaunchIntentForPackage(app.getPackageName());
        assertNotNull(launch);
        assertEquals(MainActivity.class.getName(), launch.getComponent().getClassName());
        ApplicationInfo info = pm.getApplicationInfo(app.getPackageName(), 0);
        assertEquals("Expense Trackers", pm.getApplicationLabel(info).toString());
        assertEquals(26, info.minSdkVersion);

        MainActivity a = main().get();
        for (int id : new int[] {R.id.amount_input, R.id.merchant_input, R.id.category_spinner,
                R.id.date_button, R.id.save_button, R.id.month_total}) {
            assertNotNull(a.findViewById(id));
            assertEquals(View.VISIBLE, a.findViewById(id).getVisibility());
        }
        assertEquals(0, adapter(a).getCount());
        assertEquals(Category.values().length,
                ((Spinner) a.findViewById(R.id.category_spinner)).getAdapter().getCount());
        assertTotal(a, "\u20B90.00");
    }

    @Test
    public void test_AC_2_only_sms_permissions_and_no_runtime_dependency_but_core() throws Exception {
        // The working-screen check keeps this from passing on an app that does nothing.
        assertEquals(0, adapter(main().get()).getCount());

        PackageInfo info = app.getPackageManager()
                .getPackageInfo(app.getPackageName(), PackageManager.GET_PERMISSIONS);
        assertEquals(new HashSet<>(Arrays.asList(Manifest.permission.READ_SMS,
                        Manifest.permission.RECEIVE_SMS)),
                new HashSet<>(Arrays.asList(info.requestedPermissions)));

        // The app module's script, whether tests run from the repository root or from app/.
        File gradle = new File("app/build.gradle");
        if (!gradle.isFile()) {
            gradle = new File("build.gradle");
        }
        String script = new String(Files.readAllBytes(gradle.toPath()), StandardCharsets.UTF_8);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                "(?m)(?:^|[{;])\\s*(\\w*(?:[Ii]mplementation|[Aa]pi|[Cc]ompileOnly|[Rr]untimeOnly"
                        + "|[Aa]nnotationProcessor))\\b\\s*(\\(?[^\\n;}]*)").matcher(script);
        List<String> runtime = new ArrayList<>();
        while (m.find()) {
            if (!m.group(1).startsWith("test") && !m.group(1).startsWith("androidTest")) {
                runtime.add(m.group(2).replaceAll("[\\s()'\"]", ""));
            }
        }
        assertEquals(Arrays.asList("project:core"), runtime);
    }

    // ---- AC-3, AC-4 ----

    @Test
    public void test_AC_3_save_adds_expense_dated_now_and_clears_fields() {
        MainActivity a = main().get();
        long before = System.currentTimeMillis();
        type(a, R.id.amount_input, "250");
        type(a, R.id.merchant_input, "Tea stall");
        ((Spinner) a.findViewById(R.id.category_spinner)).setSelection(Category.FOOD.ordinal());
        click(a, R.id.save_button);
        long after = System.currentTimeMillis();

        List<Expense> all = store().all();
        assertEquals(1, all.size());
        Expense e = all.get(0);
        assertEquals(25000L, e.amountMinor());
        assertEquals("Tea stall", e.merchant());
        assertEquals(Category.FOOD, e.category());
        assertEquals(Source.MANUAL, e.source());
        assertTrue(e.occurredAtMillis() >= before - 60_000 && e.occurredAtMillis() <= after + 60_000);

        assertEquals(1, adapter(a).getCount());
        View row = row(a, 0);
        assertTrue(rowText(row, R.id.row_amount).contains("250"));
        assertTrue(rowText(row, R.id.row_merchant).contains("Tea stall"));
        assertFalse(rowText(row, R.id.row_category).isEmpty());
        assertFalse(rowText(row, R.id.row_date).isEmpty());
        assertEquals(View.GONE, row.findViewById(R.id.row_source).getVisibility());
        assertTotal(a, "\u20B9250.00");
        assertEquals("", text(a, R.id.amount_input));
        assertEquals("", text(a, R.id.merchant_input));
    }

    @Test
    public void test_AC_3_blank_merchant_is_allowed_and_total_accumulates() {
        MainActivity a = main().get();
        type(a, R.id.amount_input, "0.01");
        click(a, R.id.save_button);
        type(a, R.id.amount_input, "100.50");
        click(a, R.id.save_button);
        assertEquals(2, adapter(a).getCount());
        assertEquals("", item(a, 0).merchant());
        assertTotal(a, "\u20B9100.51");
    }

    @Test
    public void test_AC_3_picked_date_is_used_and_old_date_is_not_in_month_total() {
        MainActivity a = main().get();
        LocalDate picked = LocalDate.of(2020, 3, 15);
        pickDate(a, R.id.date_button, picked);
        type(a, R.id.amount_input, "75");
        click(a, R.id.save_button);
        List<Expense> all = store().all();
        assertEquals(1, all.size());
        assertEquals(picked, dateOf(all.get(0).occurredAtMillis()));
        assertEquals(1, adapter(a).getCount());
        assertTotal(a, "\u20B90.00");
    }

    @Test
    public void test_AC_4_invalid_amount_shows_error_and_saves_nothing() {
        MainActivity a = main().get();
        EditText amount = a.findViewById(R.id.amount_input);
        for (String bad : new String[] {"", "0", "0.00", "-5", "abc", "1.234"}) {
            type(a, R.id.amount_input, bad);
            amount.setError(null);
            click(a, R.id.save_button);
            assertNotNull("no error for '" + bad + "'", amount.getError());
            assertEquals(bad, 0, store().all().size());
            assertEquals(bad, 0, adapter(a).getCount());
        }
    }

    // ---- AC-5, AC-6 ----

    @Test
    public void test_AC_5_lists_all_newest_first_and_totals_current_month() {
        ExpenseStore s = store();
        s.add(manual(500, "last month", Category.OTHER, startOfMonth(-1)));
        s.add(manual(12345678, "this month", Category.BILLS, startOfMonth(0)));
        s.add(manual(700, "last year", Category.OTHER, startOfMonth(-12)));
        MainActivity a = main().get();
        assertEquals(3, adapter(a).getCount());
        assertEquals("this month", item(a, 0).merchant());
        assertEquals("last month", item(a, 1).merchant());
        assertEquals("last year", item(a, 2).merchant());
        assertTotal(a, "\u20B91,23,456.78");
    }

    @Test
    public void test_AC_6_saved_expenses_survive_reopening() {
        ExpenseStore first = store();
        long a = first.add(new Expense(999, 25000, "O'Brien; --", Category.HEALTH, SENT, Source.MANUAL));
        long b = first.add(new Expense(999, Long.MAX_VALUE, "", Category.OTHER, SENT + 5000, Source.SMS));
        assertTrue(a != b);
        first.close();

        ExpenseStore second = store();
        assertExpense(second.find(a), 25000, "O'Brien; --", Category.HEALTH, SENT, Source.MANUAL);
        assertExpense(second.find(b), Long.MAX_VALUE, "", Category.OTHER, SENT + 5000, Source.SMS);
        assertEquals(2, second.all().size());
        assertEquals(b, second.all().get(0).id());
        assertNull(second.find(a + b + 100));
    }

    @Test
    public void test_AC_6_reopened_screen_shows_expense_added_before() {
        ActivityController<MainActivity> c = main();
        type(c.get(), R.id.amount_input, "42");
        type(c.get(), R.id.merchant_input, "bus");
        click(c.get(), R.id.save_button);
        c.pause().stop().destroy();

        MainActivity again = main().get();
        assertEquals(1, adapter(again).getCount());
        assertEquals(4200L, item(again, 0).amountMinor());
        assertEquals("bus", item(again, 0).merchant());
    }

    // ---- AC-7, AC-8 ----

    @Test
    public void test_AC_7_tapping_a_row_opens_the_edit_screen_for_it() {
        long id = store().add(manual(100, "x", Category.OTHER, startOfMonth(0)));
        MainActivity a = main().get();
        ListView list = a.findViewById(R.id.expense_list);
        list.performItemClick(row(a, 0), 0, adapter(a).getItemId(0));
        idle();
        Intent next = shadowOf(a).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(EditExpenseActivity.class.getName(), next.getComponent().getClassName());
        assertEquals(id, next.getLongExtra(EditExpenseActivity.EXTRA_EXPENSE_ID, -1));
    }

    @Test
    public void test_AC_7_edit_changes_the_same_expense() {
        long id = store().add(manual(10000, "old", Category.FOOD, startOfMonth(0)));
        ActivityController<MainActivity> c = main();
        EditExpenseActivity e = edit(id).get();
        type(e, R.id.edit_amount_input, "345.60");
        type(e, R.id.edit_merchant_input, "new");
        ((Spinner) e.findViewById(R.id.edit_category_spinner)).setSelection(Category.BILLS.ordinal());
        LocalDate picked = LocalDate.of(2020, 3, 15);
        pickDate(e, R.id.edit_date_button, picked);
        click(e, R.id.edit_save_button);

        assertTrue(e.isFinishing());
        List<Expense> all = store().all();
        assertEquals(1, all.size());
        Expense saved = all.get(0);
        assertEquals(id, saved.id());
        assertEquals(34560L, saved.amountMinor());
        assertEquals("new", saved.merchant());
        assertEquals(Category.BILLS, saved.category());
        assertEquals(picked, dateOf(saved.occurredAtMillis()));

        reopen(c);
        assertEquals(1, adapter(c.get()).getCount());
        assertEquals(34560L, item(c.get(), 0).amountMinor());
        assertTotal(c.get(), "\u20B90.00");
    }

    @Test
    public void test_AC_7_changing_only_the_amount_keeps_everything_else() {
        long when = startOfMonth(0);
        long id = store().add(new Expense(0, 10000, "shop", Category.SHOPPING, when, Source.SMS));
        ActivityController<MainActivity> c = main();
        EditExpenseActivity e = edit(id).get();
        type(e, R.id.edit_amount_input, "200");
        click(e, R.id.edit_save_button);
        assertExpense(store().find(id), 20000, "shop", Category.SHOPPING, when, Source.SMS);
        reopen(c);
        assertTotal(c.get(), "\u20B9200.00");
    }

    @Test
    public void test_AC_7_invalid_edit_shows_error_and_changes_nothing() {
        long when = startOfMonth(0);
        long id = store().add(manual(10000, "keep", Category.FOOD, when));
        EditExpenseActivity e = edit(id).get();
        EditText amount = e.findViewById(R.id.edit_amount_input);
        for (String bad : new String[] {"", "0", "-5", "abc", "1.234"}) {
            type(e, R.id.edit_amount_input, bad);
            amount.setError(null);
            click(e, R.id.edit_save_button);
            assertNotNull("no error for '" + bad + "'", amount.getError());
            assertFalse(e.isFinishing());
            assertExpense(store().find(id), 10000, "keep", Category.FOOD, when, Source.MANUAL);
        }
    }

    @Test
    public void test_AC_8_confirmed_delete_removes_expense_and_reduces_total() {
        ExpenseStore s = store();
        long doomed = s.add(manual(30000, "doomed", Category.OTHER, startOfMonth(0)));
        long kept = s.add(manual(5000, "kept", Category.OTHER, startOfMonth(0)));
        ActivityController<MainActivity> c = main();
        assertTotal(c.get(), "\u20B9350.00");

        EditExpenseActivity e = edit(doomed).get();
        click(e, R.id.edit_delete_button);
        Dialog dialog = ShadowDialog.getLatestDialog();
        assertTrue(dialog instanceof AlertDialog && dialog.isShowing());
        assertNotNull("deleted before confirmation", s.find(doomed));
        ((AlertDialog) dialog).getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        idle();

        assertTrue(e.isFinishing());
        assertNull(s.find(doomed));
        assertNotNull(s.find(kept));
        reopen(c);
        assertEquals(1, adapter(c.get()).getCount());
        assertEquals("kept", item(c.get(), 0).merchant());
        assertTotal(c.get(), "\u20B950.00");
    }

    // ---- AC-9 ----

    @Test
    public void test_AC_9_received_debit_is_recorded_and_marked_on_resume() {
        ActivityController<MainActivity> c = main();
        receive(BANK, UPI, SENT);
        List<Expense> all = store().all();
        assertEquals(1, all.size());
        assertExpense(all.get(0), 25000, "swiggy@icici", Category.OTHER, SENT, Source.SMS);

        reopen(c);
        assertEquals(1, adapter(c.get()).getCount());
        View row = row(c.get(), 0);
        assertEquals(View.VISIBLE, row.findViewById(R.id.row_source).getVisibility());
        assertTrue(rowText(row, R.id.row_merchant).contains("swiggy@icici"));
    }

    @Test
    public void test_AC_9_manifest_receiver_is_protected_and_non_debits_add_nothing() {
        List<ResolveInfo> found = app.getPackageManager().queryBroadcastReceivers(
                new Intent("android.provider.Telephony.SMS_RECEIVED"), 0);
        assertEquals(1, found.size());
        assertEquals(SmsReceiver.class.getName(), found.get(0).activityInfo.name);
        assertTrue(found.get(0).activityInfo.exported);
        assertEquals("android.permission.BROADCAST_SMS", found.get(0).activityInfo.permission);

        receive(BANK, OTP, SENT);
        receive("+919876543210", UPI, SENT);
        assertEquals(0, store().all().size());
    }

    @Test
    public void test_AC_9_importer_reports_whether_it_added() {
        ExpenseStore s = store();
        assertTrue(SmsImporter.process(s, BANK, CARD, SENT));
        assertFalse(SmsImporter.process(s, BANK, OTP, SENT));
        assertEquals(1, s.all().size());
        assertExpense(s.all().get(0), 149900, "AMAZON", Category.OTHER, SENT, Source.SMS);
    }

    // ---- AC-12 ----

    @Test
    public void test_AC_12_scan_adds_only_debits_and_returns_the_count() {
        registerInbox();
        inbox(BANK, UPI, SENT, SENT + 30_000);
        inbox(BANK, OTP, SENT + 1000, SENT + 1000);
        inbox("+919876543210", UPI, SENT + 2000, SENT + 2000);
        inbox(BANK, CARD, 0, SENT + 60_000);
        ExpenseStore s = store();
        assertEquals(2, scan(s));
        List<Expense> all = s.all();
        assertEquals(2, all.size());
        assertExpense(all.get(0), 149900, "AMAZON", Category.OTHER, SENT + 60_000, Source.SMS);
        assertExpense(all.get(1), 25000, "swiggy@icici", Category.OTHER, SENT, Source.SMS);
    }

    @Test
    public void test_AC_12_empty_inbox_adds_nothing() {
        registerInbox();
        ExpenseStore s = store();
        assertEquals(0, scan(s));
        assertEquals(0, s.all().size());
    }

    @Test
    public void test_AC_12_scan_button_with_permission_scans_and_lists() throws Exception {
        registerInbox();
        inbox(BANK, UPI, SENT, SENT);
        shadowOf(app).grantPermissions(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS);
        MainActivity a = main().get();
        click(a, R.id.scan_sms_button);
        awaitCount(a, 1);
        assertEquals(Source.SMS, item(a, 0).source());
    }

    @Test
    public void test_AC_12_scan_button_requests_permission_then_scans_when_granted() throws Exception {
        registerInbox();
        inbox(BANK, UPI, SENT, SENT);
        MainActivity a = main().get();
        assertNull("asked at launch", shadowOf(a).getLastRequestedPermission());
        click(a, R.id.scan_sms_button);
        ShadowActivity.PermissionsRequest request = shadowOf(a).getLastRequestedPermission();
        assertNotNull(request);
        assertEquals(MainActivity.REQUEST_SMS, request.requestCode);
        assertEquals(new HashSet<>(Arrays.asList(Manifest.permission.READ_SMS,
                        Manifest.permission.RECEIVE_SMS)),
                new HashSet<>(Arrays.asList(request.requestedPermissions)));

        shadowOf(app).grantPermissions(request.requestedPermissions);
        a.onRequestPermissionsResult(request.requestCode, request.requestedPermissions,
                new int[] {PackageManager.PERMISSION_GRANTED, PackageManager.PERMISSION_GRANTED});
        awaitCount(a, 1);
    }

    // ---- AC-13 ----

    @Test
    public void test_AC_13_repeating_the_scan_adds_nothing() {
        registerInbox();
        inbox(BANK, UPI, SENT, SENT);
        ExpenseStore s = store();
        assertEquals(1, scan(s));
        assertEquals(0, scan(s));
        assertEquals(1, s.all().size());
    }

    @Test
    public void test_AC_13_scan_after_live_arrival_adds_nothing() {
        receive(BANK, UPI, SENT);
        registerInbox();
        inbox(BANK, UPI, SENT + 400, SENT + 9000);
        ExpenseStore s = store();
        assertEquals(0, scan(s));
        assertEquals(1, s.all().size());
    }

    @Test
    public void test_AC_13_edited_or_deleted_expense_is_not_added_again() {
        registerInbox();
        inbox(BANK, UPI, SENT, SENT);
        ExpenseStore s = store();
        assertEquals(1, scan(s));
        Expense e = s.all().get(0);
        assertTrue(s.update(new Expense(e.id(), 1, "changed", Category.FOOD, SENT + 5000, Source.SMS)));
        assertEquals(0, scan(s));
        assertEquals(1, s.all().size());
        assertTrue(s.delete(e.id()));
        assertEquals(0, scan(s));
        assertEquals(0, s.all().size());
    }

    @Test
    public void test_AC_13_store_rejects_a_processed_key_even_after_delete() {
        ExpenseStore s = store();
        ParsedDebit debit = new ParsedDebit(100, "m", SENT);
        assertTrue(s.addFromSms(debit, "key-1"));
        assertFalse(s.addFromSms(debit, "key-1"));
        assertTrue(s.delete(s.all().get(0).id()));
        assertFalse(s.addFromSms(debit, "key-1"));
        assertEquals(0, s.all().size());
    }

    @Test
    public void test_AC_13_identical_text_a_second_apart_is_two_expenses() {
        registerInbox();
        inbox(BANK, UPI, SENT, SENT);
        inbox(BANK, UPI, SENT + 1000, SENT + 1000);
        ExpenseStore s = store();
        assertEquals(2, scan(s));
        assertEquals(2, s.all().size());
    }

    // ---- AC-14 ----

    @Test
    public void test_AC_14_refusal_shows_message_and_manual_use_still_works() {
        ActivityController<MainActivity> c = main();
        MainActivity a = c.get();
        a.onRequestPermissionsResult(MainActivity.REQUEST_SMS,
                new String[] {Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS},
                new int[] {PackageManager.PERMISSION_DENIED, PackageManager.PERMISSION_DENIED});
        idle();
        TextView status = a.findViewById(R.id.sms_status);
        assertEquals(View.VISIBLE, status.getVisibility());
        assertEquals(app.getString(R.string.sms_permission_denied), status.getText().toString());

        type(a, R.id.amount_input, "10");
        click(a, R.id.save_button);
        assertEquals(1, adapter(a).getCount());
        long id = item(a, 0).id();

        EditExpenseActivity e = edit(id).get();
        type(e, R.id.edit_amount_input, "20");
        click(e, R.id.edit_save_button);
        assertEquals(2000L, store().find(id).amountMinor());

        EditExpenseActivity again = edit(id).get();
        click(again, R.id.edit_delete_button);
        ((AlertDialog) ShadowDialog.getLatestDialog())
                .getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        idle();
        reopen(c);
        assertEquals(0, adapter(a).getCount());
    }

    /** Stands in for the system SMS provider. Columns are deliberately not in query order. */
    public static class FakeSmsProvider extends ContentProvider {
        static final List<Object[]> ROWS = new ArrayList<>();

        @Override
        public boolean onCreate() {
            return true;
        }

        @Override
        public Cursor query(Uri uri, String[] projection, String selection, String[] args,
                            String sortOrder) {
            MatrixCursor cursor =
                    new MatrixCursor(new String[] {"_id", "date", "date_sent", "body", "address"});
            for (Object[] row : ROWS) {
                cursor.addRow(row);
            }
            return cursor;
        }

        @Override
        public String getType(Uri uri) {
            return null;
        }

        @Override
        public Uri insert(Uri uri, ContentValues values) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int delete(Uri uri, String selection, String[] args) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int update(Uri uri, ContentValues values, String selection, String[] args) {
            throw new UnsupportedOperationException();
        }
    }
}
