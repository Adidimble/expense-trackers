package dev.minifactory.expensetrackers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.Intent;
import android.widget.EditText;

import dev.minifactory.expensetrackers.core.Category;
import dev.minifactory.expensetrackers.core.Expense;
import dev.minifactory.expensetrackers.core.Source;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowLooper;

/** Saving the edit screen must keep whatever the user did not touch. */
@RunWith(RobolectricTestRunner.class)
public class EditExpenseActivityTest {
    private Application app;
    private ExpenseStore store;
    private final List<ActivityController<EditExpenseActivity>> screens = new ArrayList<>();

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        store = new ExpenseStore(app);
    }

    @After
    public void tearDown() {
        for (ActivityController<EditExpenseActivity> screen : screens) {
            screen.pause().stop().destroy();
        }
        store.close();
    }

    private EditExpenseActivity edit(long id) {
        Intent intent = new Intent(app, EditExpenseActivity.class)
                .putExtra(EditExpenseActivity.EXTRA_EXPENSE_ID, id);
        ActivityController<EditExpenseActivity> screen =
                Robolectric.buildActivity(EditExpenseActivity.class, intent).setup();
        screens.add(screen);
        ShadowLooper.idleMainLooper();
        return screen.get();
    }

    private static void save(EditExpenseActivity activity) {
        activity.findViewById(R.id.edit_save_button).performClick();
        ShadowLooper.idleMainLooper();
    }

    /** A past instant with a non-midnight time, so that losing the time of day is noticed. */
    private static long pastTime() {
        return LocalDateTime.of(2020, 3, 15, 14, 37, 21, 123_000_000)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    @Test
    public void editingOnlyTheMerchantKeepsEverythingElse() {
        long when = pastTime();
        long id = store.add(new Expense(0, 10000, "Old", Category.TRANSPORT, when, Source.SMS));

        EditExpenseActivity activity = edit(id);
        ((EditText) activity.findViewById(R.id.edit_merchant_input)).setText("New");
        save(activity);

        List<Expense> all = store.all();
        assertEquals(1, all.size());
        Expense saved = all.get(0);
        assertEquals(id, saved.id());
        assertEquals(10000L, saved.amountMinor());
        assertEquals("New", saved.merchant());
        assertEquals(Category.TRANSPORT, saved.category());
        assertEquals(when, saved.occurredAtMillis());
        assertEquals(Source.SMS, saved.source());
        assertTrue(activity.isFinishing());
    }

    @Test
    public void savingUntouchedKeepsTheAmount() {
        long[] amounts = {5, 10050, 149900, 12345678};
        for (int i = 0; i < amounts.length; i++) {
            long id = store.add(new Expense(
                    0, amounts[i], "shop", Category.OTHER, pastTime(), Source.MANUAL));

            EditExpenseActivity activity = edit(id);
            save(activity);

            assertTrue(activity.isFinishing());
            assertEquals(amounts[i], store.find(id).amountMinor());
            assertEquals(i + 1, store.all().size());
        }
    }
}
