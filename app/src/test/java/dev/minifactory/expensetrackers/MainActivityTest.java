package dev.minifactory.expensetrackers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Activity;
import android.app.Application;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.text.Editable;
import android.view.View;
import android.widget.Adapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import dev.minifactory.expensetrackers.core.Category;
import dev.minifactory.expensetrackers.core.Expense;
import dev.minifactory.expensetrackers.core.Source;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

/** The main screen's input, rows, date reset, scan button and landscape layout, and backup. */
@RunWith(RobolectricTestRunner.class)
public class MainActivityTest {
    private static final String BANK = "VM-HDFCBK";
    private static final String UPI = "Rs.250.00 debited from A/c XX1234 on 12-01-26 to VPA "
            + "swiggy@icici. UPI Ref 601234567890";
    private static final String CARD =
            "INR 1,499.00 spent on HDFC Bank Card x4321 at AMAZON on 2026-01-12";
    private static final long SENT = 1768212000000L;

    private Application app;
    private ExpenseStore store;
    private Locale originalLocale;
    private final List<ActivityController<? extends Activity>> screens = new ArrayList<>();

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        store = new ExpenseStore(app);
        originalLocale = Locale.getDefault();
        Locale.setDefault(Locale.US); // the row's date format follows the locale
        FakeSmsProvider.ROWS.clear();
    }

    @After
    public void tearDown() {
        for (ActivityController<? extends Activity> screen : screens) {
            screen.pause().stop().destroy();
        }
        store.close();
        Locale.setDefault(originalLocale);
    }

    // ---- helpers ----

    private static void idle() {
        ShadowLooper.idleMainLooper();
    }

    private MainActivity main() {
        ActivityController<MainActivity> screen =
                Robolectric.buildActivity(MainActivity.class).setup();
        screens.add(screen);
        idle();
        return screen.get();
    }

    private EditExpenseActivity edit(long id) {
        Intent intent = new Intent(app, EditExpenseActivity.class)
                .putExtra(EditExpenseActivity.EXTRA_EXPENSE_ID, id);
        ActivityController<EditExpenseActivity> screen =
                Robolectric.buildActivity(EditExpenseActivity.class, intent).setup();
        screens.add(screen);
        idle();
        return screen.get();
    }

    private static void click(Activity a, int id) {
        a.findViewById(id).performClick();
        idle();
    }

    /** Inserts through the Editable, so the field's own input filters apply as they are. */
    private static void enter(Activity a, int id, String text) {
        Editable content = ((EditText) a.findViewById(id)).getText();
        content.replace(0, content.length(), text);
    }

    private static String text(View view) {
        return ((TextView) view).getText().toString();
    }

    private static Adapter adapter(MainActivity a) {
        return ((ListView) a.findViewById(R.id.expense_list)).getAdapter();
    }

    private static View row(MainActivity a, int position) {
        return adapter(a).getView(position, null, (ListView) a.findViewById(R.id.expense_list));
    }

    private static long noon(LocalDate date) {
        return date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static LocalDate dateOf(Expense e) {
        return Instant.ofEpochMilli(e.occurredAtMillis())
                .atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private Expense byMerchant(String merchant) {
        for (Expense e : store.all()) {
            if (e.merchant().equals(merchant)) {
                return e;
            }
        }
        throw new AssertionError("no expense for " + merchant);
    }

    private static void await(String what, BooleanSupplier done) throws InterruptedException {
        long deadline = System.nanoTime() + 5_000_000_000L;
        idle();
        while (!done.getAsBoolean()) {
            assertTrue("timed out waiting for " + what, System.nanoTime() < deadline);
            Thread.sleep(20);
            idle();
        }
    }

    /** The status is hidden on tap and shown again when the scan's result is handled. */
    private static void awaitScan(MainActivity a) throws InterruptedException {
        View status = a.findViewById(R.id.sms_status);
        await("the scan to finish", () -> status.getVisibility() == View.VISIBLE);
    }

    private static void inbox(String address, String body, long sentAt) {
        FakeSmsProvider.ROWS.add(new Object[] {
                (long) FakeSmsProvider.ROWS.size() + 1, sentAt, sentAt, body, address});
    }

    private void grantSms() {
        shadowOf(app).grantPermissions(
                Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS);
    }

    // ---- find_064: the fields must not filter invalid text into a valid amount ----

    @Test
    public void negativeAmountIsRejectedNotFilteredOnTheMainScreen() {
        MainActivity a = main();
        enter(a, R.id.amount_input, "-5");
        click(a, R.id.save_button);

        assertNotNull(((EditText) a.findViewById(R.id.amount_input)).getError());
        assertEquals(0, store.all().size());
    }

    @Test
    public void negativeAmountIsRejectedNotFilteredOnTheEditScreen() {
        long id = store.add(new Expense(
                0, 10000, "keep", Category.FOOD, noon(LocalDate.of(2020, 3, 15)), Source.MANUAL));
        EditExpenseActivity e = edit(id);
        enter(e, R.id.edit_amount_input, "-5");
        click(e, R.id.edit_save_button);

        assertNotNull(((EditText) e.findViewById(R.id.edit_amount_input)).getError());
        assertEquals(10000L, store.find(id).amountMinor());
    }

    // ---- find_065: what a row shows ----

    @Test
    public void rowsShowFormattedAmountCategoryLabelAndOwnDate() {
        store.add(new Expense(
                0, 25000, "Cafe", Category.FOOD, noon(LocalDate.of(2020, 3, 15)), Source.MANUAL));
        store.add(new Expense(0, 149900, "Metro", Category.TRANSPORT,
                noon(LocalDate.of(2021, 7, 4)), Source.MANUAL));
        MainActivity a = main();
        assertEquals(2, adapter(a).getCount());

        assertRow(row(a, 0), "Metro", "\u20B91,499.00", "Transport", "Jul 4, 2021");
        assertRow(row(a, 1), "Cafe", "\u20B9250.00", "Food", "Mar 15, 2020");
    }

    private static void assertRow(View row, String merchant, String amount, String category,
                                  String date) {
        assertEquals(merchant, text(row.findViewById(R.id.row_merchant)));
        assertEquals(amount, text(row.findViewById(R.id.row_amount)));
        assertEquals(category, text(row.findViewById(R.id.row_category)));
        assertEquals(date, text(row.findViewById(R.id.row_date)));
    }

    // ---- find_066: a picked date applies to one save only ----

    @Test
    public void pickedDateIsForgottenAfterSaving() {
        MainActivity a = main();
        LocalDate picked = LocalDate.of(2020, 3, 15);
        click(a, R.id.date_button);
        Dialog dialog = ShadowDialog.getLatestDialog();
        assertTrue(dialog instanceof DatePickerDialog && dialog.isShowing());
        DatePickerDialog picker = (DatePickerDialog) dialog;
        picker.updateDate(picked.getYear(), picked.getMonthValue() - 1, picked.getDayOfMonth());
        picker.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        idle();
        assertNotEquals(app.getString(R.string.pick_date), text(a.findViewById(R.id.date_button)));

        enter(a, R.id.amount_input, "10");
        enter(a, R.id.merchant_input, "first");
        click(a, R.id.save_button);
        assertEquals(app.getString(R.string.pick_date), text(a.findViewById(R.id.date_button)));

        LocalDate before = LocalDate.now();
        enter(a, R.id.amount_input, "20");
        enter(a, R.id.merchant_input, "second");
        click(a, R.id.save_button);
        LocalDate after = LocalDate.now();

        assertEquals(picked, dateOf(byMerchant("first")));
        LocalDate second = dateOf(byMerchant("second"));
        assertTrue("second expense dated " + second,
                second.equals(before) || second.equals(after));
    }

    // ---- find_067: the scan button comes back ----

    @Test
    public void scanButtonWorksAgainAfterASuccessfulScan() throws InterruptedException {
        Robolectric.buildContentProvider(FakeSmsProvider.class).create("sms");
        inbox(BANK, UPI, SENT);
        grantSms();
        MainActivity a = main();
        View button = a.findViewById(R.id.scan_sms_button);

        click(a, R.id.scan_sms_button);
        awaitScan(a);
        assertTrue(button.isEnabled());
        assertEquals(1, adapter(a).getCount());

        inbox(BANK, CARD, SENT + 60_000);
        click(a, R.id.scan_sms_button);
        awaitScan(a);
        assertTrue(button.isEnabled());
        assertEquals(2, adapter(a).getCount());
        assertEquals(149900L, byMerchant("AMAZON").amountMinor());
    }

    @Test
    public void failedScanIsReportedAndLeavesTheButtonEnabled() throws InterruptedException {
        Robolectric.buildContentProvider(FailingSmsProvider.class).create("sms");
        grantSms();
        MainActivity a = main();

        click(a, R.id.scan_sms_button);
        awaitScan(a);

        TextView status = a.findViewById(R.id.sms_status);
        assertEquals(View.VISIBLE, status.getVisibility());
        assertEquals(app.getString(R.string.scan_failed), text(status));
        assertTrue(a.findViewById(R.id.scan_sms_button).isEnabled());
        assertEquals(0, store.all().size());
    }

    // ---- find_071: landscape ----

    @Test
    @Config(qualifiers = "land")
    public void landscapeLayoutHasEveryViewAndSaves() {
        MainActivity a = main();

        // Only the landscape file is horizontal with the form inside a ScrollView.
        LinearLayout panes = (LinearLayout) a.findViewById(R.id.expense_list).getParent();
        assertEquals(LinearLayout.HORIZONTAL, panes.getOrientation());
        assertTrue(a.findViewById(R.id.amount_input).getParent().getParent()
                instanceof ScrollView);

        int[] ids = {R.id.amount_input, R.id.merchant_input, R.id.category_spinner,
                R.id.date_button, R.id.save_button, R.id.month_total, R.id.expense_list,
                R.id.scan_sms_button, R.id.sms_status};
        for (int id : ids) {
            assertNotNull(app.getResources().getResourceEntryName(id), a.findViewById(id));
        }

        enter(a, R.id.amount_input, "75");
        enter(a, R.id.merchant_input, "Tea");
        ((Spinner) a.findViewById(R.id.category_spinner)).setSelection(Category.FOOD.ordinal());
        click(a, R.id.save_button);

        assertEquals(1, adapter(a).getCount());
        assertEquals("Tea", ((Expense) adapter(a).getItem(0)).merchant());
        assertEquals(app.getString(R.string.month_total, "\u20B975.00"),
                text(a.findViewById(R.id.month_total)));
    }

    // ---- find_072: expenses hold SMS-derived data, so they are not backed up ----

    @Test
    public void backupIsNotAllowed() {
        assertEquals(0, app.getApplicationInfo().flags & ApplicationInfo.FLAG_ALLOW_BACKUP);
    }

    /** Stands in for the system SMS provider. */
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

    /** An SMS provider that cannot be read. */
    public static class FailingSmsProvider extends FakeSmsProvider {
        @Override
        public Cursor query(Uri uri, String[] projection, String selection, String[] args,
                            String sortOrder) {
            throw new RuntimeException("inbox unavailable");
        }
    }
}
