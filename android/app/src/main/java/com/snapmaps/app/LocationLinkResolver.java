package com.snapmaps.app;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Follow a bounded set of HTTPS Maps redirects; no HTML scraping or arbitrary hosts. */
final class LocationLinkResolver {
    interface Redirector { String redirect(String url) throws IOException; }
    private LocationLinkResolver() { }

    static LocationTarget resolve(String text) throws IOException {
        return resolve(text, url -> {
            HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setRequestMethod("HEAD");
            connection.setConnectTimeout(4000);
            connection.setReadTimeout(4000);
            try {
                int code = connection.getResponseCode();
                return code >= 300 && code < 400 ? connection.getHeaderField("Location") : null;
            } finally { connection.disconnect(); }
        });
    }

    static LocationTarget resolve(String text, Redirector fetch) throws IOException {
        LocationTarget direct = LocationTarget.parse(text);
        if (direct != null) return direct;
        Matcher link = Pattern.compile("https://[^\\s<>]+", Pattern.CASE_INSENSITIVE).matcher(text == null ? "" : text);
        if (!link.find()) return null;
        String url = link.group();
        if (link.find()) return null; // Do not choose between multiple links silently.
        for (int hops = 0; hops < 4; hops++) {
            if (Thread.currentThread().isInterrupted()) throw new IOException("Cancelled");
            if (!allowed(url)) return null;
            LocationTarget result = LocationTarget.parse(url);
            if (result != null) return result;
            String next = fetch.redirect(url);
            if (next == null) return null;
            try { url = URI.create(url).resolve(next).toString(); }
            catch (IllegalArgumentException invalid) { return null; }
        }
        return allowed(url) ? LocationTarget.parse(url) : null;
    }

    private static boolean allowed(String value) {
        try {
            URI uri = new URI(value);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getUserInfo() != null
                    || (uri.getPort() != -1 && uri.getPort() != 443)) return false;
            String host = uri.getHost();
            String path = uri.getPath() == null ? "" : uri.getPath();
            return "maps.app.goo.gl".equalsIgnoreCase(host)
                    || ("goo.gl".equalsIgnoreCase(host) && path.startsWith("/maps/"))
                    || (("www.google.com".equalsIgnoreCase(host) || "google.com".equalsIgnoreCase(host)
                    || "maps.google.com".equalsIgnoreCase(host)) && (path.startsWith("/maps") || path.equals("/")));
        } catch (Exception invalid) { return false; }
    }
}
