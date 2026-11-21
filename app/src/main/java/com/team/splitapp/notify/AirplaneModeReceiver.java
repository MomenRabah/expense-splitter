package com.team.splitapp.notify;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.provider.Settings;

import androidx.core.content.ContextCompat;

/**
 * Dynamic receiver for airplane mode (Lecture 10-11: since Android 8 most system broadcasts
 * must be registered in code, not in the manifest). Owner: Ahmed; used by Salam's map.
 *
 * The screen registers it in onStart() and unregisters it in onStop(), so it only listens
 * while the screen is visible:
 *
 *   receiver = new AirplaneModeReceiver(listener);
 *   receiver.register(this);      // onStart
 *   receiver.unregister(this);    // onStop
 */
public class AirplaneModeReceiver extends BroadcastReceiver {

    public interface Listener {
        void onAirplaneModeChanged(boolean on);
    }

    private Listener listener;

    public AirplaneModeReceiver(Listener listener) {
        this.listener = listener;
    }

    /** Is airplane mode on right now? */
    public static boolean isOn(Context context) {
        return Settings.Global.getInt(context.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0;
    }

    public void register(Context context) {
        IntentFilter filter = new IntentFilter(Intent.ACTION_AIRPLANE_MODE_CHANGED);
        // Android 14 needs to know whether other apps may send to this receiver; they may not.
        ContextCompat.registerReceiver(context, this, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
        // Tell the screen the current state straight away.
        listener.onAirplaneModeChanged(isOn(context));
    }

    public void unregister(Context context) {
        context.unregisterReceiver(this);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_AIRPLANE_MODE_CHANGED.equals(intent.getAction())) {
            listener.onAirplaneModeChanged(intent.getBooleanExtra("state", isOn(context)));
        }
    }
}
