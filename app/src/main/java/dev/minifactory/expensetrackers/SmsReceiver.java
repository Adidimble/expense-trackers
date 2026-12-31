package dev.minifactory.expensetrackers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import android.util.Log;

/** Receives incoming SMS. */
public class SmsReceiver extends BroadcastReceiver {
    public SmsReceiver() {
    }

    /** Synchronously handles SMS_RECEIVED, joining multipart messages. */
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null
                || !Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) {
            return;
        }
        try {
            handle(context, intent);
        } catch (RuntimeException e) {
            // Only the type: an exception message could contain the sender or the body.
            Log.w("SmsReceiver", "Could not handle an SMS: " + e.getClass().getSimpleName());
        }
    }

    private static void handle(Context context, Intent intent) {
        SmsMessage[] parts = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (parts == null || parts.length == 0) {
            return;
        }
        StringBuilder body = new StringBuilder();
        for (SmsMessage part : parts) {
            // A message with a missing part is left for the inbox scan, which sees it whole.
            if (part == null || part.getDisplayMessageBody() == null) {
                return;
            }
            body.append(part.getDisplayMessageBody());
        }
        String sender = parts[0].getDisplayOriginatingAddress();
        if (sender == null) {
            return;
        }
        ExpenseStore store = new ExpenseStore(context.getApplicationContext());
        try {
            if (SmsImporter.process(store, sender, body.toString(),
                    parts[0].getTimestampMillis())) {
                MainActivity.onExpenseAdded();
            }
        } finally {
            store.close();
        }
    }
}
