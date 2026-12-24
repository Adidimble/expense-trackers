package dev.minifactory.expensetrackers;

import android.content.ContentResolver;

/** Scans the SMS inbox for debit messages. */
public final class InboxScanner {
    private InboxScanner() {
    }

    /**
     * Synchronously queries Telephony.Sms.Inbox.CONTENT_URI for address, body, date_sent
     * and date, using date when date_sent is 0. Returns the number of expenses added.
     */
    public static int scan(ContentResolver resolver, ExpenseStore store) {
        throw new UnsupportedOperationException();
    }
}
