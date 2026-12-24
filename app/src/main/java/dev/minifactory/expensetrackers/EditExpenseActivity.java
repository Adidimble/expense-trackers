package dev.minifactory.expensetrackers;

import android.app.Activity;
import android.os.Bundle;

/** Edits or deletes one expense; finishes after a successful save or delete. */
public class EditExpenseActivity extends Activity {
    public static final String EXTRA_EXPENSE_ID = "dev.minifactory.expensetrackers.EXPENSE_ID";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_expense);
    }
}
