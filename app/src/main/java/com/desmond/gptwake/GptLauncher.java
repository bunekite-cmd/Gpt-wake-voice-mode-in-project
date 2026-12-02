package com.desmond.gptwake;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.PowerManager;

public final class GptLauncher {

    private static final String GPT_PACKAGE = "com.openai.chatgpt";

    private static final ComponentName GPT_VOICE_COMPONENT = new ComponentName(
            GPT_PACKAGE, "com.openai.voice.assistant.AssistantActivity");

    static final String ROUTE_PROJECT = "project";
    static final String ROUTE_DIRECT = "direct";
    static final String ROUTE_DEEPLINK = "deeplink";

    /**
     * "Duch pracowni": with the screen off, every route goes through WakeScreenActivity first.
     * A launch into a dark screen leaves ChatGPT waiting until the user switches the screen on.
     */
    public static boolean launchDirect(Context context) {
        if (!isInteractive(context) && viaWakeScreen(context, ROUTE_DIRECT, null)) return true;
        return launchDirectNow(context);
    }

    public static boolean launchDeeplink(Context context) {
        if (!isInteractive(context) && viaWakeScreen(context, ROUTE_DEEPLINK, null)) return true;
        return launchDeeplinkNow(context);
    }

    static boolean isInteractive(Context context) {
        PowerManager pm = context.getSystemService(PowerManager.class);
        return pm == null || pm.isInteractive();
    }

    private static boolean viaWakeScreen(Context context, String route, String url) {
        try {
            wakeScreen(context);   // legacy path; only works where TURN_SCREEN_ON is granted
            context.startActivity(new Intent(context, WakeScreenActivity.class)
                    .putExtra(WakeScreenActivity.EXTRA_ROUTE, route)
                    .putExtra(WakeScreenActivity.EXTRA_URL, url)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION
                            | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS));
            L.i("LAUNCH_VIA_WAKE_SCREEN route=" + route);
            return true;
        } catch (Throwable t) {
            L.e("WAKE_SCREEN_LAUNCH_FAIL route=" + route, t);
            return false;
        }
    }

    static boolean launchDirectNow(Context context) {
        try {
            PackageManager pm = context.getPackageManager();
            ActivityInfo info = pm.getActivityInfo(
                    GPT_VOICE_COMPONENT, 0);
            if (!info.exported) throw new IllegalStateException("AssistantActivity not exported");
            if (info.permission != null) {
                throw new IllegalStateException("AssistantActivity needs " + info.permission);
            }
            context.startActivity(new Intent()
                    .setComponent(GPT_VOICE_COMPONENT)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            L.i("DIRECT_LAUNCH_OK");
            return true;
        } catch (Throwable t) {
            L.e("DIRECT_LAUNCH_FAIL", t);
            return false;
        }
    }

    static boolean launchDeeplinkNow(Context context) {
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://chat.com/?mode=voice"))
                    .setPackage(GPT_PACKAGE)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            L.i("DEEPLINK_LAUNCH_OK");
            return true;
        } catch (Throwable t) {
            L.e("DEEPLINK_LAUNCH_FAIL", t);
            return false;
        }
    }

    /**
     * "Duch pracowni": opens a ChatGPT Project. ChatGPT ignores ?mode=voice on project links, so
     * VoiceTapService presses the voice button. Needs an unlocked phone: the project screen is an
     * ordinary activity, it cannot show above the keyguard like AssistantActivity.
     */
    public static boolean launchProject(Context context, String projectUrl) {
        VoiceTapService.arm(12_000);
        if (!isInteractive(context) && viaWakeScreen(context, ROUTE_PROJECT, projectUrl)) return true;
        return openProject(context, projectUrl);
    }

    /** Opens the project screen in ChatGPT; VoiceTapService then presses the voice button. */
    static boolean openProject(Context context, String projectUrl) {
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(projectUrl))
                    .setPackage(GPT_PACKAGE)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
            L.i("PROJECT_LAUNCH_OK");
            return true;
        } catch (Throwable t) {
            VoiceTapService.disarm();
            L.e("PROJECT_LAUNCH_FAIL", t);
            return false;
        }
    }

    /** Legacy screen wake; ignored for current target SDKs unless TURN_SCREEN_ON is granted. */
    @SuppressWarnings("deprecation")
    private static void wakeScreen(Context context) {
        PowerManager pm = context.getSystemService(PowerManager.class);
        if (pm == null || pm.isInteractive()) return;
        PowerManager.WakeLock wl = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "gptwake:project");
        wl.acquire(10_000);
        L.i("SCREEN_WAKE requested");
    }

    public static boolean launch(Context context) {
        return launchDirect(context) || launchDeeplink(context);
    }
}
