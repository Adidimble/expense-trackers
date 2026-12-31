package dev.minifactory.expensetrackers;

import android.content.ContentResolver;
import android.database.Cursor;
import android.provider.Telephony;

/** Scans the SMS inbox for debit messages. */
public final class InboxScanner {
    private InboxScanner() {
    }

    /**
     * Synchronously queries Telephony.Sms.Inbox.CONTENT_URI for address, body, date_sent
     * and date, using date when date_sent is 0. Returns the number of expenses added.
     */
    public static int scan(ContentResolver resolver, ExpenseStore store) {
        String[] projection = {Telephony.Sms.Inbox.ADDRESS, Telephony.Sms.Inbox.BODY,
                Telephony.Sms.Inbox.DATE_SENT, Telephony.Sms.Inbox.DATE};
        try (Cursor c = resolver.query(Telephony.Sms.Inbox.CONTENT_URI, projection,
                null, null, null)) {
            if (c == null) {
                return 0;
            }
            int address = c.getColumnIndexOrThrow(Telephony.Sms.Inbox.ADDRESS);
            int body = c.getColumnIndexOrThrow(Telephony.Sms.Inbox.BODY);
            int dateSent = c.getColumnIndexOrThrow(Telephony.Sms.Inbox.DATE_SENT);
            int date = c.getColumnIndexOrThrow(Telephony.Sms.Inbox.DATE);
            int added = 0;
            while (c.moveToNext()) {
                String sender = c.getString(address);
                String text = c.getString(body);
                if (sender == null || text == null) {
                    continue;
                }
                long sentAt = c.getLong(dateSent);
                if (sentAt == 0) {
                    sentAt = c.getLong(date);
                }
                if (SmsImporter.process(store, sender, text, sentAt)) {
                    added++;
                }
            }
            return added;
        }
    }
}
