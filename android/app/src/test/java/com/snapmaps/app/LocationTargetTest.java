package com.snapmaps.app;

import org.junit.Test;
import static org.junit.Assert.*;

public final class LocationTargetTest {
    @Test public void plainCoordinatesAndGeoLinksAgree() {
        assertEquals("12.9,77.6", LocationTarget.parse("12.9,77.6").coordinates());
        assertEquals("12.9,77.6", LocationTarget.parse("geo:0,0?q=12.9,77.6(Visitor gate)").coordinates());
    }
    @Test public void explicitDestinationQueryIsDecoded() {
        assertEquals("12.9,77.6", LocationTarget.parse("https://www.google.com/maps/dir/?destination=12.9%2C77.6").coordinates());
    }
    @Test public void placeDataCoordinatesWinOverCameraCenter() {
        assertEquals("12.9,77.6", LocationTarget.parse("https://www.google.com/maps/place/Example/@13.5,78.2,14z/data=!8m2!3d12.9!4d77.6").coordinates());
    }
    @Test public void cameraCenterAloneIsNotAConfirmedPin() {
        assertNull(LocationTarget.parse("https://www.google.com/maps/@12.9,77.6,15z"));
        assertNull(LocationTarget.parse("https://www.google.com/maps/?ll=12.9,77.6&q=Example"));
    }
    @Test public void invalidRangesAndPlaceholderGeoAreRejected() {
        for (String input : new String[] {"91,77", "12,181", "NaN,77", "geo:0,0?q=Somewhere", "12,77,13,78"}) assertNull(input, LocationTarget.parse(input));
    }
    @Test public void multiplePlaceEndpointsAreNotChosenSilently() {
        assertNull(LocationTarget.parse("https://www.google.com/maps/data=!8m2!3d12.9!4d77.6!8m2!3d13.1!4d78.1"));
    }
    @Test public void untrustedHostsAreNotParsedAsMapsPins() {
        assertNull(LocationTarget.parse("https://example.org/?q=12.9,77.6"));
        assertNull(LocationTarget.parse("https://google.com.example.org/maps/?q=12.9,77.6"));
    }
    @Test public void cameraOrientationDataIsNotTreatedAsPlaceCoordinates() {
        assertNull(LocationTarget.parse("https://www.google.com/maps/streetview/data=!3d24!4d77"));
    }
    @Test public void conflictingDestinationParametersAreRejected() {
        assertNull(LocationTarget.parse("https://www.google.com/maps/?q=12.9,77.6&destination=13.9,78.6"));
        assertNull(LocationTarget.parse("https://www.google.com/maps/?q=12.9,77.6&destination=Different+Place"));
    }
}
