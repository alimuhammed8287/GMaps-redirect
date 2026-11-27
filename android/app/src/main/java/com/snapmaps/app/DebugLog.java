package com.snapmaps.app;

import android.content.Context;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.UUID;

/** Local-only metadata. No screenshot, account identity, URI, or automatic upload. */
final class DebugLog {
    static final String KEY = "scan_debug_log";
    private DebugLog() { }

    static synchronized JSONArray read(Context context) {
        try { return new JSONArray(AppSettings.prefs(context).getString(KEY, "[]")); }
        catch (JSONException unreadable) { return new JSONArray(); }
    }

    private static void save(Context context, JSONArray items) {
        AppSettings.prefs(context).edit().putString(KEY, items.toString()).apply();
    }

    static synchronized String begin(Context context, String source) {
        String id = UUID.randomUUID().toString();
        try {
            JSONObject item = new JSONObject().put("id", id).put("at", System.currentTimeMillis())
                    .put("source", source).put("mode", AppSettings.mode(context))
                    .put("review", AppSettings.reviewLocation(context));
            save(context, DebugLogData.prepend(read(context), item));
            event(context, id, "started", "");
        } catch (JSONException ignored) { /* Logging must not prevent navigation. */ }
        return id;
    }

    static synchronized void event(Context context, String id, String stage, String detail) {
        try {
            JSONArray items = read(context);
            if (DebugLogData.find(items, id) == null) return;
            DebugLogData.event(items, id, stage, clip(detail), System.currentTimeMillis());
            save(context, items);
        } catch (JSONException ignored) { }
    }

    static synchronized void destination(Context context, String id, String address, String mode, boolean review) {
        try {
            JSONArray items = read(context);
            JSONObject item = DebugLogData.find(items, id);
            if (item == null) return;
            if (!item.has("recognized_address")) item.put("recognized_address", clip(address));
            item.put("address", clip(address)).put("mode", mode).put("review", review);
            save(context, items);
        } catch (JSONException ignored) { }
    }

    static synchronized void feedback(Context context, String id, String answer) {
        try {
            JSONArray items = read(context);
            DebugLogData.feedback(items, id, answer, System.currentTimeMillis());
            save(context, items);
        } catch (JSONException ignored) { }
    }

    static synchronized void clear(Context context) { save(context, new JSONArray()); }

    static synchronized String export(Context context) throws JSONException {
        return export(context, null);
    }

    static synchronized String export(Context context, String id) throws JSONException {
        String version = "unknown";
        try { version = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName; }
        catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
        JSONArray attempts = read(context);
        if (id != null) {
            attempts = DebugLogData.selectedExport(attempts, id);
        }
        return new JSONObject().put("schema", 1).put("app_version", version)
                .put("android_sdk", Build.VERSION.SDK_INT).put("device", Build.MANUFACTURER + " " + Build.MODEL)
                .put("exported_at", System.currentTimeMillis()).put("attempts", attempts).toString(2);
    }

    private static String clip(String text) {
        if (text == null) return "";
        return text.length() > 800 ? text.substring(0, 800) : text;
    }
}
