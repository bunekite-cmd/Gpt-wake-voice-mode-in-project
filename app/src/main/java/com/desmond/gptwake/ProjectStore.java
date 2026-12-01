package com.desmond.gptwake;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * "Duch pracowni": the ChatGPT Project opened on wake. Set by sharing a project link to the app
 * (ShareActivity), kept in device-protected storage like the wake word so it survives Direct Boot.
 */
public final class ProjectStore {

    private static final Pattern PROJECT = Pattern.compile(
            "https://(?:www\\.)?chatgpt\\.com/g/(g-p-[A-Za-z0-9-]+)");

    private static SharedPreferences sp(Context c) {
        return c.createDeviceProtectedStorageContext()
                .getSharedPreferences("project", Context.MODE_PRIVATE);
    }

    /** The saved project, else the build-time default. Empty string = plain voice chat. */
    public static String url(Context c) {
        return sp(c).getString("url", Cfg.projectUrl);
    }

    /** Accepts a project page or a chat inside a project; returns the /project URL or null. */
    public static String normalise(String text) {
        if (text == null) return null;
        Matcher m = PROJECT.matcher(text);
        return m.find() ? "https://chatgpt.com/g/" + m.group(1) + "/project" : null;
    }

    public static void save(Context c, String url) {
        sp(c).edit().putString("url", url).commit();
        L.i("PROJECT_SAVED url=" + url);
    }

    private ProjectStore() {
    }
}
