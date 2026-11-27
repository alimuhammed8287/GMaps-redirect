package com.snapmaps.app;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class SavedPlaces {
    private static final String KEY = "saved_entrances";
    private SavedPlaces() { }
    static synchronized JSONArray read(Context context) {
        try { return new JSONArray(AppSettings.prefs(context).getString(KEY, "[]")); }
        catch (JSONException failure) { return new JSONArray(); }
    }
    static synchronized JSONArray matching(Context context, String address) { return SavedPlaceData.matching(read(context), address); }
    static synchronized boolean save(Context context, String address, String label, String input) {
        try {
            JSONArray result = SavedPlaceData.save(read(context), address, label, LocationTarget.parse(input));
            AppSettings.prefs(context).edit().putString(KEY, result.toString()).apply();
            return true;
        } catch (JSONException | IllegalArgumentException failure) { return false; }
    }
    static synchronized void remove(Context context, String address, String label) {
        JSONArray items = read(context), next = new JSONArray();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && !(SavedPlaceData.key(address).equals(item.optString("key")) && label.equals(item.optString("label")))) next.put(item);
        }
        AppSettings.prefs(context).edit().putString(KEY, next.toString()).apply();
    }
}
