package com.snapmaps.app;

import org.junit.Test;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public final class LandmarkNamesTest {
    @Test public void keepsSpecificReferencesAndRemovesWholeControls() {
        assertEquals(Arrays.asList("PLAY Arena", "Google Doddanekundi", "Amaron Battery", "Kudlu Gate"),
                LandmarkNames.select(Arrays.asList("Drop location", "Go to drop", "PLAY Arena", "Google", "Google Doddanekundi", "Amaron Battery", "Kudlu Gate", "0 km/h")));
    }
    @Test public void repeatedNamesAreCollapsedWithoutDroppingDistinctPlaces() {
        assertEquals(Arrays.asList("HSR Layout", "Begur"), LandmarkNames.select(Arrays.asList("HSR Layout", " HSR   Layout ", "hsr layout", "Begur")));
    }
    @Test public void numericRoadShieldsAndBannerControlsAreNotSuggestions() {
        assertEquals(Arrays.asList("Immadihalli Main Road"), LandmarkNames.select(Arrays.asList("44", "75", "Reached", "Star Captain", "You got this order because you are a", "Immadihalli Main Road")));
    }
    @Test public void suggestionsAreBounded() {
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < 100; i++) labels.add("Landmark " + i);
        assertEquals(20, LandmarkNames.select(labels).size());
    }
}
