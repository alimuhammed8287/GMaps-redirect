package com.snapmaps.app;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** On-device provider adapter. Query results are candidates, not verified pin anchors. */
final class GeocoderLookup {
    interface Listener { void result(List<Address> candidates, String error); }
    private final Geocoder geocoder;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService legacyWorker = Executors.newSingleThreadExecutor();
    private Listener pending;
    private int generation;
    private boolean closed;
    private Runnable deadline;

    GeocoderLookup(Context context) { geocoder = new Geocoder(context.getApplicationContext(), Locale.ENGLISH); }

    @SuppressWarnings("deprecation")
    void lookup(String query, Listener listener) {
        cancel();
        if (closed) return;
        int owner = generation;
        pending = listener;
        deadline = () -> finish(owner, Collections.emptyList(), "Place lookup timed out. Try a more specific name or check your connection.");
        main.postDelayed(deadline, 20000);
        if (!Geocoder.isPresent()) {
            finish(owner, Collections.emptyList(), "This phone has no geocoding provider. Address scanning and saved pins still work.");
            return;
        }
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                geocoder.getFromLocationName(query, 3, new Geocoder.GeocodeListener() {
                    @Override public void onGeocode(List<Address> addresses) { main.post(() -> finish(owner, addresses, "")); }
                    @Override public void onError(String error) {
                        main.post(() -> finish(owner, Collections.emptyList(), "Place lookup is unavailable. Try again later."));
                    }
                });
            } else legacyWorker.execute(() -> {
                try {
                    List<Address> result = geocoder.getFromLocationName(query, 3);
                    main.post(() -> finish(owner, result == null ? Collections.emptyList() : result, ""));
                } catch (Exception unavailable) {
                    main.post(() -> finish(owner, Collections.emptyList(), "Place lookup is unavailable. Try again later."));
                }
            });
        } catch (RuntimeException unavailable) {
            finish(owner, Collections.emptyList(), "Place lookup could not start.");
        }
    }

    private void finish(int owner, List<Address> result, String error) {
        if (closed || owner != generation || pending == null) return;
        Listener listener = pending;
        pending = null;
        if (deadline != null) main.removeCallbacks(deadline);
        listener.result(result == null ? Collections.emptyList() : result, error);
    }

    void cancel() {
        generation++;
        pending = null;
        if (deadline != null) main.removeCallbacks(deadline);
    }

    void close() { cancel(); closed = true; legacyWorker.shutdownNow(); }
}
