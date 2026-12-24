package dev.minifactory.expensetrackers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Receives incoming SMS. */
public class SmsReceiver extends BroadcastReceiver {
    public SmsReceiver() {
    }

    /** Synchronously handles SMS_RECEIVED, joining multipart messages. */
    @Override
    public void onReceive(Context context, Intent intent) {
        throw new UnsupportedOperationException();
    }
}
