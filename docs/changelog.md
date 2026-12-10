# Changelog

## Project Milestone 3

### Ramsha Oad - (CR-01 Room Closure)
- Room closures (CR-01): `RoomClosure` model, closure storage and a shared `isRoomClosed(roomId, slot)` check in `CampusPlanData`, and `ClosureService` to add, remove, list and check closures. Duplicate closures are rejected, and overlapping closures act as their union. ([#60](https://github.com/chylsy/seng300-group-project/issues/60), [#61](https://github.com/chylsy/seng300-group-project/issues/61), [#62](https://github.com/chylsy/seng300-group-project/issues/62))
- Main menu option 7, "Manage room closures", with add, remove and list. Changes go through the undo history. (issue number once created)
- `ClosureServiceTest` covering closure rules, boundaries, union behavior, `deepCopy`, preserved events and responses, and undo/redo. ([#63](https://github.com/chylsary/seng300-group-project/issues/63))

### Changed
- `CampusPlanData.deepCopy()`, `restoreFrom()` and `loadSeedIfEmpty()` now include closures, so undo and redo restore them.

### Design notes
- NEEDS_REPLAN stays derived from current closures and is not stored on `Event`.

### Sara Affara - (CR-01 Attendance + CR-02 Replacement Confirmation)
- Added closure-aware attendance validation in `AttendanceService`. ACCEPTED responses are now rejected for events whose room is closed during the scheduled time and therefore require replanning. (https://github.com/chylsy/seng300-group-project/commit/44e9d08f928164d70a52ab46cec55723b56a6528)
- Added `ReplanService` and `ReplanHistory` to support replacement-plan confirmation. Room-only replacements preserve attendance responses, while date or time changes reset responses to PENDING as required by CR-02. (https://github.com/chylsy/seng300-group-project/commit/5be7a84a9634bb557d4de07699741afacddd61ec)
- Added "Replan a scheduled event" to the draft-events menu, including replacement previews, replacement confirmation, and keep-or-cancel handling when no valid replacement exists. (https://github.com/chylsy/seng300-group-project/commit/7ec287a690029cf55e4b5fb7828ddad1c9efebd8)

### Changed
- Updated attendance validation to enforce CR-01 room-closure rules before recording ACCEPTED responses.
- Added replacement-plan preview and confirmation support to the CLI workflow for scheduled events requiring replanning.

### Design notes
- Attendance acceptances remain separate from closure management. Closure checks are performed during attendance validation rather than storing an additional event state.
- Response handling during replanning follows CR-02 rules: room-only changes preserve responses, while date or time changes reset responses to PENDING.

## Nadine Torres - (CR-02 preview screen and replan)
- Replacement alternatives (CR-02): 'SchedulingService.suggestReplacements(eventId)' lists five replacement plans for SCHEDULED events using its original invitees, duration, features, min attendance, and date window. The current room and time are excluded and the events own reservation does not conflict with it. Draft, cancelled, and unknown events are rejected.([#70](https://github.com/chylsy/seng300-group-project/commit/feff77ad5b8255e50aedef21844597d4a3898109))

- Replacement Preview (CR-02): 'PreviewReplacement' and 'SchedulingService.replacementPreview(eventId,roomId,slot)' shows current and proposed room and time, eligible students, students losing eligibility, and responses that would reset to PENDING when date or time changes. Room only change will keep all responses. Preview screen changes no data.([#70](https://github.com/chylsy/seng300-group-project/commit/feff77ad5b8255e50aedef21844597d4a3898109))

- menu option 11."Replan a scheduled event": lists alternatives, previews the chosen one before asking for confirmation. when no alternatives are valid, it shows rejection counts and offers the option to keep or cancel the event.([#70](https://github.com/chylsy/seng300-group-project/commit/feff77ad5b8255e50aedef21844597d4a3898109))

- 'ReplacementAndPreviewTest' unit tests covering AC-10-1 to AC-10-12. tests the excluded plans, rejected rooms/events, eligibility changes, response resets, previews change no data, no result case.([#70](https://github.com/chylsy/seng300-group-project/commit/feff77ad5b8255e50aedef21844597d4a3898109))

## Changed 

- 'SuggestionGenerator': added new 'generate(event, excludedRoomId, excludedSlot)' - skips one room and time
- 'SchedulingService': now keeps the 'eligibilityRule' so the preview can check each student at the proposed and current times

## Design notes 
- replacement alternatives reuse FR04 suggestion instead of a separate search so that both use the same room eligibility and rules
- preview is a read only screen that does not change data. applying the replacement is a separate confirm step
- responses only reset with date or time changes. 

### Parth Singh — CR-02 Replacement History and Undo/Redo

- Added a service-level replacement path that records the previous room, time slot, and attendance responses. A date or time change resets active responses to `PENDING`, while a room-only change preserves them.
- Added `ReplanningHistoryTest` coverage for undo and redo, failed replacement validation, and saving and reloading history. [PR #74](https://github.com/chylsy/seng300-group-project/pull/74)
- Known limitation: CLI replacement confirmation uses `ReplanService` and does not append the event's rescheduling history. See `KI-01`.

### Favour Iheanyichukwu - (CR-01 / CR-02 P2-to-P3 Migration & Persistence)
- Bumped `JsonDataStore` `SCHEMA_VERSION` from `1` to `2` while keeping `P2_SCHEMA_VERSION = 1` supported on load, allowing P2 saved files (including `sample-data/p2-baseline.json`) to load cleanly without manual edits.
- Added automatic pre-migration backup (`<filename>.p2.bak` via `createMigrationBackup()` / `getMigrationBackupPath()`) before the first migrated save of a P2 file, throwing `StorageException` and leaving the original P2 file untouched if the backup fails.
- Added `serializeClosures()` / `deserializeClosures()` and `serializeReplanHistory()` / `deserializeReplanHistory()` in `JsonDataStore` to persist and validate `RoomClosure` records and `CampusPlanData.getReplanHistory()` entries across restarts.
- Added 4 P3 tests in `PersistenceAndStorageTest` (`AC-09-F1` to `AC-09-F4`) covering P3 closures/replanHistory round-trip, P2 baseline loading and `.p2.bak` backup, corrupt closure room references, and failed backup protection.

### Changed
- Updated `JsonDataStore.deserialize()` to accept both `schemaVersion` `1` and `2`, treat missing `closures`/`replanHistory` in P2 files as empty, and flag pending migration backups.

### Design notes
- Keeping migration and backup inside `JsonDataStore` preserves the `DataStore` interface so `InMemoryDataStore` and `StorageService` continue working without interface changes.



## Project Milestone 2:

### Delivered features

**FR-04: Scheduling suggestions**
- Added the `Suggestion` and `SuggestionResult` domain classes, holding the room, interval, eligible and ineligible students with reasons, the top five suggestions, and the rejectedForRoom and rejectedForAttendance counts. ([#27](https://github.com/chylsy/seng300-group-project/issues/27))
- Added `SuggestionGenerator`, which tries every 30-minute start in the event's date window against every room, applies room checks first (capacity, required features, overlapping SCHEDULED events), then eligibility checks, and ranks by eligible count, date and time, unused seats, and room ID. ([#30](https://github.com/chylsy/seng300-group-project/issues/30))
- Added `SchedulingService.suggest(eventId)`, which rejects unknown event IDs and delegates to the generator without changing any data. ([#30](https://github.com/chylsy/seng300-group-project/issues/30))
- Added the "Get scheduling suggestions" option to the draft events menu in the console UI. ([#30](https://github.com/chylsy/seng300-group-project/issues/30))
- Added `Event.schedule(roomId, slot)`, which moves a DRAFT to SCHEDULED. ([#30](https://github.com/chylsy/seng300-group-project/issues/30))

**FR-04: Eligibility rule** (Nadine)
-Added 'AvailabilityEligibilityRule' the 'EligibilityRUle' implementation used by the 'SuggestionGenerator'. A student is eligible for a slot only if their availability covers the entire slotand they have not accepted another SHEDULED event that overlaps it.'ineligibleReason(event, studentId, slot)' returns null for ineligible students otherwise it returns 'not available at that time' or 'already accepted another event at that time'.availability is checked first([#36]https://github.com/chylsy/seng300-group-project/commit/253f0b43cea39c9ad7791e40518f9d0f9f57ac66)
-Time slots are halp open so events that are back to back do not conflict. PENDING or DECLINED response, cancelled events, events the student is not invited to, and the event being planned do not make a student ineligible. Eligibility check does not modify any data. ([#36]https://github.com/chylsy/seng300-group-project/commit/253f0b43cea39c9ad7791e40518f9d0f9f57ac66)
- Added 'EligibilityAvailabilityRuleTest' with 18 unit tests covering AC-04-13 to AC-04-22. Reason is reported when both checks fail and the 5/6 eligible student case run on 'SuggestionGenerator' ([#36]https://github.com/chylsy/seng300-group-project/commit/253f0b43cea39c9ad7791e40518f9d0f9f57ac66)
- Added the FR-04 eligibility rows to traceability.csv ([#42]https://github.com/chylsy/seng300-group-project/commit/4348dd5095dd7cd53db8c3327f24ede24ad470d4)


**FR-05: Confirm and cancel** (Mckenzie)
- Added `EventPlanningService.confirm(eventId, roomId, slot)`, which first checks that the event is a DRAFT, 
  the room exists and is free, the time fits the event, and enough invitees are available, and only then moves the event to SCHEDULED. ([#8](https://github.com/chylsy/seng300-group-project/issues/8), [PR #36](https://github.com/chylsy/seng300-group-project/pull/36))
- Added `EventPlanningService.cancel(eventId, confirmed)`, which only works on a SCHEDULED event, needs the user to confirm, and then sets the status to CANCELLED and frees the room. ([#8](https://github.com/chylsy/seng300-group-project/issues/8), [PR #36](https://github.com/chylsy/seng300-group-project/pull/36))
- Added "Confirm event" and "Cancel event" to the draft events menu in the console UI (options 6 and 7). ([#8](https://github.com/chylsy/seng300-group-project/issues/8))

**FR-06: Attendance responses** (Sara)

- Added `AttendanceService`, providing attendance-response operations for scheduled events, including recording and validating PENDING, ACCEPTED, and DECLINED responses. (https://github.com/chylsy/seng300-group-project/commit/ab8ba60d309a9990c7b460ba9dbdced4f901ba0e)
- Implemented attendance validation rules that reject ACCEPTED responses when the student is unavailable for the full event interval. 
- Implemented attendance conflict detection that prevents a student from ACCEPTING overlapping scheduled events. 
- Added support for releasing commitments by changing an ACCEPTED response to PENDING or DECLINED. 
- Added attendance-response functionality to the console UI through new menu options for recording and viewing responses. 
- Added `AttendanceServiceTest` with automated tests covering: valid ACCEPTED responses, unavailable students, overlapping accepted events, accepted-attendance counts, PENDING releasing conflicts, DECLINED releasing conflicts. (https://github.com/chylsy/seng300-group-project/commit/6b7989a5dcc3fc79ab863e6ef01bdc1bf4477238)
- Added comments and documentation to `AttendanceService` and `AttendanceServiceTest` to improve maintainability and explain business rules. 

**FR-07: Event list and roster CSV export** (Favour)
- Added `EventRosterService` with `listAll()` (sorted by window-start date then ID), `listByStatus(EventStatus)`, `get(eventId)`, and `exportRosterCsv(eventId)` which produces a UTF-8 CSV with header `student_id,name,email,response` and RFC 4180-compliant quoting of commas, double-quotes, and newlines.
- Added menu option **6 — Event list and roster** to the console UI with four sub-options: list all events, filter by status, show event detail with per-invitee responses, and print the CSV roster to stdout.
- Added `EventRosterServiceTest` with 16 automated unit tests covering all AC-07-01 to AC-07-16 (sorting, status filtering, detail retrieval, CSV header, one-row-per-invitee, default PENDING response, comma/quote/newline quoting, and NotFoundException on bad IDs).

**FR-08: Undo and redo** (Parth)
- Added `u` and `r` to undo and redo the last 20 successful changes in the current session. A new successful change clears the redo history, and a failed change preserves it. [#11](https://github.com/chylsy/seng300-group-project/issues/11)
- Added `CommandHistoryTest` for history capacity, failed changes, redo after undo, and restoring a room reservation and attendance responses after saving and restarting.
- Added `sample-data/p2-baseline.json` as the P2 sample dataset for migration testing.


### Design changes

- Added the `EligibilityRule` interface (`ineligibleReason(Event, String, TimeInterval)`), so suggestion logic does not depend on the concrete rule and can be tested with a stub. 
- Added the planned P2 classes `Suggestion`, `SuggestionResult`, `SuggestionGenerator` and `SchedulingService` to the class diagram. `EligibilityRule` and its implementation were not in the P1 diagram.
- Updated the class diagram to replace the planned `AttendanceService` placeholder with the delivered implementation, including its dependency on `CampusPlanData`.
- Implemented FR-08 using the Command pattern. `CommandHistory` manages the undo and redo stacks, and `SnapshotCommand` implements `Command` by capturing the application state before and after each successful change.
- TODO (All): any changes made to UMl, add them here

### Resolved defects

- TODO: list your defects here
- Fixed CLI startup so the app loads saved data, offers seed data when empty, saves from the menu and on exit, and shows errors instead of crashing. Added a run command to the README. ([PR #29](https://github.com/chylsy/seng300-group-project/pull/29))
- Rewrote README with build, run, data file, seed data, and reset/backup steps. ([PR #31](https://github.com/chylsy/seng300-group-project/pull/31))
- Added FR-02 interval validation: availability must be on 30-minute boundaries, within 08:00–22:00, on one date, with start before end. Unknown students now raise NotFoundException. Added tests for each rule. ([PR #41](https://github.com/chylsy/seng300-group-project/pull/41))
- Corrected `traceability.csv` rows that pointed to tests that did not exist, and updated the issue numbers for the Room and FR-04 rows.
- Added traceability mappings for FR-06 acceptance criteria and automated tests.
- Corrected attendance validation so unavailable students cannot ACCEPT scheduled events.
- Corrected attendance conflict handling so overlapping accepted commitments are rejected.
- Corrected attendance commitment handling so PENDING and DECLINED responses release previously accepted reservations.
- Added FR-01,FR-02,FR-03 to requirements.pdf which were missing from P1
- Fixed JSON loading so saved events retain their status, room, time slot, and attendance responses after restarting.


## Project Milestone 1:

### Delivered features

**FR-03: Persistence and storage** (Favour)
- Added `DataStore` interface (`exists()`, `load()`, `save()`) to decouple persistence from domain and service logic. ([#5](https://github.com/chylsy/seng300-group-project/issues/5))
- Added `JsonDataStore` for UTF-8 JSON persistence of students, rooms, availability, and events, with `schemaVersion` validation, duplicate-ID detection, and atomic temp-file writes (`ATOMIC_MOVE` with `REPLACE_EXISTING` fallback) so failed saves never corrupt existing files. ([#5](https://github.com/chylsy/seng300-group-project/issues/5))
- Added `InMemoryDataStore` using deep-copy snapshots for isolated unit testing without disk I/O. ([#5](https://github.com/chylsy/seng300-group-project/issues/5))
- Added `StorageService` coordinating application startup (`startApp()`), saving (`save()`), and seed loading (`loadSeed()`) into empty datasets. ([#5](https://github.com/chylsy/seng300-group-project/issues/5))
- Added `CorruptDataException` to report malformed JSON, missing/unsupported schema versions, and invalid stored references without overwriting valid data. ([#5](https://github.com/chylsy/seng300-group-project/issues/5))
- Added `PersistenceAndStorageTest` with 13 automated unit and integration tests covering `InMemoryDataStore`, `JsonDataStore`, `StorageService`, corrupt data handling, and seed loading. ([#5](https://github.com/chylsy/seng300-group-project/issues/5))
