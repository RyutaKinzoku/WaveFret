# Checking who hands over to whom with TLA+

Where several things run at once, these models list their steps, and TLA+'s
checker, TLC, tries every order the steps can happen in. Tests cannot.

They check the models, not the Kotlin. When a function named at the top of a
model changes, change the model in the same commit and run them all again.

## Running them

The app does not need TLA+ to build. Get `tla2tools.jar` (1.8.0) from the
[TLA+ releases](https://github.com/tlaplus/tlaplus/releases), then:

```
docs/tla/check.sh /path/to/tla2tools.jar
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
| `CameraTakes` (52) | `TheCameraIsOffWhenTheScreenSaysSo` | `bindsEveryAnswer` | yes |
| | `EveryTakeCanBeStopped` | `anyEndClearsTheNewest` | yes |
| | `NothingCutsATakeShort` | `flipsWhileRecording`, `staysReadyWhileChanging` | yes |
| | `TheScreenNoticesTheEnd` | `screenIgnoresTheEnd` | yes |
| `ListenStart` (35) | `StopReachesEveryListener` | `startsTwice` | yes |
| | `NothingListensAfterLeaving` | `waitOutlivesTheScreen` | yes |
| | `StoppedListenersClose` | `neverCloses` | |
| `VideoPlayer` (1,075) | `ReadyMeansThereIsAPlayer` | `hearsOldLoads` | yes |
| | `NothingPollsAfterLeaving` | `hearsAfterLeaving` | yes |
| | `LoadingEnds` | `noTimeLimit` | |
| `HearLesson` (20) | `APlayingLessonCanBeStopped`, `TheLessonIsNotTakenForThePlayer` | `cleansUpLate` | yes |
| | `TheMicrophoneComesBack` | `neverEnds` | |

The same orders on the real code: `HandoverScreenTest`, `MicrophoneTurnsTest`
and `NewestTakeTest`. CameraX itself cannot run in those tests, so
`EveryTakeCanBeStopped` is tested on `NewestTake`, and a take cut short by a
camera still changing (`staysReadyWhileChanging`) only in the model.

`JamThreads` is older and is run by itself with
`java -cp /path/to/tla2tools.jar tlc2.TLC JamThreads`. `Fixed = FALSE` is the
app up to 0.28.0 and breaks `TheRecapIsNotSkipped`, `OnlyHeardTurnsCount` and
`NoSharedCheck`; `Fixed = TRUE` is 0.28.1 and later, and everything holds. What
one set can contain is checked on the real code instead, by
`JamConductorTest.everyPossibleSetKeepsItsPromises`.

## Audit of the whole app (0.32.1)

Each row goes through the four questions of the `code-standards` skill: (1) two
actors at once, (2) something shared, (3) a gap between check and use, (4) real
harm. The first "no" ends it.

| Code | Actors | Shared | Decision |
|---|---|---|---|
| `JamActivity`, `JamSession`, `TuneUpWatch` | screen, band, microphone | the set, its end | modelled: `JamThreads` |
| `PracticeActivity` runs and plucks, `AudioRecordPcmSource` | new listener, one still closing | the microphone | modelled: `MicrophoneHandover` |
| `PracticeActivity`, `LessonEditorActivity` "Hear" | player, a stopped sound ending | button, `hearingJob` | modelled: `HearLesson` |
| `CameraXVideoRecorder`, `RecorderActivity` video | player, CameraX | camera, newest take | modelled: `CameraTakes` |
| `ListenActivity`, `PlaybackCaptureService` | player, Android's answer | `listeningJob` | modelled: `ListenStart` |
| `YouTubePlayAlongPlayer` | player, web page | player state, poller | modelled: `VideoPlayer` |
| `PracticeActivity` end card closing | player, dismiss message | `openSummary`, `offeredDrill` | no (3): the message is handled before anything a later run posts |
| `PracticeActivity` pause between tricky passes | player, timer | `trickyDrill` | no (3): `stopPractice` cancels the timer on the same thread |
| `PlayAlongActivity` | player, microphone, player position | the session | no (3): all on the main thread, cancelled in `stopPlaying` |
| `EarTrainingActivity` | player, sound, microphone | the question | no (3): all on the main thread, cancelled before each new question |
| `TunerActivity` | player, microphone | `GuidedTuner` | no (3): all on the main thread; its microphone is in `MicrophoneHandover` |
| `SongLibraryActivity`, song reading | player, reader | the progress dialog | no (3): the dialog blocks the screen and Cancel cancels the work |
| `TapRhythmSheet`, `RiffPartDialog` | player, a stopped sound ending | the speaker | no (4): two sounds overlap for a moment |
| `DailyReminder`, `SetlistRepository`, `ImportedExercisesRepository` | player, reminder, a reader | saved songs and results | no (3): every write is on the main thread |
