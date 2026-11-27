package com.snapmaps.app;

import android.annotation.TargetApi;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Explicit user action; collapses Quick Settings without reopening the ride app. */
@TargetApi(24)
public final class ScanTileService extends TileService {
    @Override public void onStartListening() {
        Tile tile = getQsTile();
        if (tile == null) return;
        tile.setLabel("Scan this screen");
        tile.setState(Tile.STATE_INACTIVE);
        if (Build.VERSION.SDK_INT >= 29) tile.setSubtitle(CaptureService.connected() == null ? "Set up capture" : "Capture ready");
        tile.updateTile();
    }

    @Override public void onClick() {
        super.onClick();
        if (isLocked()) unlockAndRun(this::launch); else launch();
    }

    private void launch() {
        Intent scan = new Intent(this, CaptureActivity.class).setAction(CaptureActivity.ACTION_VISIBLE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 70, scan,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        } else launchBeforeAndroid14(scan);
    }

    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
    @SuppressWarnings("deprecation")
    private void launchBeforeAndroid14(Intent scan) {
        // The PendingIntent overload does not exist before API 34. Android 14+
        // never reaches this compatibility call, including when targetSdk is 35.
        if (Build.VERSION.SDK_INT < 34) startActivityAndCollapse(scan);
    }
}
