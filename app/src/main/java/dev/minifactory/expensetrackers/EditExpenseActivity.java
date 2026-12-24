package dev.minifactory.expensetrackers;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;

import dev.minifactory.expensetrackers.core.Category;
import dev.minifactory.expensetrackers.core.Expense;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Edits or deletes one expense; finishes after a successful save or delete. */
public class EditExpenseActivity extends Activity {
    public static final String EXTRA_EXPENSE_ID = "dev.minifactory.expensetrackers.EXPENSE_ID";
    private static final String STATE_DAY = "day";

    private ExpenseStore store;
    private Expense expense;
    private ZonedDateTime original;
    private LocalDate date;
    private EditText amountInput;
    private EditText merchantInput;
    private Spinner categorySpinner;
    private Button dateButton;
    private DatePickerDialog datePicker;
    private AlertDialog deleteDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new ExpenseStore(getApplicationContext());
        if (getIntent().hasExtra(EXTRA_EXPENSE_ID)) {
            expense = store.find(getIntent().getLongExtra(EXTRA_EXPENSE_ID, -1));
        }
        if (expense == null) {
            finish();
            return;
        }
        setContentView(R.layout.activity_edit_expense);
        amountInput = findViewById(R.id.edit_amount_input);
        merchantInput = findViewById(R.id.edit_merchant_input);
        categorySpinner = findViewById(R.id.edit_category_spinner);
        dateButton = findViewById(R.id.edit_date_button);

        Forms.useNumberKeyboard(amountInput);
        Forms.setUpCategories(categorySpinner);
        original = java.time.Instant.ofEpochMilli(expense.occurredAtMillis())
                .atZone(ZoneId.systemDefault());
        date = original.toLocalDate();
        // After rotation the views restore their own contents, including the user's edits.
        if (savedInstanceState == null) {
            amountInput.setText(BigDecimal.valueOf(expense.amountMinor(), 2).toPlainString());
            merchantInput.setText(expense.merchant());
            categorySpinner.setSelection(expense.category().ordinal());
        } else {
            date = LocalDate.ofEpochDay(savedInstanceState.getLong(STATE_DAY, date.toEpochDay()));
        }
        dateButton.setText(Forms.formatDate(date));

        dateButton.setOnClickListener(v -> datePicker = Forms.showDatePicker(this, date, picked -> {
            date = picked;
            dateButton.setText(Forms.formatDate(date));
        }));
        findViewById(R.id.edit_save_button).setOnClickListener(v -> save());
        findViewById(R.id.edit_delete_button).setOnClickListener(v -> confirmDelete());
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (date != null) {
            outState.putLong(STATE_DAY, date.toEpochDay());
        }
    }

    @Override
    protected void onDestroy() {
        if (datePicker != null) {
            datePicker.dismiss();
        }
        if (deleteDialog != null) {
            deleteDialog.dismiss();
        }
        store.close();
        super.onDestroy();
    }

    private void save() {
        Long amount = Forms.readAmount(amountInput);
        if (amount == null) {
            return;
        }
        long when = date.equals(original.toLocalDate())
                ? expense.occurredAtMillis()
                : original.with(date).toInstant().toEpochMilli();
        store.update(new Expense(expense.id(), amount, merchantInput.getText().toString().trim(),
                Category.values()[categorySpinner.getSelectedItemPosition()], when,
                expense.source()));
        finish();
    }

    private void confirmDelete() {
        deleteDialog = new AlertDialog.Builder(this)
                .setMessage(R.string.confirm_delete)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    store.delete(expense.id());
                    finish();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}
