package com.snapmaps.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class MainActivity extends Activity {
    private static final int PICK_IMAGE = 40, EXPORT_HISTORY = 41, EXPORT_DEBUG = 42, EXPORT_ATTEMPT = 43;
    private String selectedExportId;
    private final ExecutorService pinWorker = Executors.newSingleThreadExecutor();
    private EditText destination;
    private TextView status, captureStatus;
    private Button directions, rideApp;
    private LinearLayout historyView, feedbackView;
    private Switch drawerIcon, reviewLocation;
    private ScanCoordinator.Request request;
    private final SharedPreferences.OnSharedPreferenceChangeListener preferencesChanged = (prefs, key) -> {
        if ("history".equals(key)) renderHistory();
        if ("last_scan_status".equals(key)) status.setText(prefs.getString(key, ""));
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        if (state != null) destination.setText(state.getString("destination", ""));
        if (state != null) selectedExportId = state.getString("export_id");
        if (state == null) receiveMapLink(getIntent());
    }

    private void buildUi() {
        LinearLayout page = column();
        page.setPadding(dp(18), dp(18), dp(18), dp(24));
        page.setBackgroundColor(0xfff5f7f4);
        page.addView(label("Snap to Maps", 25));
        page.addView(label("Share a screenshot to read its bottom address and open Google Maps.", 14), spaced());
        feedbackView = column();
        page.addView(feedbackView, spaced());

        page.addView(label("Travel mode", 18), spaced());
        RadioGroup mode = new RadioGroup(this);
        mode.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton bike = new RadioButton(this);
        bike.setText(R.string.mode_bike); bike.setId(R.id.mode_bike); bike.setMinHeight(dp(48));
        RadioButton car = new RadioButton(this);
        car.setText(R.string.mode_car); car.setId(R.id.mode_car); car.setMinHeight(dp(48));
        mode.addView(bike, new LinearLayout.LayoutParams(0, -2, 1));
        mode.addView(car, new LinearLayout.LayoutParams(0, -2, 1));
        mode.check(AppSettings.CAR.equals(AppSettings.mode(this)) ? R.id.mode_car : R.id.mode_bike);
        page.addView(mode);
        mode.setOnCheckedChangeListener((group, id) -> {
            AppSettings.setMode(this, id == R.id.mode_car ? AppSettings.CAR : AppSettings.BIKE);
            updateDirectionsLabel();
        });
        page.addView(label("Used for screenshot shares, capture shortcuts, and reopening history.", 13));

        reviewLocation = buttonSwitch("Review location before navigation");
        reviewLocation.setChecked(AppSettings.reviewLocation(this));
        reviewLocation.setOnCheckedChangeListener((button, enabled) -> {
            AppSettings.setReviewLocation(this, enabled);
            updateDirectionsLabel();
        });
        page.addView(reviewLocation, spaced());
        page.addView(label("Show the route in Google Maps so you can check the destination before tapping Start. "
                + "Applies to shares, capture shortcuts and history. Address text may resolve differently from Rapido's pin.", 13));

        page.addView(label("Capture shortcut", 19), spaced());
        drawerIcon = buttonSwitch("Show additional Scan to Maps icon");
        drawerIcon.setChecked(AppSettings.isShortcutShown(this));
        drawerIcon.setEnabled(Build.VERSION.SDK_INT >= 30);
        drawerIcon.setOnCheckedChangeListener((button, enabled) -> {
            try {
                AppSettings.showShortcut(this, enabled);
                setStatus(enabled ? "Scan to Maps icon enabled. Your launcher may take a moment to refresh."
                        : "Extra icon hidden. The main app and gesture activity remain available.");
            } catch (RuntimeException failure) {
                drawerIcon.setChecked(AppSettings.isShortcutShown(this));
                setStatus("Could not change the launcher icon. Please try again.");
            }
        });
        page.addView(drawerIcon);
        rideApp = button("Choose ride app");
        rideApp.setOnClickListener(view -> chooseRideApp());
        page.addView(rideApp, spaced());
        page.addView(label("The drawer icon returns to this app before scanning. Keep its bottom address card open. "
                + "A gesture can launch the Scan to Maps activity directly over the visible ride app.", 13));
        Button access = button("Set up screen capture");
        access.setEnabled(Build.VERSION.SDK_INT >= 30);
        access.setOnClickListener(view -> explainAccessibility());
        page.addView(access, spaced());
        captureStatus = label("", 13);
        page.addView(captureStatus);
        Button tile = button("Add Scan this screen to Quick Settings");
        tile.setEnabled(Build.VERSION.SDK_INT >= 30);
        tile.setOnClickListener(view -> addScanTile());
        page.addView(tile, spaced());
        page.addView(label("Keep the ride address visible, pull down Quick Settings, then tap Scan this screen. This does not reopen Rapido.", 13));
        page.addView(label("Capture runs only when you trigger it. Screenshot sharing does not need Accessibility access.", 13), spaced());

        Button choose = button("Choose screenshot");
        choose.setOnClickListener(view -> {
            Intent image = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
            try { startActivityForResult(image, PICK_IMAGE); }
            catch (RuntimeException unavailable) { setStatus("No image picker is available."); }
        });
        page.addView(choose, spaced());
        destination = new EditText(this);
        destination.setHint("Detected destination or place");
        destination.setMinLines(2);
        destination.setGravity(Gravity.TOP);
        destination.setTextSize(16);
        page.addView(destination, spaced());
        directions = button("");
        directions.setOnClickListener(view -> openMaps(destination.getText().toString()));
        page.addView(directions);
        updateDirectionsLabel();
        Button search = button("Find place");
        search.setOnClickListener(view -> {
            String place = destination.getText().toString().trim();
            if (place.isEmpty()) { setStatus("Add a place first."); return; }
            try { MapsLauncher.search(this, place); }
            catch (RuntimeException unavailable) { setStatus("Google Maps could not be opened."); }
        });
        page.addView(search);
        Button landmarks = button("Check screenshot landmarks (experimental)");
        landmarks.setOnClickListener(view -> startActivity(new Intent(this, MapLookupActivity.class)));
        page.addView(landmarks, spaced());
        status = label("", 14);
        page.addView(status, spaced());

        page.addView(label("Recent destinations", 20), spaced());
        page.addView(label("Last 50 destinations. Screenshots are not saved in history.", 13));
        historyView = column();
        page.addView(historyView);
        Button export = button("Export history");
        export.setOnClickListener(view -> {
            Intent document = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/csv")
                    .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "snap-maps-history.csv");
            try { startActivityForResult(document, EXPORT_HISTORY); }
            catch (RuntimeException unavailable) { setStatus("No document picker is available."); }
        });
        page.addView(export, spaced());
        Button clear = button("Clear history");
        clear.setOnClickListener(view -> new AlertDialog.Builder(this).setTitle("Clear history?")
                .setMessage("This removes saved destinations and favorites.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear", (dialog, which) -> HistoryStore.clear(this)).show());
        page.addView(clear);
        Button savedEntrances = button("Manage saved entrances");
        savedEntrances.setOnClickListener(view -> manageEntrances());
        page.addView(savedEntrances, spaced());

        page.addView(label("Scan diagnostics", 20), spaced());
        page.addView(label("Last 50 attempts and your feedback, stored on this phone. Logs include destination addresses; screenshots are not saved or uploaded.", 13));
        Button showLog = button("View recent scan log");
        showLog.setOnClickListener(view -> showDebugLog());
        page.addView(showLog, spaced());
        Button exportLog = button("Export debug log");
        exportLog.setOnClickListener(view -> {
            Intent file = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                    .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "snap-maps-debug.json");
            try { startActivityForResult(file, EXPORT_DEBUG); }
            catch (RuntimeException unavailable) { setStatus("No document picker is available."); }
        });
        page.addView(exportLog);
        Button clearLog = button("Clear debug log");
        clearLog.setOnClickListener(view -> new AlertDialog.Builder(this).setTitle("Clear debug log?")
                .setMessage("This removes scan details and feedback. Saved destinations stay in history.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear", (dialog, which) -> { DebugLog.clear(this); renderFeedback(); }).show());
        page.addView(clearLog);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        scroll.addView(page);
        setContentView(scroll);
        refreshSettings();
        renderHistory();
        renderFeedback();
    }

    private void updateDirectionsLabel() {
        if (directions != null) {
            String mode = AppSettings.CAR.equals(AppSettings.mode(this)) ? "car" : "bike";
            directions.setText(AppSettings.reviewLocation(this)
                    ? "Review " + mode + " route" : "Open " + mode + " navigation");
        }
    }

    private void refreshSettings() {
        reviewLocation.setChecked(AppSettings.reviewLocation(this));
        updateDirectionsLabel();
        String selected = AppSettings.prefs(this).getString("capture_app_label", "");
        rideApp.setText(selected.isEmpty() ? getString(R.string.choose_ride_app) : getString(R.string.ride_app_selected, selected));
        if (Build.VERSION.SDK_INT < 30) {
            captureStatus.setText("Screen capture needs Android 11 or newer. You can still share screenshots.");
        } else {
            captureStatus.setText(CaptureService.connected() == null
                    ? "Capture access is off. Set it up once to use the shortcut."
                    : "Capture access is ready.");
        }
        status.setText(AppSettings.prefs(this).getString("last_scan_status", ""));
    }

    private void chooseRideApp() {
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = getPackageManager().queryIntentActivities(query, 0);
        List<ResolveInfo> apps = new ArrayList<>();
        Set<String> packages = new HashSet<>();
        for (ResolveInfo info : resolved) {
            if (info.activityInfo == null) continue;
            String packageName = info.activityInfo.packageName;
            if (!packageName.equals(getPackageName()) && packages.add(packageName)) apps.add(info);
        }
        Collections.sort(apps, (a, b) -> a.loadLabel(getPackageManager()).toString()
                .compareToIgnoreCase(b.loadLabel(getPackageManager()).toString()));
        if (apps.isEmpty()) { setStatus("No launchable apps were found."); return; }
        String[] labels = new String[apps.size()];
        for (int i = 0; i < apps.size(); i++) labels[i] = apps.get(i).loadLabel(getPackageManager()).toString();
        new AlertDialog.Builder(this).setTitle("Choose your ride app")
                .setItems(labels, (dialog, which) -> {
                    AppSettings.setCaptureApp(this, apps.get(which).activityInfo.packageName, labels[which]);
                    refreshSettings();
                }).setNegativeButton("Cancel", null).show();
    }

    private void explainAccessibility() {
        new AlertDialog.Builder(this).setTitle("Enable screen capture")
                .setMessage("Scan to Maps uses Accessibility access to identify the visible app and take a screenshot "
                        + "only when you trigger its capture activity. The bottom address is read on your phone; "
                        + "the screenshot is discarded. The service does not tap buttons or scan in the background.\n\n"
                        + "On the next screen, enable Snap to Maps capture. You can turn it off there at any time. "
                        + "If Android blocks this for an APK, open App info → menu → Allow restricted settings, then return.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Open settings", (dialog, which) -> {
                    try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
                    catch (RuntimeException unavailable) { setStatus("Open Accessibility settings on your phone to enable capture."); }
                }).show();
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (code == PICK_IMAGE) scanPickedImage(data.getData());
        if (code == EXPORT_HISTORY) exportCsv(data.getData());
        if (code == EXPORT_DEBUG) exportDebug(data.getData());
        if (code == EXPORT_ATTEMPT) exportAttempt(data.getData());
    }

    private void scanPickedImage(Uri image) {
        ScanCoordinator.Request next = ScanCoordinator.begin(this, "screenshot_picker");
        if (next == null) { setStatus("Another scan is already running. Please wait."); return; }
        request = next;
        setStatus("Reading bottom address…");
        request.read(this, () -> OcrReader.decode(getApplicationContext(), image), new ScanCoordinator.Listener() {
            @Override public void onAddress(String address) {
                request = null;
                if (isDestroyed() || isFinishing()) return;
                destination.setText(address);
                HistoryStore.save(MainActivity.this, address);
                setStatus("Address ready. Tap navigation to open Maps.");
            }
            @Override public void onError(String message) { request = null; setStatus(message); }
        });
    }

    private void openMaps(String place) {
        if (place.trim().isEmpty()) { setStatus("Add a destination first."); return; }
        openMaps(place, "manual_destination");
    }

    private void openMaps(String place, String source) {
        if (place.trim().isEmpty()) { setStatus("Add a destination first."); return; }
        String logId = DebugLog.begin(this, source);
        try { MapsLauncher.directions(this, place, AppSettings.mode(this), AppSettings.reviewLocation(this), logId); }
        catch (RuntimeException unavailable) { setStatus("Could not open Maps. The address is saved in history."); }
    }

    private void renderHistory() {
        if (historyView == null) return;
        historyView.removeAllViews();
        JSONArray items = HistoryStore.read(this);
        if (items.length() == 0) { historyView.addView(label("No saved destinations yet.", 14), spaced()); return; }
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            String place = item.optString("place");
            boolean favorite = item.optBoolean("favorite");
            LinearLayout row = column();
            row.setPadding(0, dp(12), 0, dp(8));
            row.addView(label(place, 16));
            row.addView(label(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                    .format(new Date(item.optLong("at"))), 12));
            Button open = button("Open in Maps");
            open.setOnClickListener(view -> openMaps(place, "history"));
            row.addView(open);
            Button edit = button("Edit address");
            edit.setOnClickListener(view -> editAddress(place));
            row.addView(edit);
            Button entrance = button("Save entrance / corrected pin");
            entrance.setOnClickListener(view -> saveEntrance(place, ""));
            row.addView(entrance);
            LinearLayout actions = new LinearLayout(this);
            Button star = button(favorite ? "★ Favorite" : "☆ Favorite");
            star.setOnClickListener(view -> HistoryStore.favorite(this, place, !favorite));
            Button remove = button("Remove");
            remove.setOnClickListener(view -> HistoryStore.remove(this, place));
            actions.addView(star, new LinearLayout.LayoutParams(0, -2, 1));
            actions.addView(remove, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(actions);
            historyView.addView(row);
        }
    }

    private void exportCsv(Uri uri) {
        try (OutputStream output = getContentResolver().openOutputStream(uri)) {
            if (output == null) throw new IllegalStateException("No output file");
            output.write("Destination,Favorite,Saved at\n".getBytes(StandardCharsets.UTF_8));
            JSONArray items = HistoryStore.read(this);
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item == null) continue;
                String place = item.optString("place");
                if (place.trim().matches("^[=+@-].*")) place = "'" + place;
                String row = "\"" + place.replace("\"", "\"\"") + "\"," + item.optBoolean("favorite")
                        + ",\"" + new Date(item.optLong("at")) + "\"\n";
                output.write(row.getBytes(StandardCharsets.UTF_8));
            }
            setStatus("History exported.");
        } catch (Exception failure) { setStatus("Could not export history."); }
    }

    private void addScanTile() {
        if (Build.VERSION.SDK_INT >= 33) {
            android.app.StatusBarManager manager = getSystemService(android.app.StatusBarManager.class);
            if (manager != null) manager.requestAddTileService(new android.content.ComponentName(this, ScanTileService.class),
                    "Scan this screen", android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_capture),
                    getMainExecutor(), result -> { if (!isDestroyed()) setStatus("If the tile is available, keep the ride screen open and tap it from Quick Settings."); });
        } else setStatus("Open Quick Settings, tap Edit, then drag Scan this screen into your active tiles.");
    }

    private void editAddress(String place) {
        EditText edit = new EditText(this); edit.setText(place); edit.setMinLines(3);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Edit and retry address").setView(edit)
                .setPositiveButton("Open in Maps", null).setNegativeButton("Cancel", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String changed = edit.getText().toString().trim();
            if (changed.isEmpty()) { edit.setError("Add the destination address."); return; }
            openMaps(changed, "edited_address"); dialog.dismiss();
        }));
        dialog.show();
    }

    private void saveEntrance(String place, String shared) {
        LinearLayout form = column();
        EditText name = new EditText(this); name.setHint("Entrance name, e.g. visitor gate");
        EditText pin = new EditText(this); pin.setHint("Google Maps link or latitude,longitude"); pin.setText(shared);
        form.addView(label(place, 14)); form.addView(name); form.addView(pin);
        form.addView(label("Share the correct pin from Google Maps, or paste its coordinates. Maps links are resolved online when you tap Save. You will choose this entrance on future visits.", 13));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Remember an entrance").setView(form)
                .setPositiveButton("Save", null).setNegativeButton("Cancel", null).create();
        final Future<?>[] work = new Future<?>[1];
        dialog.setOnDismissListener(ignored -> { if (work[0] != null) work[0].cancel(true); });
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String label = name.getText().toString().trim(), input = pin.getText().toString().trim();
            if (label.isEmpty()) { name.setError("Name the entrance."); return; }
            if (input.isEmpty()) { pin.setError("Paste a pin link or coordinates."); return; }
            name.setEnabled(false); pin.setEnabled(false); view.setEnabled(false);
            ((Button) view).setText("Resolving pin...");
            work[0] = pinWorker.submit(() -> {
                LocationTarget result = null;
                try { result = LocationLinkResolver.resolve(input); } catch (Exception unavailable) { /* Explain failure below. */ }
                final LocationTarget target = result;
                runOnUiThread(() -> {
                    if (isDestroyed() || !dialog.isShowing()) return;
                    name.setEnabled(true); pin.setEnabled(true); view.setEnabled(true);
                    ((Button) view).setText("Save");
                    if (target == null) { pin.setError("Could not read a destination pin. Try latitude,longitude or another Maps link."); return; }
                    if (!SavedPlaces.save(this, place, label, target.coordinates())) { pin.setError("Could not save this entrance."); return; }
                    setStatus("Entrance saved. It will be offered for this full address; it will not replace it automatically.");
                    dialog.dismiss();
                });
            });
        }));
        dialog.show();
    }

    private void manageEntrances() {
        JSONArray items = SavedPlaces.read(this);
        if (items.length() == 0) { setStatus("No saved entrances. Use Save entrance beside a destination in history, or share a correct pin from Maps."); return; }
        List<JSONObject> entries = new ArrayList<>(); List<String> names = new ArrayList<>();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null) { entries.add(item); names.add(item.optString("label") + "\n" + item.optString("address")); }
        }
        new AlertDialog.Builder(this).setTitle("Saved entrances").setItems(names.toArray(new String[0]), (dialog, which) -> {
            JSONObject item = entries.get(which);
            new AlertDialog.Builder(this).setTitle(item.optString("label"))
                    .setMessage(item.optString("address") + "\n" + item.optString("coordinates"))
                    .setPositiveButton("Open in Maps", (detail, choice) -> {
                        String id = DebugLog.begin(this, "saved_entrance");
                        try { MapsLauncher.send(this, item.optString("address"), item.optString("coordinates"),
                                AppSettings.mode(this), AppSettings.reviewLocation(this), id); }
                        catch (RuntimeException unavailable) { setStatus("Maps could not open. The saved entrance is still available."); }
                    })
                    .setNeutralButton("Remove", (detail, choice) -> SavedPlaces.remove(this, item.optString("address"), item.optString("label")))
                    .setNegativeButton("Close", null).show();
        }).setNegativeButton("Close", null).show();
    }

    private void chooseAttempt() {
        JSONArray items = DebugLog.read(this);
        List<JSONObject> attempts = new ArrayList<>(); List<String> names = new ArrayList<>();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            attempts.add(item); names.add(DateFormat.getDateTimeInstance().format(new Date(item.optLong("at")))
                    + "\n" + item.optString("address", "No address read"));
        }
        new AlertDialog.Builder(this).setTitle("Choose an attempt").setItems(names.toArray(new String[0]), (dialog, which) -> {
            JSONObject item = attempts.get(which);
            List<String> options = new ArrayList<>();
            boolean hasAddress = !item.optString("address").isEmpty();
            if (hasAddress) { options.add("Retry Maps with the same settings"); options.add("Edit address and retry"); options.add("Remember corrected entrance"); }
            options.add("Export this attempt");
            new AlertDialog.Builder(this).setTitle("Attempt actions").setItems(options.toArray(new String[0]), (action, index) -> {
                if (hasAddress && index == 0) {
                    String id = DebugLog.begin(this, "retry"); DebugLog.event(this, id, "retry_of", item.optString("id"));
                    try { MapsLauncher.directions(this, item.optString("address"), item.optString("mode", AppSettings.BIKE), item.optBoolean("review"), id); }
                    catch (RuntimeException unavailable) { setStatus("Maps could not open. The destination remains saved."); }
                } else if (hasAddress && index == 1) editAddress(item.optString("address"));
                else if (hasAddress && index == 2) saveEntrance(item.optString("address"), "");
                else {
                    selectedExportId = item.optString("id");
                    Intent file = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "snap-maps-attempt.json");
                    try { startActivityForResult(file, EXPORT_ATTEMPT); }
                    catch (RuntimeException unavailable) { setStatus("No document picker is available."); }
                }
            }).setNegativeButton("Cancel", null).show();
        }).setNegativeButton("Close", null).show();
    }

    private void exportAttempt(Uri uri) {
        try (OutputStream output = getContentResolver().openOutputStream(uri)) {
            if (output == null || selectedExportId == null) throw new IllegalStateException("No selected attempt");
            output.write(DebugLog.export(this, selectedExportId).getBytes(StandardCharsets.UTF_8));
            setStatus("Selected attempt exported. It includes that attempt's address and feedback.");
        } catch (Exception failure) { setStatus("Could not export that attempt. It may have been cleared or replaced."); }
        finally { selectedExportId = null; }
    }

    @Override protected void onNewIntent(Intent intent) { super.onNewIntent(intent); setIntent(intent); receiveMapLink(intent); }

    private void receiveMapLink(Intent intent) {
        if (intent == null || !Intent.ACTION_SEND.equals(intent.getAction()) || !"text/plain".equals(intent.getType())) return;
        String shared = intent.getStringExtra(Intent.EXTRA_TEXT);
        if (shared == null || shared.length() > 4096) { setStatus("Share one Google Maps pin link."); return; }
        JSONArray history = HistoryStore.read(this);
        List<String> addresses = new ArrayList<>();
        for (int i = 0; i < history.length(); i++) {
            JSONObject item = history.optJSONObject(i);
            if (item != null) addresses.add(item.optString("place"));
        }
        if (addresses.isEmpty()) { setStatus("Save or scan the destination address first, then share its corrected Maps pin."); return; }
        new AlertDialog.Builder(this).setTitle("Which address is this corrected pin for?")
                .setItems(addresses.toArray(new String[0]), (dialog, which) -> saveEntrance(addresses.get(which), shared))
                .setNegativeButton("Cancel", null).show();
    }

    private void renderFeedback() {
        if (feedbackView == null) return;
        feedbackView.removeAllViews();
        JSONObject item = DebugLogData.pending(DebugLog.read(this));
        if (item == null) return;
        final String id = item.optString("id");
        feedbackView.addView(label("Did this destination open correctly?", 18));
        feedbackView.addView(label(DateFormat.getDateTimeInstance().format(new Date(item.optLong("at")))
                + " · " + item.optString("source").replace('_', ' ') + "\n" + item.optString("address"), 14), spaced());
        LinearLayout answers = new LinearLayout(this);
        Button yes = button("Yes"), no = button("No"), unsure = button("Not sure");
        yes.setOnClickListener(view -> saveFeedback(id, "correct"));
        unsure.setOnClickListener(view -> saveFeedback(id, "not_sure"));
        no.setOnClickListener(view -> new AlertDialog.Builder(this).setTitle("What went wrong?")
                .setItems(new String[] {"Address text was wrong", "Text was correct, location was wrong", "Maps did not open"},
                        (dialog, which) -> saveFeedback(id, new String[] {"address_wrong", "location_wrong", "maps_not_opened"}[which]))
                .setNegativeButton("Cancel", null).show());
        answers.addView(yes, new LinearLayout.LayoutParams(0, -2, 1));
        answers.addView(no, new LinearLayout.LayoutParams(0, -2, 1));
        answers.addView(unsure, new LinearLayout.LayoutParams(0, -2, 1));
        feedbackView.addView(answers);
        feedbackView.addView(label("Your answer is saved with this attempt in the local debug log.", 13));
    }

    private void saveFeedback(String id, String answer) {
        DebugLog.feedback(this, id, answer);
        renderFeedback();
    }

    private void showDebugLog() {
        JSONArray items = DebugLog.read(this);
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            text.append(DateFormat.getDateTimeInstance().format(new Date(item.optLong("at"))))
                    .append(" · ").append(item.optString("source").replace('_', ' ')).append('\n')
                    .append(item.optString("address", "No address read")).append('\n')
                    .append("Stage: ").append(item.optString("last_stage").replace('_', ' ')).append('\n');
            JSONArray events = item.optJSONArray("events");
            JSONObject last = events == null || events.length() == 0 ? null : events.optJSONObject(events.length() - 1);
            if (last != null) text.append(last.optString("detail")).append('\n');
            text.append("Feedback: ").append(item.optString("feedback", "Not answered").replace('_', ' ')).append("\n\n");
        }
        TextView content = label(text.length() == 0 ? "No scan attempts recorded yet." : text.toString(), 14);
        content.setPadding(dp(18), dp(12), dp(18), dp(12));
        content.setTextIsSelectable(true);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        new AlertDialog.Builder(this).setTitle("Recent scan log").setView(scroll)
                .setNeutralButton("Choose attempt", (dialog, which) -> chooseAttempt())
                .setPositiveButton("Close", null).show();
    }

    private void exportDebug(Uri uri) {
        try (OutputStream output = getContentResolver().openOutputStream(uri)) {
            if (output == null) throw new IllegalStateException("No output file");
            output.write(DebugLog.export(this).getBytes(StandardCharsets.UTF_8));
            setStatus("Debug log exported. It includes destination addresses; share it only when you choose.");
        } catch (Exception failure) { setStatus("Could not export debug log."); }
    }

    private LinearLayout column() { LinearLayout view = new LinearLayout(this); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private TextView label(String text, int size) {
        TextView view = new TextView(this); view.setText(text); view.setTextSize(size);
        view.setTextColor(0xff273c31); return view;
    }
    private Button button(String text) {
        Button view = new Button(this); view.setText(text); view.setAllCaps(false); view.setMinHeight(dp(48)); return view;
    }
    private Switch buttonSwitch(String text) {
        Switch view = new Switch(this); view.setText(text); view.setMinHeight(dp(48)); view.setTextSize(15); return view;
    }
    private LinearLayout.LayoutParams spaced() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(10), 0, dp(8)); return params;
    }
    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }
    private void setStatus(String message) { status.setText(message); AppSettings.recordStatus(this, message); }

    @Override protected void onStart() {
        super.onStart();
        AppSettings.prefs(this).registerOnSharedPreferenceChangeListener(preferencesChanged);
        renderHistory();
        renderFeedback();
    }
    @Override protected void onResume() { super.onResume(); refreshSettings(); }
    @Override protected void onStop() {
        AppSettings.prefs(this).unregisterOnSharedPreferenceChangeListener(preferencesChanged);
        if (request != null) {
            request.cancel();
            request = null;
            AppSettings.recordStatus(this, "Scan cancelled. Choose the screenshot again when ready.");
        }
        super.onStop();
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("export_id", selectedExportId);
        state.putString("destination", destination.getText().toString());
        super.onSaveInstanceState(state);
    }
    @Override protected void onDestroy() { pinWorker.shutdownNow(); super.onDestroy(); }
}
