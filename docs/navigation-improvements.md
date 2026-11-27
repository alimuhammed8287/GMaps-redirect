# Navigation improvements: agreed scope and build preflight

Unreleased source changes following the address/feedback work. No new APK or Android build has been run for this scope. The existing installed release remains v1.4.

## Implemented in source

1. Quick Settings Scan this screen tile. Uses a user-triggered capture activity, collapses the panel, and avoids launching the selected ride app for the tile entry point. Android 14 uses PendingIntent startActivityAndCollapse; older supported releases use the earlier method. Setup access and the existing drawer/gesture paths are retained.
2. Address-quality review. City/state-only, short place/locality and visibly truncated/unreadable text go to a separate internal review activity. This is an explainable text rule, not confidence or geographic verification. The user can edit/confirm or cancel. Waiting/cancelling review is not counted as Maps failure or destination feedback eligibility.
3. Named saved entrances. A full normalized address can have multiple labels/coordinates. Future matching addresses offer the entrances for explicit selection; similar addresses are not fuzzily substituted. Entries can be opened or removed from Manage saved entrances.
4. Corrected pin reception. Share a Google Maps text link to Snap to Maps, choose which saved address it corrects, name the entrance and save. Coordinate-bearing links parse locally; short links use bounded HTTPS HEAD redirects to allowlisted Maps hosts on a worker. Failed links, camera-only coordinates and ambiguous endpoints are not guessed. Async completion is ignored after dialog dismissal or activity destruction.
5. Recovery without re-OCR. History supports Edit address and Save entrance. Debug attempt actions support retry with that attempt's mode/review settings, edit/retry, remember a corrected entrance and export one selected attempt. Editing creates a new saved destination and preserves the original history/favorite entry.
6. Selected-attempt export. JSON contains only that attempt plus app/device metadata. Cleared/evicted attempts do not fall back to exporting other records. The selected export ID survives activity recreation.
7. Extraction fixes across layouts. Star Captain marketing controls are excluded, connected standalone house-number lines are kept, PG/hostel/office/enterprise headings gain address evidence, and same-sized one-word landmarks are preserved. Earlier battery/Google/control-word fixes and Reached/Start/Complete/End/Finish Ride support remain.
8. Experimental nearby-place lookup. An internal map-check screen reads label suggestions from a bounded map-region crop using on-device OCR. The user edits/selects a name and city before querying Android Geocoder. API 33+ uses its asynchronous API; older releases use a worker. Timeout, unavailable provider, no matches, replacement queries and leaving/destroying the screen are handled. Results are explicitly unverified references. Inspecting them opens a search pin, never automatic trip navigation. No own Google Maps Platform key is configured or required for this adapter; the phone's provider availability/accuracy is not guaranteed.
9. Map-pin diagnostic experiment. tools/map_pin_experiment.py locates red marker candidates and can fit a flat Mercator similarity transform from manually verified, non-collinear anchor points, with independent checkpoints and optional ground truth. Estimates never enter the app's navigation path. Four synthetic projection/calibration tests cover the maths, not real screenshot accuracy.

## Measured checks

- 82 standalone JVM tests passed: 21 address selection, 4 quality review, 14 capture timing, 12 log/feedback/export model, 4 landmark-name filtering, 6 link resolver, 9 coordinate parsing, 6 Maps URLs and 6 saved-entrance model.
- Four Python calibration tests passed. On the supplied 720x1600 screenshot, the red marker detector found one candidate with tip approximately (536.5, 603), and a red label above it. This is a pixel-detection result, not a GPS estimate.
- The supplied short Maps link resolved successfully through the new Java resolver to an explicit destination coordinate. The reference coordinate/report and screenshot stay outside the repository; they are not calibration anchors or navigation guesses.
- All 35 Java source/test files and tool Python syntax parsed. Manifest ownership and whitespace checks passed. APK verifier expectations were expanded to 26 production classes and 82 JUnit tests; CI now includes the four Python tests as part of the next authorized build.

## Remaining and next approved build

- Obtain explicit build approval, bump app/workflow/verifier versions together (suggested v1.5 / code 6), run Android compilation/lint and CI tests, inspect the actual APK components/DEX, check the existing permanent signing certificate, publish the correctly versioned signed artifact, and report exact results.
- Test on Redmi Note 12 5G / Android 14: tile with the trip already visible, drawer/gesture entry, share image versus share text, review cancellation/rotation and competing scans, both modes and review reversals, remembered entrances, short-link errors/cancellation, individual export after clear/rotation, provider timeout/no-result/replaced queries, and returning from reference Maps views.
- Automatic geographic candidate validation and reliable drop-GPS recovery from screenshots are NOT complete. Nearby labels are looked up as references only; label positions are not proven landmark anchors. Need the zoomed screenshot, reliable reference points and an independent error measurement before considering automatic routing from an estimated pin. No paid Places API or map account is configured.
- Android can stop work; this adds recovery/diagnostics and avoids interruptions, not an uninterruptible background service. No floating overlay, continuous scanning, or new location permission is added.

References: Android TileService/Quick Settings documentation; Android Geocoder availability/accuracy guidance; Google Maps URL destination/mode docs; Google Maps world/pixel Mercator coordinate concepts.
