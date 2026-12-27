package home.cleantv;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;

/** Backup for TVs that don't announce the Home button. Off unless turned on in the TV's accessibility settings. It only reads which app is in front. */
public class HomeWatcher extends AccessibilityService {
    static boolean connected;
    @Override protected void onServiceConnected() { connected = true; OverlayService.sync(this); }
    @Override public boolean onUnbind(android.content.Intent i) { connected = false; return super.onUnbind(i); }
    @Override public void onDestroy() { connected = false; super.onDestroy(); }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || e.getPackageName() == null) return;
        String p = e.getPackageName().toString();
        if (p.equals(HomeButton.AMAZON)) HomeButton.amazonShown(this);
        else if (!p.equals(getPackageName()) && !p.equals("com.android.systemui")) HomeButton.otherApp();
    }
    @Override public void onInterrupt() { }
}
