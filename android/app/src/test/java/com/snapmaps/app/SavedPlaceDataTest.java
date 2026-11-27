package com.snapmaps.app;

import org.json.JSONArray;
import org.junit.Test;
import static org.junit.Assert.*;

public final class SavedPlaceDataTest {
    private final LocationTarget point = LocationTarget.parse("12.9,77.6");
    @Test public void fullAddressMatchesWithWhitespaceAndCaseNormalization() throws Exception {
        JSONArray items = SavedPlaceData.save(new JSONArray(), "Example Road, Bengaluru", "Gate", point);
        assertEquals(1, SavedPlaceData.matching(items, " EXAMPLE  ROAD, Bengaluru ").length());
        assertEquals(0, SavedPlaceData.matching(items, "Other Road, Bengaluru").length());
    }
    @Test public void twoEntrancesForSameAddressAreKeptAsChoices() throws Exception {
        JSONArray items = SavedPlaceData.save(new JSONArray(), "Example Road", "Visitor gate", point);
        items = SavedPlaceData.save(items, "Example Road", "Delivery gate", LocationTarget.parse("12.91,77.61"));
        assertEquals(2, SavedPlaceData.matching(items, "Example Road").length());
    }
    @Test public void replacingNamedEntranceDoesNotChangeOtherGate() throws Exception {
        JSONArray items = SavedPlaceData.save(new JSONArray(), "Example Road", "Visitor", point);
        items = SavedPlaceData.save(items, "Example Road", "Delivery", point);
        items = SavedPlaceData.save(items, "Example Road", " visitor ", LocationTarget.parse("12.91,77.61"));
        assertEquals(2, items.length());
        assertEquals("12.91,77.61", items.getJSONObject(0).getString("coordinates"));
        assertEquals("Delivery", items.getJSONObject(1).getString("label"));
    }
    @Test public void similarAddressIsNotAutomaticallySubstituted() throws Exception {
        JSONArray items = SavedPlaceData.save(new JSONArray(), "Example Road, Block A", "Gate", point);
        assertEquals(0, SavedPlaceData.matching(items, "Example Road, Block B").length());
    }
    @Test public void savedCorrectionsAreBoundedAndNewestFirst() throws Exception {
        JSONArray items = new JSONArray();
        for (int i = 0; i < 120; i++) items = SavedPlaceData.save(items, "Address " + i, "Gate", point);
        assertEquals(100, items.length());
        assertEquals("Address 119", items.getJSONObject(0).getString("address"));
    }
    @Test(expected = IllegalArgumentException.class) public void invalidPinCannotBeRemembered() throws Exception {
        SavedPlaceData.save(new JSONArray(), "Example Road", "Gate", null);
    }
}
