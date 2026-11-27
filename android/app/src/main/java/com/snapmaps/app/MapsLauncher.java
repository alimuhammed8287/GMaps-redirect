package com.snapmaps.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

final class MapsLauncher {
    private MapsLauncher() { }

    static void directions(Context context, String place, String mode) {
        directions(context, place, mode, AppSettings.reviewLocation(context));
    }

    static void directions(Context context, String place, String mode, boolean review) {
        directions(context, place, mode, review, DebugLog.begin(context, "manual_or_history"));
    }

    static void directions(Context context, String place, String mode, boolean review, String logId) {
        HistoryStore.save(context, place);
        DebugLog.destination(context, logId, place, mode, review);
        String reason = AddressQuality.reviewReason(place);
        if (!reason.isEmpty() || SavedPlaces.matching(context, place).length() > 0) {
            DebugLog.event(context, logId, "review_required", reason.isEmpty() ? "Choose a saved entrance or use the address." : reason);
            Intent check = new Intent(context, RouteReviewActivity.class).putExtra("address", place)
                    .putExtra("mode", mode).putExtra("review", review).putExtra("log_id", logId)
                    .putExtra("generation", ScanCoordinator.generation());
            if (!(context instanceof Activity)) check.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(check);
            return;
        }
        send(context, place, place, mode, review, logId);
    }

    static void send(Context context, String address, String target, String mode, boolean review, String logId) {
        Uri uri = Uri.parse(MapsUrl.directions(target, mode, review));
        // Save before handing off, including when Maps is unavailable and the user must retry.
        HistoryStore.save(context, address);
        DebugLog.destination(context, logId, address, mode, review);
        DebugLog.event(context, logId, "route_target", target);
        DebugLog.event(context, logId, "maps_requested", "Requested Maps handoff; destination correctness is unverified.");
        try {
            open(context, uri);
            DebugLog.event(context, logId, "maps_intent_sent", "No immediate launch error. This does not confirm Maps appeared.");
        } catch (RuntimeException failure) {
            DebugLog.event(context, logId, "maps_launch_failed", failure.getClass().getSimpleName());
            throw failure;
        }
    }

    static void search(Context context, String place) {
        String logId = DebugLog.begin(context, "place_search");
        DebugLog.destination(context, logId, place, AppSettings.mode(context), true);
        DebugLog.event(context, logId, "maps_requested", "Requested place search, not turn-by-turn navigation.");
        try {
            open(context, Uri.parse("https://www.google.com/maps/search/").buildUpon()
                    .appendQueryParameter("api", "1").appendQueryParameter("query", place.trim()).build());
            DebugLog.event(context, logId, "maps_intent_sent", "Destination correctness is unverified.");
        } catch (RuntimeException failure) {
            DebugLog.event(context, logId, "maps_launch_failed", failure.getClass().getSimpleName());
            throw failure;
        }
    }

    private static void open(Context context, Uri uri) {
        Intent intent = new Intent(Intent.ACTION_VIEW, uri).setPackage("com.google.android.apps.maps");
        if (!(context instanceof Activity)) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { context.startActivity(intent); }
        catch (ActivityNotFoundException missingMaps) {
            intent.setPackage(null);
            context.startActivity(intent);
        }
    }
}
