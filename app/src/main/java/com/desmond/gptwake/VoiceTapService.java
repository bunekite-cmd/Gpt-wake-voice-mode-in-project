package com.desmond.gptwake;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * "Duch pracowni": presses ChatGPT's voice-conversation button once, right after GPTWake opened a
 * Project by deep link. ChatGPT for Android opens chatgpt.com/g/g-p-.../project but ignores
 * ?mode=voice there (tested on 1.2026.328), so the tap has to be done from outside.
 *
 * The service is armed only for a few seconds after our own launch. Outside that window it
 * ignores every event, so it never touches ChatGPT while the user works with it by hand.
 */
public final class VoiceTapService extends AccessibilityService {

    private static final String GPT_PACKAGE = "com.openai.chatgpt";

    /** Voice-conversation button labels, English and Polish UI. */
    private static final Pattern VOICE = Pattern.compile(
            "(?iu).*(voice|g[łl]os|rozmow).*");
    /** Dictation microphone and other look-alikes that must never be pressed. */
    private static final Pattern NOT_VOICE = Pattern.compile(
            "(?iu).*(dictat|dykt|mikrofon|microphone|search|szuk|wyszuk).*");

    private static volatile VoiceTapService instance;
    private static volatile long armedUntil;
    private static volatile long armedAt;

    static void arm(long ms) {
        armedAt = SystemClock.elapsedRealtime();
        armedUntil = armedAt + ms;
        L.i("VTAP_ARMED ms=" + ms + " connected=" + isConnected());
    }

    static void disarm() {
        armedUntil = 0;
    }

    static boolean isArmed() {
        return SystemClock.elapsedRealtime() < armedUntil;
    }

    static boolean isConnected() {
        return instance != null;
    }

    /** Called by WakeController when no voice session appeared: log what was on screen. */
    static void dumpAndDisarm() {
        disarm();
        VoiceTapService s = instance;
        if (s == null) {
            L.i("VTAP_DUMP service not connected");
            return;
        }
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null) {
            L.i("VTAP_DUMP no active window");
            return;
        }
        L.i("VTAP_DUMP window=" + root.getPackageName());
        List<AccessibilityNodeInfo> nodes = new ArrayList<>();
        collect(root, nodes);
        for (AccessibilityNodeInfo n : nodes) L.i("VTAP_NODE " + describe(n));
    }

    @Override
    protected void onServiceConnected() {
        instance = this;
        L.i("VTAP_CONNECTED");
    }

    @Override
    public boolean onUnbind(Intent intent) {
        instance = null;
        L.i("VTAP_UNBOUND");
        return super.onUnbind(intent);
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!isArmed()) return;
        CharSequence pkg = event.getPackageName();
        if (pkg == null || !GPT_PACKAGE.contentEquals(pkg)) return;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || root.getPackageName() == null
                || !GPT_PACKAGE.contentEquals(root.getPackageName())) return;

        List<AccessibilityNodeInfo> nodes = new ArrayList<>();
        collect(root, nodes);
        Rect screen = new Rect();
        root.getBoundsInScreen(screen);

        String how = "label";
        AccessibilityNodeInfo target = byLabel(nodes, screen);
        // Position fallback only after the screen had time to settle, so a half-loaded layout
        // cannot get a wrong tap.
        if (target == null && SystemClock.elapsedRealtime() - armedAt > 2500) {
            target = rightmostInComposer(nodes, screen);
            how = "position";
        }
        if (target == null) return;   // UI not ready yet; the next event will try again

        disarm();
        L.i("VTAP_TARGET how=" + how + " " + describe(target));
        if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            L.i("VTAP_CLICK_OK");
            return;
        }
        Rect b = new Rect();
        target.getBoundsInScreen(b);
        Path p = new Path();
        p.moveTo(b.exactCenterX(), b.exactCenterY());
        boolean sent = dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, 60)).build(), null, null);
        L.i("VTAP_CLICK_FALLBACK_GESTURE sent=" + sent);
    }

    private static void collect(AccessibilityNodeInfo node, List<AccessibilityNodeInfo> out) {
        if (node == null) return;
        if (node.isClickable() && node.isVisibleToUser() && node.isEnabled()) out.add(node);
        for (int i = 0; i < node.getChildCount(); i++) collect(node.getChild(i), out);
    }

    /**
     * Only small controls count, so a chat in the project list titled e.g. "Rozmowa o glinie"
     * can never be mistaken for the button.
     */
    private static AccessibilityNodeInfo byLabel(List<AccessibilityNodeInfo> nodes, Rect screen) {
        Rect b = new Rect();
        for (AccessibilityNodeInfo n : nodes) {
            n.getBoundsInScreen(b);
            if (b.isEmpty() || b.width() > screen.width() / 4) continue;
            String label = label(n);
            if (VOICE.matcher(label).matches() && !NOT_VOICE.matcher(label).matches()) return n;
        }
        return null;
    }

    /** The voice button is the rightmost small control of the message bar in the lower half. */
    private static AccessibilityNodeInfo rightmostInComposer(List<AccessibilityNodeInfo> nodes,
                                                             Rect screen) {
        AccessibilityNodeInfo best = null;
        Rect bestBounds = null;
        Rect b = new Rect();
        for (AccessibilityNodeInfo n : nodes) {
            n.getBoundsInScreen(b);
            if (b.isEmpty() || b.centerY() < screen.centerY()) continue;
            if (b.width() > screen.width() / 4) continue;   // skip the text field itself
            if (NOT_VOICE.matcher(label(n)).matches()) continue;
            if (best == null || b.right > bestBounds.right
                    || (b.right == bestBounds.right && b.bottom > bestBounds.bottom)) {
                best = n;
                bestBounds = new Rect(b);
            }
        }
        return best;
    }

    /** Text of the node and of its direct children (Compose often puts the label on a child). */
    private static String label(AccessibilityNodeInfo n) {
        StringBuilder sb = new StringBuilder();
        append(sb, n.getContentDescription());
        append(sb, n.getText());
        append(sb, n.getViewIdResourceName());
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            if (c == null) continue;
            append(sb, c.getContentDescription());
            append(sb, c.getText());
        }
        return sb.toString();
    }

    private static void append(StringBuilder sb, CharSequence s) {
        if (s != null && s.length() > 0) sb.append(s).append(' ');
    }

    private static String describe(AccessibilityNodeInfo n) {
        Rect b = new Rect();
        n.getBoundsInScreen(b);
        return "label=\"" + label(n).trim() + "\" class=" + n.getClassName()
                + " bounds=" + b.toShortString();
    }
}
