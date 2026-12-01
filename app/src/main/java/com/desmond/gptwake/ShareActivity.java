package com.desmond.gptwake;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

/** Share a ChatGPT project link to "GPTWake Duch: ustaw projekt" to make it the wake target. */
public class ShareActivity extends Activity {

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        Context app = getApplicationContext();
        Intent in = getIntent();
        String url = ProjectStore.normalise(in == null ? null : in.getStringExtra(Intent.EXTRA_TEXT));
        if (url == null) {
            L.i("PROJECT_SHARE_INVALID");
            Toast.makeText(app, R.string.project_share_invalid, Toast.LENGTH_LONG).show();
        } else {
            ProjectStore.save(app, url);
            Toast.makeText(app, getString(R.string.project_share_saved, url), Toast.LENGTH_LONG).show();
        }
        finish();
    }
}
