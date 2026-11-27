package com.snapmaps.app;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/** Text destinations are resolved by Google Maps; these URLs do not carry the Rapido pin. */
final class MapsUrl {
    private MapsUrl() { }

    static String directions(String place, String mode, boolean review) {
        try {
            String url = "https://www.google.com/maps/dir/?api=1&destination="
                    + URLEncoder.encode(place.trim(), "UTF-8")
                    + "&travelmode=" + ("driving".equals(mode) ? "driving" : "two-wheeler");
            return review ? url : url + "&dir_action=navigate";
        } catch (UnsupportedEncodingException impossible) {
            throw new IllegalStateException("UTF-8 is unavailable", impossible);
        }
    }
}
