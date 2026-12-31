package dev.minifactory.expensetrackers;

import android.app.DatePickerDialog;
import android.content.Context;
import android.text.InputType;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;

import dev.minifactory.expensetrackers.core.Category;
import dev.minifactory.expensetrackers.core.Money;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;

/** Form behaviour shared by the two screens. */
final class Forms {
    private Forms() {
    }

    /**
     * Asks for a numeric keyboard without installing an input filter. A filter would silently
     * drop characters, turning invalid text such as "-5" into a different, valid amount.
     */
    static void useNumberKeyboard(EditText field) {
        field.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
    }

    /** Returns the amount in paise, or null after showing an error on the field. */
    static Long readAmount(EditText field) {
        try {
            long amount = Money.parseMinor(field.getText().toString());
            field.setError(null);
            return amount;
        } catch (IllegalArgumentException e) {
            field.setError(field.getContext().getString(R.string.invalid_amount));
            field.requestFocus();
            return null;
        }
    }

    static String categoryLabel(Context context, Category category) {
        return context.getResources().getStringArray(R.array.category_labels)[category.ordinal()];
    }

    /** Fills the spinner with the categories in enum order. */
    static void setUpCategories(Spinner spinner) {
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(spinner.getContext(),
                R.array.category_labels, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    static String formatDate(LocalDate date) {
        return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
    }

    static DatePickerDialog showDatePicker(Context context, LocalDate initial,
                                           java.util.function.Consumer<LocalDate> onPicked) {
        DatePickerDialog dialog = new DatePickerDialog(context,
                (view, year, month, day) -> onPicked.accept(LocalDate.of(year, month + 1, day)),
                initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
        dialog.show();
        return dialog;
    }
}
