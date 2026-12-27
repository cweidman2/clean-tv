package home.cleantv;

import android.content.*;

/** After the TV restarts, brings Clean TV and its helpers back. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) return;
        HomeButton.arm(c);
        OverlayService.sync(c);
        if (HomeButton.on(c)) HomeButton.open(c);
    }
}
