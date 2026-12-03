# Real-device evaluation checklist

This is a checklist, not a report of passing tests. Record outcomes and evidence separately in TEST_REPORT.md. Unchecked items remain pending. The guides are unreviewed, and guide match is a geometric comparison rather than an artistic assessment.

## Evaluation record

Record APK version/build hash, date, device/model, Android/API version, screen size/density, finger or stylus model, language, font scale, theme, power-saving mode, steps, expected result, actual result and screenshot/video where useful. Exclude private drawings and backup files from shared reports unless the owner consents.

## First use and navigation

- [ ] Fresh installation opens without a crash on a physical Android 8/API 26 device and Android 16/API 36 device, or document unavailable coverage.
- [ ] Arabic layout is RTL; switching to English changes labels and layout to LTR. Restart preserves the chosen language.
- [ ] Onboarding completes with finger input; calibration requires a drawable sample, allows clearing and skipping, and can be repeated later.
- [ ] Stylus-only mode ignores finger drawing; a supported stylus works. Unsupported stylus devices offer a usable finger-input path.
- [ ] Home, Library, Gallery and Settings survive rotation, background/resume and process recreation without a navigation crash.
- [ ] Content-loading failure has a visible recovery action. Settings-loading failure cannot leave an endless spinner.

## Training and scoring

- [ ] Both script packs display drills, isolated letters, available forms/joins and word practice; missing material is reported rather than silently substituted.
- [ ] Trace shows a guide; Recall can reveal/hide it; Free hides drawing aids during the attempt.
- [ ] Replay follows the original guide strokes in order. Replay and scoring cannot append accidental strokes.
- [ ] Undo/redo/clear work; switching mode clears the prior attempt; a blank attempt cannot be submitted.
- [ ] Dots and a very short tap render. Long and rapid strokes stay responsive; stylus pressure changes are handled without spikes.
- [ ] A traced reference, reversed stroke, missing stroke, wrong letter and random scribble give understandable differences. No conclusion about artistic beauty is shown.
- [ ] Feedback overlay remains understandable with color perception differences. Feedback and controls are readable in Arabic and English.
- [ ] Saving a score updates progress and review dates. At least two successful FREE attempts on different local days are required for mastery; repeated same-day attempts do not qualify.
- [ ] Family-map unlocking follows the 70% rule; the Library remains available for voluntary practice.
- [ ] Review queues, due dates and streaks are checked around local midnight and after timezone changes. Do not falsify a user study by changing device time and calling it real-user validation.

## Version 0.2 personalization and history

- [ ] Change the daily target between 5, 10 and 20 submitted attempts; restart and confirm it persists. Completed progress never exceeds the selected target.
- [ ] Favorite a guide, use the favorites filter, and search its Arabic/Latin name. Search ignores Arabic diacritics and tatweel. Clear the query to return to the full filtered list.
- [ ] Draw a lesson stroke, open and dismiss its history, then submit. The draft and its input tool must survive the history sheet.
- [ ] Adjust guide opacity and the grid, leave the lesson and reopen it; preferences persist without interrupting an active stroke.
- [ ] Calibrate with finger, then with a stylus; verify each tool retains its independent profile. A calibration run must use one tool consistently.
- [ ] Compare history for the same guide only. Switching app language changes dates and percentage formatting; mixed-guide history does not show a combined skill score.
- [ ] Simulate a recoverable storage error in a test environment and retry; progress, artwork and daily counts must resume observing updates.

## Studio, export and recovery

- [ ] Drawing supports nib width/angle, ink/paper choices and guides; tap marks and long strokes render correctly.
- [ ] Mirror and 2/4/8-fold symmetry work live. Three layers preserve ordering, visibility and saved strokes.
- [ ] Two-finger pan/zoom does not leave a stray stroke. Reset view restores a useful viewport.
- [ ] Square/wallpaper format changes keep all stored coordinates valid. Existing artwork is not corrupted after resizing.
- [ ] Undo/redo/clear and delete confirmation behave as labelled.
- [ ] Draw, wait at least one second for autosave, background the app, recreate the process, and reopen the same artwork. Confirm title, strokes, layers, paper and guides survive.
- [ ] Leave an artwork immediately after drawing, then reopen it. Confirm the leave-save path does not create duplicates or lose the final stroke.
- [ ] PNG exports at a 3000-pixel maximum side with correct proportions; PDF opens in a separate viewer. Hidden layers and UI guides are excluded.
- [ ] Share grants the receiving app access to the image. Cancelling the document picker or share sheet does not crash or alter artwork.
- [ ] Invalid saved artwork shows a recoverable error. Starting blank is an explicit user action and does not silently overwrite corrupt data.
- [ ] Size limits and insufficient storage/memory produce a visible failure. A failed export does not claim success.

## Data and reminders

- [ ] Export a backup, alter progress and artwork, restore it, and compare all intended records and preferences. Restore replaces rather than merges local data.
- [ ] Cancel restore, choose a malformed file, unsupported schema, over-20-MiB file, duplicate IDs, invalid score and invalid canvas; existing data remains unchanged.
- [ ] After more than 20 attempts on one item, only 20 detailed attempts remain while total attempts and full practice-day history are preserved.
- [ ] Backup/restore busy states prevent duplicate/conflicting UI actions and return to a usable screen on failure.
- [ ] Enable reminders, deny and grant permission, and disable them. Verify behavior on Android versions before and after API 33.
- [ ] Check reminder delivery after the scheduled evening time; record OS/battery delays rather than claiming exact delivery.
- [ ] Restore and delete-all disable/cancel reminders. Delete-all clears local data and settings but preserves separately exported files.

## Accessibility, performance and release gates

- [ ] TalkBack can navigate onboarding, settings and lesson feedback; drawing's visual limits are explained.
- [ ] At 200% font size, important labels and primary actions remain usable in both languages and themes; keyboard does not cover the artwork title field permanently.
- [ ] Touch targets meet 48 dp; reduce-motion and haptic preferences are respected. Contrast is reviewed without relying on color alone.
- [ ] Measure cold start, frame timing, ghost-pen animation and touch-to-pixel latency on a named physical device. Targets are goals until measured; an emulator is not physical-device latency evidence.
- [ ] A qualified calligrapher reviews guides and feedback; record reviewer/date and remaining errors before calling content approved.
- [ ] Run a consented real-user calibration study separately. Do not describe synthetic fixtures as ten real participants.
- [ ] Before publication: replace the placeholder application ID, supply real publisher/contact details, review privacy text and licenses, configure release signing, complete actual store requirements and confirm publication approval. Publishing remains pending until those steps occur.
