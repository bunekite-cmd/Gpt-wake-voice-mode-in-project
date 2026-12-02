package com.desmond.gptwake;

import android.app.Activity;
import android.os.Bundle;

/**
 * "Duch pracowni": turns the screen on before opening the ChatGPT project. A wake lock with
 * ACQUIRE_CAUSES_WAKEUP is ignored for current target SDKs without TURN_SCREEN_ON, which left
 * ChatGPT waiting behind a dark screen; an activity with turnScreenOn is the supported way.
 * Once resumed (screen on) it opens the project from the foreground and finishes.
 */
public class WakeScreenActivity extends Activity {

    static final String EXTRA_URL = "project_url";
    private boolean launched;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        L.i("WAKE_SCREEN_ACTIVITY_CREATE");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (launched) return;
        launched = true;
        String url = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_URL);
        L.i("WAKE_SCREEN_ACTIVITY_RESUMED");
        if (url != null && !url.isEmpty()) GptLauncher.openProject(this, url);
        finish();
        overridePendingTransition(0, 0);
    }
}
