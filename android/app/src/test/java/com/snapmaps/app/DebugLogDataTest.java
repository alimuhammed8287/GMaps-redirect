package com.snapmaps.app;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/** Persistence model tests, including stale callbacks and attribution across multiple scans. */
public final class DebugLogDataTest {
    private JSONObject entry(String id) throws Exception {
        return new JSONObject().put("id", id).put("address", "Address " + id);
    }

    @Test public void retainsNewestFiftyAttemptsInOrder() throws Exception {
        JSONArray items = new JSONArray();
        for (int i = 0; i < 75; i++) items = DebugLogData.prepend(items, entry("scan" + i));
        assertEquals(50, items.length());
        assertEquals("scan74", items.getJSONObject(0).getString("id"));
        assertEquals("scan25", items.getJSONObject(49).getString("id"));
    }

    @Test public void boundsEventsWithoutLosingTheFinalError() throws Exception {
        JSONArray items = new JSONArray().put(entry("a"));
        for (int i = 0; i < 40; i++) DebugLogData.event(items, "a", "event" + i, "detail", i);
        JSONArray events = items.getJSONObject(0).getJSONArray("events");
        assertEquals(20, events.length());
        assertEquals("event20", events.getJSONObject(0).getString("stage"));
        assertEquals("event39", events.getJSONObject(19).getString("stage"));
    }

    @Test public void feedbackAlwaysUpdatesTheSelectedAttemptEvenAfterAnotherScan() throws Exception {
        JSONArray items = new JSONArray().put(entry("newer")).put(entry("older"));
        DebugLogData.event(items, "older", "maps_requested", "", 1);
        DebugLogData.event(items, "newer", "maps_requested", "", 2);
        assertEquals("newer", DebugLogData.pending(items).getString("id"));
        DebugLogData.feedback(items, "older", "location_wrong", 3);
        assertEquals("location_wrong", items.getJSONObject(1).getString("feedback"));
        assertEquals("", items.getJSONObject(0).optString("feedback"));
        assertEquals("newer", DebugLogData.pending(items).getString("id"));
    }

    @Test public void clearingLogCannotBeUndoneByLateCallbacksOrFeedback() throws Exception {
        JSONArray cleared = new JSONArray();
        DebugLogData.event(cleared, "removed", "maps_visible", "", 2);
        DebugLogData.feedback(cleared, "removed", "correct", 3);
        assertEquals(0, cleared.length());
        assertNull(DebugLogData.pending(cleared));
    }

    @Test public void evictedRecordIsNotRecreatedByAnOldHandoff() throws Exception {
        JSONArray items = new JSONArray();
        for (int i = 0; i < 51; i++) items = DebugLogData.prepend(items, entry("scan" + i));
        DebugLogData.event(items, "scan0", "maps_requested", "", 99);
        assertEquals(50, items.length());
        assertNull(DebugLogData.find(items, "scan0"));
        assertNull(DebugLogData.pending(items));
    }

    @Test public void technicalSuccessCannotEraseNegativeUserFeedback() throws Exception {
        JSONArray items = new JSONArray().put(entry("a"));
        DebugLogData.event(items, "a", "maps_requested", "", 1);
        DebugLogData.feedback(items, "a", "location_wrong", 2);
        DebugLogData.event(items, "a", "maps_visible", "", 3);
        assertEquals("location_wrong", items.getJSONObject(0).getString("feedback"));
        assertEquals("maps_visible", items.getJSONObject(0).getString("last_stage"));
        assertNull(DebugLogData.pending(items));
    }

    @Test public void failedOrSkippedLaunchDoesNotAskWhetherDestinationWasCorrect() throws Exception {
        for (String end : new String[] {"maps_launch_failed", "maps_launch_skipped"}) {
            JSONArray items = new JSONArray().put(entry("a"));
            DebugLogData.event(items, "a", "handoff_requested", "", 1);
            DebugLogData.event(items, "a", end, "", 2);
            assertNull(DebugLogData.pending(items));
        }
    }

    @Test public void readingAddressAloneDoesNotTriggerFeedback() throws Exception {
        JSONArray items = new JSONArray().put(entry("a"));
        DebugLogData.event(items, "a", "address_read", "", 1);
        assertNull(DebugLogData.pending(items));
        DebugLogData.event(items, "a", "handoff_requested", "", 2);
        assertEquals("a", DebugLogData.pending(items).getString("id"));
    }

    @Test public void savedDataRetainsFeedbackAndPendingAttemptsAfterReload() throws Exception {
        JSONArray items = new JSONArray().put(entry("newer")).put(entry("older"));
        DebugLogData.event(items, "newer", "maps_requested", "", 1);
        DebugLogData.event(items, "older", "maps_requested", "", 2);
        DebugLogData.feedback(items, "older", "address_wrong", 3);
        JSONArray reloaded = new JSONArray(items.toString());
        assertEquals("newer", DebugLogData.pending(reloaded).getString("id"));
        assertEquals("address_wrong", DebugLogData.find(reloaded, "older").getString("feedback"));
    }

    @Test public void waitingForUserReviewDoesNotAskForDestinationFeedbackYet() throws Exception {
        JSONArray items = new JSONArray().put(entry("a"));
        DebugLogData.event(items, "a", "handoff_requested", "", 1);
        DebugLogData.event(items, "a", "review_required", "", 2);
        assertNull(DebugLogData.pending(items));
        DebugLogData.event(items, "a", "maps_requested", "", 3);
        assertNotNull(DebugLogData.pending(items));
    }

    @Test public void selectedExportIncludesOnlyTheChosenAttemptAndIsIsolated() throws Exception {
        JSONArray items = new JSONArray().put(entry("a")).put(entry("b"));
        JSONArray selected = DebugLogData.selectedExport(items, "b");
        assertEquals(1, selected.length());
        assertEquals("b", selected.getJSONObject(0).getString("id"));
        selected.getJSONObject(0).put("feedback", "correct");
        assertEquals("", items.getJSONObject(1).optString("feedback"));
    }

    @Test(expected = IllegalArgumentException.class) public void clearedAttemptCannotExportUnrelatedRecords() throws Exception {
        DebugLogData.selectedExport(new JSONArray().put(entry("new")), "cleared");
    }
}
