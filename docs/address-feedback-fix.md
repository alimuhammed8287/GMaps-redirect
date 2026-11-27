# Address filtering, route review and feedback log (unreleased)

## Confirmed scope implemented

- AddressExtractor matches whole controls instead of deleting address lines containing battery, Google or drop-location words. Reached and Start Ride join the existing Complete/End/Finish Ride footers.
- Optional Review location before navigation setting defaults off. With it enabled, the Maps directions URL retains Bike/Car but omits automatic navigation. Screenshot shares and capture snapshot the setting; manual/history routes use the current setting.
- ScanCoordinator allocates a log ID per accepted scan. Logs record settings, extracted text, stages and errors. Capture records changes in observed window identity and the distinction between requesting Maps and seeing it visible. Manual routes, history and place search also have their own attempts.
- Inline feedback appears in the normal app when the user returns: correct, not sure, address text wrong, correct text/wrong location, or Maps did not open. Each answer is bound to the displayed log ID, timestamp and destination. No notification or overlay is added.
- View/export/clear controls manage the latest 50 attempts, with at most 20 events per attempt. JSON export includes app version, Android SDK/device, addresses, events and feedback. The app performs no automatic upload and records no screenshot or source-image URI. Clearing the debug log does not clear history; late callbacks cannot recreate removed entries.

## Validation

- 46 standalone JVM unit tests passed: 17 address extraction, 14 capture timing, 6 Maps URL, 9 debug-log model cases.
- Five of the new extraction cases fail against the previous extractor. They reproduce loss of the battery landmark, Google/Doddanekundi and other address control-word fragments, plus missing Start Ride footer handling. All pass against the updated extractor.
- The screenshot case uses manually transcribed text/geometry. It does not test real OCR recognition.
- All 19 production/test Java files and verifier Python syntax parsed; git diff whitespace check passed.
- Source review covered shared screenshots, capture requests, manual/history routes, setting reversals, request snapshots, feedback across multiple attempts, clearing/eviction during callbacks and separation of technical visibility from user accuracy feedback.
- APK verifier now expects all 15 production classes, log/review settings and 46 passing tests.

## Still pending

No new APK built, version bumped, Android lint/full compilation run, or device/emulator test performed for this scope. Ali requires separate approval before an APK build. Next approved build must bump the app version and workflow/verifier artifact expectations, then verify the actual signed APK and existing permanent certificate.

Redmi Note 12 5G / Android 14 checks still needed: share the original parcel screenshot; use the capture shortcut while the address is visible (including Maps picture-in-picture); try Bike/Car with review on and off; return to the app and answer feedback; export/read/clear logs; retry after switching or locking the phone.

Correct text still does not supply Rapido pin coordinates. A wrong Google Maps match may persist; route review and user feedback help identify it. Pending scan stages after a process kill remain the last persisted observations, not proof of a specific failure. This update does not make Android background work uninterruptible.

## Expanded follow-up scope

See [navigation improvements](navigation-improvements.md) for the later source changes, updated 82 JVM / 4 Python test results and remaining APK/device checks. The 46-test result above records the earlier stage, not the final expanded suite.
