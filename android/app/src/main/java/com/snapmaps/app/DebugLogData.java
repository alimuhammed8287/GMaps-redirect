package com.snapmaps.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Bounded log operations. Late callbacks never recreate cleared/evicted records. */
final class DebugLogData {
    static final int LIMIT = 50, EVENT_LIMIT = 20;
    private DebugLogData() { }

    static JSONArray prepend(JSONArray items, JSONObject item) {
        JSONArray result = new JSONArray();
        result.put(item);
        for (int i = 0; i < items.length() && result.length() < LIMIT; i++) {
            JSONObject old = items.optJSONObject(i);
            if (old != null) result.put(old);
        }
        return result;
    }

    static JSONObject find(JSONArray items, String id) {
        if (id == null || id.isEmpty()) return null;
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && id.equals(item.optString("id"))) return item;
        }
        return null;
    }

    static void event(JSONArray items, String id, String stage, String detail, long time) throws JSONException {
        JSONObject item = find(items, id);
        if (item == null) return;
        JSONArray old = item.optJSONArray("events");
        JSONArray events = new JSONArray();
        if (old != null) for (int i = Math.max(0, old.length() - EVENT_LIMIT + 1); i < old.length(); i++) {
            events.put(old.get(i));
        }
        events.put(new JSONObject().put("at", time).put("stage", stage).put("detail", detail));
        item.put("events", events).put("last_stage", stage);
        if ("maps_requested".equals(stage) || "handoff_requested".equals(stage)) item.put("feedback_pending", true);
        if ("maps_launch_failed".equals(stage) || "maps_launch_skipped".equals(stage)
                || stage.startsWith("review_")) item.put("feedback_pending", false);
    }

    static JSONObject pending(JSONArray items) {
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && item.optBoolean("feedback_pending") && item.optString("feedback").isEmpty()) return item;
        }
        return null;
    }

    static JSONArray selectedExport(JSONArray items, String id) throws JSONException {
        JSONObject item = find(items, id);
        if (item == null) throw new IllegalArgumentException("The selected attempt is no longer in the log.");
        // Export is an isolated snapshot, not a mutable view of the full log.
        return new JSONArray().put(new JSONObject(item.toString()));
    }

    static void feedback(JSONArray items, String id, String answer, long time) throws JSONException {
        JSONObject item = find(items, id);
        if (item != null) item.put("feedback", answer).put("feedback_at", time).put("feedback_pending", false);
    }
}
