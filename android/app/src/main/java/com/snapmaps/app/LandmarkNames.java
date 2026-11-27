package com.snapmaps.app;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/** Suggestions only; the user chooses and edits a label before it is sent for lookup. */
final class LandmarkNames {
    private LandmarkNames() { }
    static List<String> select(List<String> lines) {
        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (String raw : lines) {
            String name = raw.trim().replaceAll("\\s+", " ");
            String lower = name.toLowerCase(Locale.ROOT);
            if (name.length() < 3 || name.length() > 90 || !name.matches(".*[A-Za-z]{3}.*")) continue;
            if (lower.matches("google|drop location|pickup location|go to (drop|pickup)( parcel)?|star captain|"
                    + "(start|complete|end|finish) ride|reached|silent mode is on|uber|km/h")
                    || lower.contains("you got this order") || lower.matches(".*\\d+\\s*km/h.*")) continue;
            boolean duplicate = false;
            for (String old : names) if (old.equalsIgnoreCase(name)) duplicate = true;
            if (!duplicate) names.add(name);
            if (names.size() >= 20) break;
        }
        return new ArrayList<>(names);
    }
}
