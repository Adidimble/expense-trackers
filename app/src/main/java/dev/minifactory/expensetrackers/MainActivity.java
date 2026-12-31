package dev.minifactory.expensetrackers;

import android.Manifest;
import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;

import dev.minifactory.expensetrackers.core.Category;
import dev.minifactory.expensetrackers.core.Expense;
import dev.minifactory.expensetrackers.core.ExpenseMath;
import dev.minifactory.expensetrackers.core.Money;
import dev.minifactory.expensetrackers.core.Source;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Quick entry, month total and expense list. Reloads in onResume and when an SMS adds one. */
public class MainActivity extends Activity {
    public static final int REQUEST_SMS = 1;
    private static final String STATE_PICKED_DAY = "picked_day";

    /** The screen in view, if any. Main thread only. */
    private static MainActivity visible;

    private final ExpenseAdapter adapter = new ExpenseAdapter();
    private ExpenseStore store;
    private EditText amountInput;
    private EditText merchantInput;
    private Spinner categorySpinner;
    private Button dateButton;
    private Button scanButton;
    private TextView smsStatus;
    private DatePickerDialog datePicker;
    /** Null means 'now'. */
    private LocalDate pickedDate;
    /** Null when no scan is running. */
    private Scan scan;

    /** A running scan. It outlives a rotation and reports to the screen then showing. */
    private static final class Scan {
        MainActivity screen;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        store = new ExpenseStore(getApplicationContext());

        amountInput = findViewById(R.id.amount_input);
        merchantInput = findViewById(R.id.merchant_input);
        categorySpinner = findViewById(R.id.category_spinner);
        dateButton = findViewById(R.id.date_button);
        scanButton = findViewById(R.id.scan_sms_button);
        smsStatus = findViewById(R.id.sms_status);

        Forms.useNumberKeyboard(amountInput);
        Forms.setUpCategories(categorySpinner);
        if (savedInstanceState != null && savedInstanceState.containsKey(STATE_PICKED_DAY)) {
            pickedDate = LocalDate.ofEpochDay(savedInstanceState.getLong(STATE_PICKED_DAY));
        }
        showPickedDate();

        dateButton.setOnClickListener(v -> datePicker = Forms.showDatePicker(this,
                pickedDate != null ? pickedDate : LocalDate.now(), date -> {
                    pickedDate = date;
                    showPickedDate();
                }));
        findViewById(R.id.save_button).setOnClickListener(v -> save());
        scanButton.setOnClickListener(v -> onScanClicked());

        ListView list = findViewById(R.id.expense_list);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) ->
                startActivity(new Intent(this, EditExpenseActivity.class)
                        .putExtra(EditExpenseActivity.EXTRA_EXPENSE_ID,
                                adapter.getItem(position).id())));

        scan = (Scan) getLastNonConfigurationInstance();
        if (scan != null) {
            scan.screen = this;
            scanButton.setEnabled(false);
        }
    }

    @Override
    public Object onRetainNonConfigurationInstance() {
        return scan;
    }

    /** Shows an expense that was added while the list may be open. Main thread only. */
    static void onExpenseAdded() {
        if (visible != null) {
            visible.reload();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        visible = this;
    }

    @Override
    protected void onStop() {
        if (visible == this) {
            visible = null;
        }
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (pickedDate != null) {
            outState.putLong(STATE_PICKED_DAY, pickedDate.toEpochDay());
        }
    }

    @Override
    protected void onDestroy() {
        if (datePicker != null) {
            datePicker.dismiss();
        }
        if (scan != null) {
            scan.screen = null;
        }
        store.close();
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode != REQUEST_SMS) {
            super.onRequestPermissionsResult(requestCode, permissions, grantResults);
            return;
        }
        if (grantResults.length == 2
                && grantResults[0] == PackageManager.PERMISSION_GRANTED
                && grantResults[1] == PackageManager.PERMISSION_GRANTED) {
            smsStatus.setVisibility(View.GONE);
            startScan();
        } else {
            showStatus(getString(R.string.sms_permission_denied));
        }
    }

    private void save() {
        Long amount = Forms.readAmount(amountInput);
        if (amount == null) {
            return;
        }
        long when = System.currentTimeMillis();
        if (pickedDate != null) {
            ZoneId zone = ZoneId.systemDefault();
            when = pickedDate.atTime(LocalTime.now(zone)).atZone(zone).toInstant().toEpochMilli();
        }
        store.add(new Expense(0, amount, merchantInput.getText().toString().trim(),
                Category.values()[categorySpinner.getSelectedItemPosition()], when, Source.MANUAL));
        amountInput.setText("");
        amountInput.setError(null);
        merchantInput.setText("");
        pickedDate = null;
        showPickedDate();
        reload();
    }

    private void showPickedDate() {
        dateButton.setText(pickedDate == null
                ? getString(R.string.pick_date) : Forms.formatDate(pickedDate));
    }

    private void reload() {
        List<Expense> expenses = store.all();
        adapter.show(expenses);
        ZoneId zone = ZoneId.systemDefault();
        String total;
        try {
            total = Money.format(ExpenseMath.monthTotal(expenses, YearMonth.now(zone), zone));
        } catch (ArithmeticException e) {
            total = getString(R.string.total_too_large);
        }
        ((TextView) findViewById(R.id.month_total)).setText(getString(R.string.month_total, total));
    }

    private void onScanClicked() {
        if (checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.RECEIVE_SMS)
                == PackageManager.PERMISSION_GRANTED) {
            smsStatus.setVisibility(View.GONE);
            startScan();
        } else {
            requestPermissions(new String[] {Manifest.permission.READ_SMS,
                    Manifest.permission.RECEIVE_SMS}, REQUEST_SMS);
        }
    }

    private void startScan() {
        if (scan != null) {
            return;
        }
        Scan running = new Scan();
        running.screen = this;
        scan = running;
        scanButton.setEnabled(false);
        Context appContext = getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            int added = -1; // stays -1 if the scan fails
            try {
                ExpenseStore scanStore = new ExpenseStore(appContext);
                try {
                    added = InboxScanner.scan(appContext.getContentResolver(), scanStore);
                } finally {
                    scanStore.close();
                }
            } catch (RuntimeException e) {
                // Reported to the user below; the message is not logged as it may quote an SMS.
                added = -1;
            }
            int result = added;
            main.post(() -> {
                if (running.screen != null) {
                    running.screen.onScanFinished(result);
                }
            });
        }).start();
    }

    private void onScanFinished(int added) {
        scan = null;
        showStatus(added < 0 ? getString(R.string.scan_failed)
                : getResources().getQuantityString(R.plurals.sms_added, added, added));
        scanButton.setEnabled(true);
        // Messages handled before a failure are already saved, so reload either way.
        reload();
    }

    private void showStatus(String message) {
        smsStatus.setText(message);
        smsStatus.setVisibility(View.VISIBLE);
    }

    private final class ExpenseAdapter extends BaseAdapter {
        private List<Expense> expenses = new ArrayList<>();

        void show(List<Expense> newExpenses) {
            expenses = newExpenses;
            notifyDataSetChanged();
        }

        @Override
        public int getCount() {
            return expenses.size();
        }

        @Override
        public Expense getItem(int position) {
            return expenses.get(position);
        }

        @Override
        public long getItemId(int position) {
            return expenses.get(position).id();
        }

        @Override
        public boolean hasStableIds() {
            return true;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View row = convertView != null ? convertView
                    : getLayoutInflater().inflate(R.layout.row_expense, parent, false);
            Expense e = getItem(position);
            ((TextView) row.findViewById(R.id.row_amount)).setText(Money.format(e.amountMinor()));
            ((TextView) row.findViewById(R.id.row_merchant)).setText(
                    e.merchant().trim().isEmpty() ? getString(R.string.no_merchant) : e.merchant());
            ((TextView) row.findViewById(R.id.row_category)).setText(
                    Forms.categoryLabel(MainActivity.this, e.category()));
            ((TextView) row.findViewById(R.id.row_date)).setText(Forms.formatDate(Instant
                    .ofEpochMilli(e.occurredAtMillis()).atZone(ZoneId.systemDefault())
                    .toLocalDate()));
            row.findViewById(R.id.row_source).setVisibility(
                    e.source() == Source.SMS ? View.VISIBLE : View.GONE);
            return row;
        }
    }
}
