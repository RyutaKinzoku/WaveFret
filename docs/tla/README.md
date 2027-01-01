# Checking who hands over to whom with TLA+

Where several things run at once, these models list their steps, and TLA+'s
checker, TLC, tries every order the steps can happen in. Tests cannot.

They check the models, not the Kotlin. When a function named at the top of a
model changes, change the model in the same commit and run them all again.

## Running them

The app does not need TLA+ to build. Get `tla2tools.jar` (1.8.0) from the
[TLA+ releases](https://github.com/tlaplus/tlaplus/releases), then:

```
mkdir -p ~/.local/share/tlaplus    # put tla2tools.jar here
docs/tla/check.sh                  # or give the jar's path
```

It checks each model as the app is now, then puts each known mistake back and
expects the property beside it to break. It takes about 10 seconds.

## Models

"Up to 0.32.0" marks the mistakes the app really had. The others only prove
that the property can fail.

| Model | Property | Mistake that breaks it | Up to 0.32.0 |
|---|---|---|---|
| `MicrophoneHandover` (3,889 states) | `AtMostOneMicrophone` | `waitsOnlyForTheLast` (practice), `waitsForNobody` (other screens) | yes |
| | `CancelledListenersStop`, `AListenerGetsItsTurn` | `neverCloses` | |
| `CameraTakes` (64) | `TheCameraIsOffWhenTheScreenSaysSo` | `bindsEveryAnswer` | yes |
| | `EveryTakeCanBeStopped` | `anyEndClearsTheNewest` | yes |
| | `ASoundTakeIsShown` | `anyEndStopsTheScreen` | |
| | `NothingCutsATakeShort` | `flipsWhileRecording`, `staysReadyWhileChanging` | yes |
| | `TheScreenNoticesTheEnd` | `screenIgnoresTheEnd` | yes |
| `HearLesson` (20) | `APlayingLessonCanBeStopped`, `TheLessonIsNotTakenForThePlayer` | `cleansUpLate` | yes |
| | `TheMicrophoneComesBack` | `neverEnds` | |

The same orders on the real code: `HandoverScreenTest`, `MicrophoneTurnsTest`
and `NewestTakeTest`. CameraX itself cannot run in those tests, so
`EveryTakeCanBeStopped` is tested on `NewestTake`, and a take cut short by a
camera still changing (`staysReadyWhileChanging`) only in the model.

`JamThreads` is older and calls its mistakes `Fixed = FALSE`: that is the
app up to 0.28.0 and breaks `NoRingingStringStartsASet`, `OnlyHeardTurnsCount` and
`NoSharedCheck`; `Fixed = TRUE` is 0.28.1 and later, and everything holds. The first
jam's question (0.44) adds two mistakes the app never had: `listensWhileAsking`
breaks `NothingListensBeforeTheAnswer`, and `answerTakesTheRinging` breaks
`NoRingingStringStartsASet`. What one set can contain is checked on the real code instead, by
`JamConductorTest.everyPossibleSetKeepsItsPromises`.

## Audit of the whole app (0.32.1)

Each row goes through the four questions of the `code-standards` skill: (1) two
actors at once, (2) something shared, (3) a gap between check and use, (4) real
harm. The first "no" ends it.

| Code | Actors | Shared | Gap | Harm | Decision |
|---|---|---|---|---|---|
| JamActivity.kt:190, `JamSession`, `TuneUpWatch` | screen, band, microphone | the set and its end | the microphone sees the set gone before it knows it ended | results skipped | modelled: `JamThreads` |
| PracticeActivity.kt:1133 going on to the jam (0.37) | player, the next screen's microphone | the string still ringing | plucked → next screen listening | the band starts unasked | modelled: `JamThreads`, whose microphone may now start by waiting for quiet |
| AudioRecordPcmSource.kt:44, PracticeActivity.kt:586, PracticeActivity.kt:692 | new listener, one still closing | the microphone | told to stop → closed | two listeners at once | modelled: `MicrophoneHandover` |
| PracticeActivity.kt:656, `LessonEditorActivity.hearFrom` | player, a stopped sound ending | button, `hearingJob` | stopped → tidied up | a sound that cannot be stopped, the wrong tab | modelled: `HearLesson`; a repeat (0.43) only changes which note is shown, not the order of events |
| CameraXVideoRecorder.kt:51, RecorderActivity.kt:255 | player, CameraX | camera, newest take, what the screen says | asked → answered; stopped → saved | recording that cannot be stopped | modelled: `CameraTakes` |
| `ListenActivity.startListening` (0.50) | player, the permission answer | `listeningJob` | none: all on the main thread, and a second start is ignored |  | no (3); `ListenStart` modelled the wait for a video's sound, gone in 0.50 |
| PracticeActivity.kt:1070 closing | player, dismiss message | `openSummary`, `offeredDrill` | none: handled before anything a later run posts |  | no (3) |
| PracticeActivity.kt:791 pause between passes | player, timer | `trickyDrill` | none: `stopPractice` cancels it on the same thread |  | no (3) |
| PlayAlongActivity.kt:194 | player, microphone, song position | the session | none: all on the main thread, cancelled in `stopPlaying` |  | no (3) |
| EarTrainingActivity.kt:303 | player, sound, microphone | the question | none: all on the main thread, cancelled before each question |  | no (3) |
| TunerActivity.kt:165 | player, microphone | `GuidedTuner` | none: all on the main thread |  | no (3) |
| SongLibraryActivity.kt:567, SongLibraryActivity.kt:703 | player, reader | the progress dialog | none: the dialog blocks the screen, Cancel cancels the work |  | no (3) |
| SongLibraryActivity.kt:632 import | player, a second import | the saved songs | import → save | none: each import saves its own song | no (4) |
| `PracticeController`, listening on a background thread since 0.35 | a new run, the one just stopped | what the controller remembers of the last note | none: a run listens only while it holds the microphone's turn, which it gives back after its last buffer |  | no (3) |
| `TapRhythmSheet`, `RiffPartDialog` | player, a stopped sound ending | the speaker | stopped → silent | none: two sounds overlap for a moment | no (4) |
| RecorderActivity.kt:289 sound takes | player | `RecordingSessionController` | none: starts and stops at once on the main thread |  | no (3) |
| `SetlistRepository`, `ImportedExercisesRepository`, `DailyReminder` | player, reminder, a reader | saved songs and results | none: every write is on the main thread |  | no (3) |
| `FollowActivity.start` (0.38) | player, band, microphone | the run | none: the screen and the listener are on the main thread, cancelled together; the band only writes to its own stream; the microphone is taken in turns |  | no (3) |
| `FollowActivity.findNotes`, then the guitar (0.39) | player, microphone, band | the microphone, the run | none: the band starts only after the finding job has ended, and the microphone is taken in turns |  | no (3) |
| `WaveFretActivity.startPlaying`, the tuner before a screen (0.39) | the tuner, the next screen | the microphone | told to stop → closed | two listeners at once | covered by `MicrophoneHandover`: the screen is created only when the tuner has gone |
| `ReadingActivity.onRight` (0.38) | player, microphone, timer | the note shown | none: all on the main thread, and nothing counts while the timer runs |  | no (3) |
| `NeckActivity.onRight`, then the practice under it (0.55) | player, microphone, timer, the next screen | the note shown, the microphone, a string still ringing | none on the screen: all on the main thread, and nothing is asked while the timer runs; the practice is created only when this screen has gone |  | no (3); the microphone is covered by `MicrophoneHandover`, and `OpenEPluck` waits for quiet |
| `ChordsActivity.startListening` (0.40) | player, listener on a background thread | the chord being checked | heard → shown | another chord's notes shown | no (4): a result is shown only if its check is still the one on screen, and stopping cancels it on the main thread |
| `ChordsActivity.hearChord` (0.38) | player, a stopped chord ending | the speaker | stopped → silent | none: two sounds overlap for a moment, and nothing is scored | no (4) |
| `PracticeActivity.askHowToShare` (0.42) | player, the file being written | the file in the cache | written → sent | none: the dialog closes on the choice, and the same song gives the same file | no (4) |
| `JamActivity.placePlayer` (0.44) | player, microphone | whether the question is open, the string still ringing | answered → listening | a set starts unasked, at a level nobody chose | modelled: `JamThreads` |
| `JamActivity.adjustLevel`, `MineralsActivity.askToStartAt` (0.44) | player, a set being saved | the saved profile | none: every save is on the main thread, and the set is over before its recap shows |  | no (3) |
| `PracticeActivity.startLoop` (0.44) | player, timer between rounds | `barLoop` | none: `stopPractice` cancels the timer on the same thread |  | no (3) |
| `PlayedNotes` (0.45) | player, reminder, widget | the notes played each day | none: every write is on the main thread, and broadcasts arrive there too |  | no (3) |
| `TodayWidget.draw` (0.45) | a screen left, midnight, restart, clock change | the widget, the next midnight alarm | none: all on the main thread; each draws the whole widget from the saved files and replaces the one alarm |  | no (3) |
| `PracticeActivity.share` as audio (0.46) | player, the file being made | the file in the cache | making → sent | none: a dialog covers the screen until it is made, and cancelling deletes what was written |  | no (4) |
| `NameChordActivity.startListening` (0.46) | player, listener on a background thread | the name shown | heard → shown | none: only the listener names chords, and stopping cancels it on the main thread |  | no (4) |
| `MemorizeActivity.start` (0.48) | player, synth, microphone, the practice screen left behind | the phrase being learned, the microphone, the saved list | none: sound, silence and listening follow each other in one coroutine that leaving or stopping cancels; results are handled on the main thread; leaving the practice screen cancels its listener first, and `MicrophoneTurns` lets one source record at a time |  | no (3) |
| `ProgressBackup.restoreStaged`, `recover` (0.49) | one restore; the phone can die during it, but then nothing else runs | the saved progress | none: a dialog covers the screen, a lock lets one file job run at a time, and an unfinished restore is undone before any screen opens |  | no (1): every step at which it can die is tried on the real code by `ProgressBackupTest` |
| `HandCardGate.open` (0.51) | player, microphone | whether a card opened, the microphone | reading → listening | none: all on the main thread, and the screen asks for a card before it listens |  | no (3) |
| `Metronome`, `SynthNotePlayer`, `MusicStream`, `MlKit*Recognizer`, `HabitActivity` | the caller and its own work | nothing another caller can reach |  |  | no (2) |

Line numbers are those of 0.32.1.
