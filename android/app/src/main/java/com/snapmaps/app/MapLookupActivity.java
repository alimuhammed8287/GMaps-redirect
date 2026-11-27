package com.snapmaps.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.location.Address;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Experimental reference lookup. No result is used automatically as the trip destination. */
public final class MapLookupActivity extends Activity {
    private static final int PICK_MAP = 80;
    private final ExecutorService imageWorker = Executors.newSingleThreadExecutor();
    private GeocoderLookup lookup;
    private Future<?> imageWork;
    private EditText query, city;
    private TextView status;
    private LinearLayout names, results;
    private final ArrayList<String> labels = new ArrayList<>();
    private int imageGeneration;
    private boolean active;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        lookup = new GeocoderLookup(this);
        LinearLayout page = column();
        int pad = (int) (18 * getResources().getDisplayMetrics().density);
        page.setPadding(pad, pad, pad, pad);
        text(page, "Check map landmarks", 23);
        text(page, "Experimental: read nearby names, then choose a name to look up using your phone's geocoding provider. "
                + "Only the chosen name and city are sent for lookup; the screenshot stays on this phone and is discarded after reading.", 15);
        text(page, "These are reference places, not a calculated drop pin. Verify results on the map; no result starts navigation.", 15);
        Button choose = button("Read names from a zoomed map screenshot");
        choose.setOnClickListener(view -> {
            Intent pick = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
            try { startActivityForResult(pick, PICK_MAP); }
            catch (RuntimeException unavailable) { status.setText("No image picker is available."); }
        });
        page.addView(choose);
        query = new EditText(this); query.setHint("Nearby business, landmark or junction"); page.addView(query);
        city = new EditText(this); city.setHint("City / area"); city.setText("Bengaluru, India"); page.addView(city);
        Button find = button("Look up this reference place");
        find.setOnClickListener(view -> find()); page.addView(find);
        status = text(page, "Choose a screenshot or type a nearby place name.", 14);
        names = column(); results = column(); page.addView(names); page.addView(results);
        ScrollView scroll = new ScrollView(this); scroll.setFitsSystemWindows(true); scroll.addView(page); setContentView(scroll);
        if (state != null) {
            query.setText(state.getString("query", "")); city.setText(state.getString("city", "Bengaluru, India"));
            ArrayList<String> saved = state.getStringArrayList("labels");
            if (saved != null) labels.addAll(saved);
            renderNames();
        }
    }

    private void find() {
        String name = query.getText().toString().trim(), area = city.getText().toString().trim();
        if (name.length() < 3) { query.setError("Enter a more specific reference place."); return; }
        if (area.isEmpty()) { city.setError("Add a city or area to avoid unrelated matches."); return; }
        String full = name + ", " + area;
        results.removeAllViews(); status.setText("Looking up " + name + "...");
        String id = DebugLog.begin(this, "landmark_lookup");
        DebugLog.event(this, id, "reference_query", full);
        lookup.lookup(full, (candidates, error) -> {
            if (!active || isDestroyed()) return;
            DebugLog.event(this, id, error.isEmpty() ? "reference_candidates" : "reference_lookup_failed",
                    error.isEmpty() ? candidates.size() + " unverified candidate(s)." : error);
            status.setText(error.isEmpty() ? (candidates.isEmpty() ? "No matches. Try a more specific place or city."
                    : "Unverified matches. Check that the reference is the same place shown in your screenshot.") : error);
            for (Address address : candidates) {
                if (!address.hasLatitude() || !address.hasLongitude()) continue;
                String coordinate = address.getLatitude() + "," + address.getLongitude();
                text(results, (address.getMaxAddressLineIndex() >= 0 ? address.getAddressLine(0) : name)
                        + "\n" + coordinate, 15);
                Button inspect = button("View reference place on map");
                inspect.setOnClickListener(view -> {
                    Uri map = Uri.parse("https://www.google.com/maps/search/").buildUpon()
                            .appendQueryParameter("api", "1").appendQueryParameter("query", coordinate).build();
                    Intent show = new Intent(Intent.ACTION_VIEW, map).setPackage("com.google.android.apps.maps");
                    try { startActivity(show); }
                    catch (android.content.ActivityNotFoundException missing) {
                        try { startActivity(show.setPackage(null)); }
                        catch (RuntimeException unavailable) { status.setText("No map app is available."); }
                    }
                });
                results.addView(inspect);
            }
        });
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code != PICK_MAP || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData(); final int owner = ++imageGeneration;
        if (imageWork != null) imageWork.cancel(true);
        status.setText("Reading visible map labels on this phone...");
        imageWork = imageWorker.submit(() -> {
            List<String> read = new ArrayList<>();
            try { read = MapTextReader.read(getApplicationContext(), uri); }
            catch (Exception unreadable) { /* UI explains inability to read labels. */ }
            final List<String> found = read;
            runOnUiThread(() -> {
                if (!active || isDestroyed() || owner != imageGeneration) return;
                labels.clear(); labels.addAll(found); renderNames();
                status.setText(found.isEmpty() ? "No clear reference names read. Type a visible landmark above."
                        : "Tap a name to fill the lookup field. Correct it and check the city before lookup.");
            });
        });
    }

    private void renderNames() {
        names.removeAllViews();
        for (String label : labels) {
            Button pick = button(label); pick.setOnClickListener(view -> query.setText(label)); names.addView(pick);
        }
    }
    private LinearLayout column() { LinearLayout view = new LinearLayout(this); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private Button button(String text) { Button view = new Button(this); view.setText(text); view.setAllCaps(false); return view; }
    private TextView text(LinearLayout parent, String text, int size) {
        TextView view = new TextView(this); view.setText(text); view.setTextSize(size); view.setTextColor(Color.DKGRAY); parent.addView(view); return view;
    }
    @Override protected void onStart() { super.onStart(); active = true; }
    @Override protected void onStop() {
        active = false; imageGeneration++;
        if (imageWork != null) imageWork.cancel(true);
        lookup.cancel();
        super.onStop();
    }
    @Override protected void onDestroy() { lookup.close(); imageWorker.shutdownNow(); super.onDestroy(); }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("query", query.getText().toString()); state.putString("city", city.getText().toString());
        state.putStringArrayList("labels", labels); super.onSaveInstanceState(state);
    }
}
