package com.anka.teklif;

import android.app.Activity;
import android.os.Bundle;
import android.content.res.Configuration;

/** The Activity delegates ALL visual construction and navigation to AnkaUi. */
public final class MainActivity extends Activity {
    private AnkaUi ui;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ui = new AnkaUi(this, new Store(this));
        ui.start();
    }
    @Override public void onBackPressed() { if (!ui.back()) super.onBackPressed(); }
    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
    }
}
