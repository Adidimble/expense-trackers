package dev.minifactory.expensetrackers;

import android.app.Activity;
import android.os.Bundle;

/** Quick entry, month total and expense list. Reloads in onResume. */
public class MainActivity extends Activity {
    public static final int REQUEST_SMS = 1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        throw new UnsupportedOperationException();
    }
}
