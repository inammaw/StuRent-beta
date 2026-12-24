package app.cambuzz.campus;

import android.app.Activity;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.*;
import android.support.customtabs.ICustomTabsCallback;
import android.support.customtabs.ICustomTabsService;
import android.widget.TextView;
import android.view.Gravity;

// A Trusted Web Activity keeps the system browser's auth, app storage and upload picker.
// Only a site declaring the signing certificate may display without browser controls.
public final class Launcher extends Activity implements ServiceConnection {
    private static final Uri HOME = Uri.parse("https://sturent-beta.vercel.app/");
    private static final String SERVICE = "android.support.customtabs.action.CustomTabsService";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean bound, launched;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        TextView status = new TextView(this);
        status.setGravity(Gravity.CENTER);
        status.setTextSize(22);
        status.setTextColor(0xff211e19);
        status.setText("Opening CamBuzz…");
        setContentView(status);

        if (saved != null && saved.getBoolean("launched")) {
            launched = true;
            return;
        }
        // Resolve a general-purpose browser, never an incoming URL or a deep link handler.
        Intent browser = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.example.com/"));
        ResolveInfo info = getPackageManager().resolveActivity(browser, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
        if (info != null && info.activityInfo != null) {
            Intent service = new Intent(SERVICE).setPackage(info.activityInfo.packageName);
            try { bound = bindService(service, this, BIND_AUTO_CREATE); }
            catch (SecurityException unavailable) { bound = false; }
        }
        handler.postDelayed(() -> launch(null, null), bound ? 1800 : 0);
    }

    @Override public void onServiceConnected(ComponentName component, IBinder binder) {
        if (launched || isDestroyed()) return;
        ICustomTabsService tabs = ICustomTabsService.Stub.asInterface(binder);
        Session session = new Session();
        try {
            tabs.warmup(0);
            if (tabs.newSession(session)) {
                launch(component.getPackageName(), session);
                return;
            }
        } catch (RemoteException | SecurityException unavailable) { /* Use the HTTPS fallback. */ }
        launch(null, null);
    }

    private void launch(String browser, IBinder session) {
        if (launched || isDestroyed() || isFinishing()) return;
        handler.removeCallbacksAndMessages(null);
        Intent open = new Intent(Intent.ACTION_VIEW, HOME);
        if (session != null) {
            Bundle extras = new Bundle();
            extras.putBinder("android.support.customtabs.extra.SESSION", session);
            open.setPackage(browser).putExtras(extras)
                .putExtra("android.support.customtabs.extra.LAUNCH_AS_TRUSTED_WEB_ACTIVITY", true)
                .putExtra("android.support.customtabs.extra.TOOLBAR_COLOR", 0xffffe272);
        }
        try {
            if (session != null) startActivityForResult(open, 1);
            else { startActivity(open); finish(); }
            launched = true;
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            if (browser != null) { launch(null, null); return; }
            TextView error = new TextView(this);
            error.setGravity(Gravity.CENTER);
            error.setText("Enable a browser to open CamBuzz. Tap to retry.");
            error.setOnClickListener(v -> launch(null, null));
            setContentView(error);
        }
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("launched", launched);
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == 1) finish();
    }
    @Override public void onServiceDisconnected(ComponentName component) { launch(null, null); }
    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (bound) unbindService(this);
        super.onDestroy();
    }

    // No postMessage bridge, permissions, or private data passed between processes.
    private static final class Session extends ICustomTabsCallback.Stub {
        public void onNavigationEvent(int event, Bundle extras) {}
        public void extraCallback(String name, Bundle args) {}
        public Bundle extraCallbackWithResult(String name, Bundle args) { return null; }
        public void onMessageChannelReady(Bundle extras) {}
        public void onPostMessage(String message, Bundle extras) {}
        public void onRelationshipValidationResult(int relation, Uri origin, boolean result, Bundle extras) {}
        public void onActivityResized(int h, int w, Bundle extras) {}
        public void onWarmupCompleted(Bundle extras) {}
        public void onActivityLayout(int left, int top, int right, int bottom, int state, Bundle extras) {}
        public void onMinimized(Bundle extras) {}
        public void onUnminimized(Bundle extras) {}
    }
}
