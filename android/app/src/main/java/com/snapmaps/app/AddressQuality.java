package com.snapmaps.app;

import java.util.Locale;

/** Explainable review rules, not an OCR confidence percentage or location verification. */
final class AddressQuality {
    private AddressQuality() { }

    static String reviewReason(String address) {
        String text = address.trim().toLowerCase(Locale.ROOT);
        if (text.contains("\ufffd") || text.endsWith("...") || text.endsWith("\u2026"))
            return "Some text appears missing or unreadable. Check the full address.";
        String specific = text.replaceAll("(?iu)\\b(bengaluru|bangalore|karnataka|republic|of|india)\\b|\\b[1-9][0-9]{5}\\b", " ")
                .replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
        if (specific.isEmpty()) return "Only a city, state or postcode was read. Add the building or street.";
        if (specific.split("\\s+").length <= 2 && !specific.matches(".*\\p{N}.*"))
            return "This is a short place or locality name. Check the destination before continuing.";
        return "";
    }
}
