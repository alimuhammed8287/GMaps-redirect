package com.snapmaps.app;

import android.app.Activity;
import android.app.KeyguardManager;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;

/** An explicit confirmation screen for weak text or multiple user-saved entrances. */
public final class RouteReviewActivity extends Activity {
    private EditText address;
    private boolean sent;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        sent = state != null && state.getBoolean("sent");
        if (sent) { finish(); return; }
        String original = getIntent().getStringExtra("address");
        if (original == null || original.trim().isEmpty()) { finish(); return; }
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        page.setPadding(pad, pad, pad, pad);
        page.setFitsSystemWindows(true);
        text(page, "Check destination", 24);
        String reason = AddressQuality.reviewReason(original);
        text(page, reason.isEmpty() ? "Choose the entrance you want, or use the address below." : reason, 16);
        address = new EditText(this);
        address.setGravity(Gravity.TOP);
        address.setMinLines(3);
        address.setText(state == null ? original : state.getString("edited", original));
        page.addView(address);
        text(page, "The screenshot does not supply Rapido's exact GPS pin. Check the location in Maps.", 14);
        JSONArray entrances = SavedPlaces.matching(this, original);
        for (int i = 0; i < entrances.length(); i++) {
            JSONObject place = entrances.optJSONObject(i);
            if (place == null) continue;
            Button entrance = button("Use saved entrance: " + place.optString("label"));
            entrance.setOnClickListener(view -> open(original, place.optString("coordinates")));
            page.addView(entrance);
        }
        Button use = button("Open this address in Maps");
        use.setOnClickListener(view -> open(address.getText().toString().trim(), address.getText().toString().trim()));
        page.addView(use);
        Button landmarks = button("Check nearby places (experimental)");
        landmarks.setOnClickListener(view -> startActivity(new android.content.Intent(this, MapLookupActivity.class)));
        page.addView(landmarks);
        Button cancel = button("Cancel");
        cancel.setOnClickListener(view -> finish());
        page.addView(cancel);
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(page);
        setContentView(scroll);
    }

    private void open(String label, String target) {
        KeyguardManager lock = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        if (sent || label.isEmpty() || target.isEmpty()) return;
        if (ScanCoordinator.busy() || getIntent().getLongExtra("generation", -1) != ScanCoordinator.generation()
                || (lock != null && lock.isKeyguardLocked())) {
            Toast.makeText(this, "This review is no longer current. Open the destination again from history.", Toast.LENGTH_LONG).show();
            finish(); return;
        }
        try {
            MapsLauncher.send(this, label, target, getIntent().getStringExtra("mode"),
                    getIntent().getBooleanExtra("review", false), getIntent().getStringExtra("log_id"));
            sent = true;
            finish();
        } catch (RuntimeException unavailable) {
            Toast.makeText(this, "Maps could not open. The address is saved in history.", Toast.LENGTH_LONG).show();
        }
    }

    private Button button(String label) {
        Button button = new Button(this); button.setText(label); button.setAllCaps(false); return button;
    }
    private void text(LinearLayout page, String label, int size) {
        TextView text = new TextView(this); text.setText(label); text.setTextSize(size); page.addView(text);
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        if (address != null) state.putString("edited", address.getText().toString());
        state.putBoolean("sent", sent);
        super.onSaveInstanceState(state);
    }
    @Override protected void onDestroy() {
        if (!sent && isFinishing()) DebugLog.event(this, getIntent().getStringExtra("log_id"), "review_cancelled", "User left the review without requesting Maps.");
        super.onDestroy();
    }
}
