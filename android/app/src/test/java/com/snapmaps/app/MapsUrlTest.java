package com.snapmaps.app;

import org.junit.Test;
import java.net.URLDecoder;
import static org.junit.Assert.*;

public final class MapsUrlTest {
    @Test public void bikeNavigationKeepsMotorizedModeAndStartsNavigation() {
        String url = MapsUrl.directions("Example Road, Bengaluru", "two-wheeler", false);
        assertTrue(url.contains("travelmode=two-wheeler"));
        assertTrue(url.contains("dir_action=navigate"));
    }

    @Test public void carReviewKeepsModeAndOmitsAutomaticNavigation() {
        String url = MapsUrl.directions("Example Road, Bengaluru", "driving", true);
        assertTrue(url.contains("travelmode=driving"));
        assertFalse(url.contains("dir_action"));
    }

    @Test public void reviewCanBeReversedWithoutChangingTheDestinationOrMode() {
        for (String mode : new String[] {"two-wheeler", "driving"}) {
            String preview = MapsUrl.directions("Google Bengaluru, Doddanekundi", mode, true);
            assertEquals(preview + "&dir_action=navigate",
                    MapsUrl.directions("Google Bengaluru, Doddanekundi", mode, false));
        }
    }

    @Test public void landmarkPunctuationAndKannadaRoundTripWithoutInjectingParameters() throws Exception {
        String place = "Azzu & Sons, ಕನ್ನಡ, Main Road #4? near Google = office";
        String url = MapsUrl.directions(place, "driving", true);
        String destination = url.substring(url.indexOf("destination=") + 12, url.indexOf("&travelmode="));
        assertEquals(place, URLDecoder.decode(destination, "UTF-8"));
        assertEquals(3, url.substring(url.indexOf('?') + 1).split("&").length);
    }

    @Test public void missingOrInvalidModeDefaultsToMotorizedBike() {
        assertTrue(MapsUrl.directions("Example Road", null, true).endsWith("travelmode=two-wheeler"));
        assertTrue(MapsUrl.directions("Example Road", "bicycling", false).contains("travelmode=two-wheeler"));
    }

    @Test public void requestChoicesDoNotLeakBetweenSuccessiveRoutes() {
        String first = MapsUrl.directions("First Road", "driving", true);
        String second = MapsUrl.directions("Second Road", "two-wheeler", false);
        assertFalse(first.contains("navigate"));
        assertFalse(second.contains("First"));
        assertTrue(second.contains("navigate"));
    }
}
