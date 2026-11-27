package com.snapmaps.app;

import org.junit.Test;
import static org.junit.Assert.*;

public final class LocationLinkResolverTest {
    @Test public void coordinatesNeedNoNetwork() throws Exception {
        assertNotNull(LocationLinkResolver.resolve("12.9,77.6", url -> { fail("Unexpected network request"); return null; }));
    }
    @Test public void shortLinkCanResolveToExplicitPlaceCoordinates() throws Exception {
        assertEquals("12.9,77.6", LocationLinkResolver.resolve("Example gate https://maps.app.goo.gl/example",
                url -> "https://www.google.com/maps/place/Example/data=!8m2!3d12.9!4d77.6").coordinates());
    }
    @Test public void unrelatedHostsAreNeverRequested() throws Exception {
        assertNull(LocationLinkResolver.resolve("https://example.org/maps", url -> { fail("Untrusted host requested"); return null; }));
    }
    @Test public void redirectToOtherHostIsStopped() throws Exception {
        final int[] calls = {0};
        assertNull(LocationLinkResolver.resolve("https://maps.app.goo.gl/example", url -> { calls[0]++; return "https://example.org/?q=12,77"; }));
        assertEquals(1, calls[0]);
    }
    @Test public void loopingLinksHaveABoundedNumberOfRequests() throws Exception {
        final int[] calls = {0};
        assertNull(LocationLinkResolver.resolve("https://maps.app.goo.gl/example", url -> { calls[0]++; return url; }));
        assertEquals(4, calls[0]);
    }
    @Test public void multipleLinksAreAmbiguousAndNotFetched() throws Exception {
        assertNull(LocationLinkResolver.resolve("https://maps.app.goo.gl/one https://maps.app.goo.gl/two", url -> { fail("Ambiguous input fetched"); return null; }));
    }
}
