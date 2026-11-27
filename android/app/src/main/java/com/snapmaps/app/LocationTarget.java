package com.snapmaps.app;

import java.net.URI;
import java.net.URLDecoder;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extract explicit destination coordinates, never the @camera-center of a Maps URL. */
final class LocationTarget {
    final double latitude, longitude;
    private static final String NUMBER = "([+-]?\\d{1,3}(?:\\.\\d+)?)";
    private static final Pattern PAIR = Pattern.compile("^" + NUMBER + "\\s*,\\s*" + NUMBER + "(?:\\s*\\([^)]*\\))?$");
    private LocationTarget(double lat, double lon) { latitude = lat; longitude = lon; }

    String coordinates() { return latitude + "," + longitude; }

    static LocationTarget parse(String value) {
        if (value == null) return null;
        value = value.trim();
        LocationTarget plain = pair(value);
        if (plain != null) return plain;
        try {
            URI uri = new URI(value.replace(" ", "%20"));
            boolean geo = "geo".equalsIgnoreCase(uri.getScheme());
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            if (!geo && !("https".equalsIgnoreCase(uri.getScheme()) &&
                    (host.equals("www.google.com") || host.equals("google.com") || host.equals("maps.google.com")))) return null;
            String query = geo && value.contains("?") ? value.substring(value.indexOf('?') + 1) : uri.getRawQuery();
            LocationTarget queryTarget = null;
            if (query != null) for (String field : query.split("&")) {
                String[] parts = field.split("=", 2);
                if (parts.length != 2 || !parts[0].matches("q|query|destination|ll")) continue;
                // ll is a camera center, not a destination.
                if (parts[0].equals("ll")) continue;
                String coordinate = URLDecoder.decode(parts[1], "UTF-8").replaceFirst("^loc:", "");
                LocationTarget result = pair(coordinate);
                if (parts[0].equals("destination") && result == null) return null;
                if (result != null) {
                    if (queryTarget != null && !queryTarget.coordinates().equals(result.coordinates())) return null;
                    queryTarget = result;
                }
            }
            if (queryTarget != null) return queryTarget;
            if (geo) {
                LocationTarget result = pair(value.substring(4).split("[?;]", 2)[0]);
                return result != null && !(result.latitude == 0 && result.longitude == 0 && query != null) ? result : null;
            }
            String decoded = URLDecoder.decode(value, "UTF-8");
            Matcher place = Pattern.compile("!8m2!3d" + NUMBER + "!4d" + NUMBER).matcher(decoded);
            if (place.find()) {
                LocationTarget result = pair(place.group(1) + "," + place.group(2));
                return place.find() ? null : result; // Multiple endpoints are ambiguous.
            }
        } catch (Exception invalid) { return null; }
        return null;
    }

    private static LocationTarget pair(String value) {
        Matcher match = PAIR.matcher(value);
        if (!match.matches()) return null;
        try {
            double lat = Double.parseDouble(match.group(1)), lon = Double.parseDouble(match.group(2));
            return Math.abs(lat) <= 90 && Math.abs(lon) <= 180 ? new LocationTarget(lat, lon) : null;
        } catch (NumberFormatException invalid) { return null; }
    }
}
