package com.snapmaps.app;

import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class SavedPlaceData {
    private SavedPlaceData() { }
    static String key(String address) { return address.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT); }

    static JSONArray matching(JSONArray items, String address) {
        JSONArray found = new JSONArray();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && key(address).equals(item.optString("key"))) found.put(item);
        }
        return found;
    }

    static JSONArray save(JSONArray items, String address, String label, LocationTarget target) throws JSONException {
        if (address.trim().isEmpty() || label.trim().isEmpty() || target == null) throw new IllegalArgumentException("Address, label and valid coordinates are required.");
        JSONArray result = new JSONArray();
        result.put(new JSONObject().put("key", key(address)).put("address", address.trim())
                .put("label", label.trim()).put("coordinates", target.coordinates()));
        for (int i = 0; i < items.length() && result.length() < 100; i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && !(key(address).equals(item.optString("key")) && key(label).equals(key(item.optString("label"))))) result.put(item);
        }
        return result;
    }
}
