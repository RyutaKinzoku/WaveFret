# WaveFret quality model (ISO/IEC 25010:2023)

This document maps each product-quality characteristic of ISO/IEC 25010:2023
to what WaveFret does about it, how that is verified, and what is still
open. It is updated with every release; the current state is **0.49.0**.

Verification legend: **UT** = JUnit unit test, **RT** = Robolectric screen
test (`ScreenRenderTest`, renders every screen in light/dark),
**LINT** = Android lint (must be clean), **DEV** = manual on-device check.

---

## 1. Functional suitability

| Sub-characteristic | How WaveFret meets it | Verified by |
|---|---|---|
| Functional completeness | Every roadmap feature v0-v4 ships: recorder, tuner, practice (wait/tempo), song import (ASCII tab, MusicXML/.mxl), difficulty and progression. | UT per feature package |
| Functional correctness | Pitch matching ±40 cents, YIN with harmonic-lock rejection, hit confirmation that refuses to count a sustained note twice, beat windows of ±½ beat, streaks computed in local time. | UT (300+ tests, all green at every GREEN commit) |
| Functional correctness (transcription) | Note decoding, windowing, resampling and tempo estimation are unit-tested against synthetic signals and synthetic model outputs; a harmonic-rich bass line is transcribed end to end. Real-song accuracy is not yet measured. | UT, DEV pending |
| Functional correctness (0.11) | A note on the same string as the previous one, or a repeated note, only counts after a detected pluck attack, so ringing strings and fading tails can't play the lesson for you. | UT (`NotePluckDetector`, `HitConfirmer`, sessions, `PracticeController`) |
| Functional correctness (0.12) | Finished lessons are never recommended again; the next suggestion is the easiest unfinished one. Re-plucked notes stay separate notes, quiet recordings are transcribed, full songs keep only the bass line. Pasted, photographed and web tabs are normalised before parsing. | UT (`ExerciseProgression`, `PracticeSummaryBuilder`, `MonophonicTranscriber`, `BassLineExtractor`, `AsciiTabParser`, `TextGridBuilder`, `TabLineGapFiller`) |
| Functional correctness (0.13) | Drawn tab staffs and bass-clef sheet music are read from page images; video tabs are merged across frames; a tab lesson is lined up with a recording note by note (exact pitch, then octave) so play-along uses the tab's notes. Checked with drawn test pages, synthetic frames and note sequences, and the staff finder against a real screenshot of a Guitar Pro PDF. | UT (`StaffFinder`, `StaffLineEraser`, `DrawnTabReader`, `NotationStaffReader`, `ScoreImageReader`, `ScannedSongAssembler`, `VideoTabCollector`, `VideoTabLessonBuilder`, `LessonSynchronizer`, `AsciiTabParser`) |
| Functional correctness (0.14) | Clefs are told apart and only bass-clef staffs of piano/vocal scores are read; the clef, key signature and time signature are skipped and key signatures follow the standard order; light-on-dark video tabs are read; the synthesized bass sounds at the exact pitch of each note. Checked with drawn test pages, synthetic frames, YIN on the synthesized notes, and the clef and note reading against a real 100-dpi piano/vocal PDF (all 12 bass staffs found, header symbols no longer read as notes). | UT (`ClefDetector`, `StaffHeaderFinder`, `NotationStaffReader`, `ScoreImageReader`, `LuminanceImage`, `VideoFrameTabReader`, `PluckedStringSynthesizer`, `LessonPlaybackSchedule`) |
| Functional correctness (0.15) | Tab strips laid over a video with pale staff lines are read (the light panel is found and its faint lines count as staff lines); the synthesized bass is smooth (its tone stays near the note, not kilohertz above it) yet keeps the overtones a phone speaker needs; Settings shows the installed version. Checked with synthetic frames, the staff finder against two real screenshots of a bass cover's tab strip (no staff found before, the 4-line staff after), and a tone measurement of the synthesized notes. | UT (`PaperPanelFinder`, `LuminanceImage`, `VideoFrameTabReader`, `PluckedStringSynthesizer`, `ScreenRenderTest`) |
| Functional correctness (0.15.1) | Rests, flag and beam gaps, repeat dots and merged time-signature digits are not read as notes (hollow noteheads must have a closed middle; merged time signatures are skipped); piano bar lines are not stems; wide scanned key signature sharps apply; notes on bold ledger lines are read. Checked note by note against a real 100-dpi piano/vocal PDF: 100 of 103 bass notes right, 1 false note (before: about 1 in 4 wrong). | UT (`NotationStaffReader`, `StaffHeaderFinder`) |
| Functional correctness (0.16) | Lessons can carry a written rhythm: rests delay the notes after them, are spelled in standard values and take their own slot on the staff; playback leaves rests silent and plays each note for its length; tempo mode expects no note during a rest; scores keep their rests (quantised to sixteenths, long silences capped); editing keeps the rhythm consistent; the format stores it. The song path lists 27 songs in four stages. | UT (`LessonRhythm`, `NoteValue`, `LessonTimeline`, `LessonPlaybackSchedule`, `TempoModePracticeSession`, `NoteEventsLessonBuilder`, `TabTextParser`, `TabTextWriter`, `LessonEditor`, `TabStaffLayout`, `BuiltInExercises`, `SongsToLearn`, `ScreenRenderTest`) |
| Functional correctness (0.17) | The library shows the songs to learn not yet saved (under All and To learn, matched by title or artist, recognised whatever their case and spacing) and a found tab keeps the song's title; ear training asks notes of its level only, offers the right number of distinct choices including the answer, scores and keeps a streak, and moves up a level after five right in a row. | UT (`SongLibraryQuery`, `EarTrainingQuiz`, `NoteMapper`, `ScreenRenderTest`) |
| Functional correctness (0.18) | A played note counts once it is read steadily (not on a passing wrong reading), once per pluck; pitches too far between two notes count as none; the mystery note is accepted in any octave; only a question's first answer is scored, and showing the answer before playing counts as wrong. The microphone only listens after the synthesized notes end. | UT (`PlayedNoteListener`, `EarTrainingQuiz`, `NoteMapper`, `ScreenRenderTest`) |
| Functional correctness (0.19) | Each tempo-mode hit is timed from the first matching reading (not the one that confirms it), less the detection delay, against its beat in the written rhythm; a repeated note is timed from its new pluck; ±60 ms counts as on time; the summary gives the median offset and the median spread around it. | UT (`TempoModePracticeSession`, `HitTiming`, `TimingSummary`, `PracticeDisplayFormatter`) |
| Functional correctness (0.20) | Whole jams are played in tests with simulated bassists on a phone with a hidden 160 ms delay and the band in the microphone: a good player has at least 93% of their notes heard, the delay is learned to within 30 ms, someone a semitone off is credited at most 8% and never moves up, and players of three abilities settle at the edge of theirs. Every composed riff is checked for playability over 4,000 riffs. | UT (`JamSession`, `JamConductor`, `RiffComposer`, `RiffJudge`, `BassListener`, `BandArranger`, `BandRenderer`, `DelayEstimator`), RT (`JamScreenTest`) |
| Functional correctness (0.21) | The daily reminder comes at the chosen clock time, across midnight and clock changes, once a day, never on a day already played; it survives a restart and leaves nothing behind when turned off. | UT (`ReminderPlanner`), RT (`DailyReminder` with real alarms and notifications, `JamScreenTest`) |
| Functional correctness (0.21.1) | On the phone's speaker the riff to copy is louder than the keyboards in the range such a speaker can play, a player 15 times softer than the band's bass is still heard, and a kept riff never overwrites another lesson. | UT (`BandRenderer`, `BassListener`, `ImportedExercisesRepository`), RT (`JamScreenTest`) |
| Functional correctness (0.22.0) | An ASCII tab gets its note lengths and silences from letters, a count or bar spacing; a guess is marked as one, and a tab without bar lines gets no invented rhythm. A tapped rhythm (20 ms unsteady, 66-128 BPM) comes back as the lengths and rests that were meant. | UT (`AsciiTabRhythmReader`, `TapRhythm`, `LessonEditor`), RT (`ScreenRenderTest`) |
| Functional correctness (0.23.0) | A riff only counts as yours after a run from memory at full speed; steps done are never lost, a stalled step slows down after three rough runs, and practising a part or a slow run never counts towards mastering the whole lesson. The bundled melodies are checked note for note. | UT (`Showpiece`, `Setlist`, `SetlistRows`, `PartyRiffs`, `Exercise.excerpt`), RT (`ScreenRenderTest`) |
| Functional correctness (0.24.0) | The synthesized bass keeps its pitch, loses half to 95% of its loudness in two seconds and its brightness sooner, is damped rather than cut, never repeats a stroke exactly, and keeps the overtones a phone speaker can play. Whole simulated jams still pass with it. | UT (`PluckedStringSynthesizer`), jam simulations |
| Functional correctness (0.25.0) | The app follows a Spanish phone, falls back to English for other languages, and keeps a language chosen in Settings together with the text size; every text exists in both languages (lint), and titles stored in English keep the player's progress. | UT (`AppLanguage`, `ShownNames`, `SongLibraryQuery`), RT (`LanguageScreenTest`, `DailyReminderTest`), lint |
| Functional correctness (0.26.0) | Whatever the player is asked for in the jam, the same riff was played to them just before, with a counted bar in between, for good, fair and struggling players alike; the count ends on the first note. Tempo-mode lessons start at half speed and move up one speed per run of 80% or more; slow runs keep their own scores and never overwrite the lesson's tempo. | UT (`JamConductor`, `JamPrompt`, `JamSession`, `PracticeSpeed`), RT (`JamScreenTest`, `ScreenRenderTest`) |
| Functional correctness (0.27.0) | A jam set brings at most one new skill, a riff not nailed is followed by one from an earlier skill, and over many simulated players the level settles within two of what they can play, with at least 3.2 of 5 riffs nailed, wherever they start. | UT (`JamConductor`) |
| Functional correctness (0.28.0) | Each of 15 levels has one mineral, collected when the level is finished and never lost when the jam gets easier; the last level can be finished, and a good player is still heard at its speed (at least 90% of notes). The tuner chimes at the media volume for each string and differently for the last. | UT (`MineralProgress`, `JamConductor`, `JamSession`, `TuneChime`), RT (`JamScreenTest`) |
| Functional correctness (0.28.1) | In every order the jam's threads can run in, the results are never skipped by a ringing string, only turns that were heard count, and a broken speaker ends the set. Every possible set has six riffs, hears each one before asking for it, asks at most three times and brings at most one new skill. | TLA+ model (`docs/tla`), UT (`TuneUpWatch`, `JamSession`, `JamConductor`) |
| Functional correctness (0.29.0) | The home screen opens the next riff that can be practised, and leaves one that needs a tab or a part to the list. The next step starts by itself after a visible count of 8 beats. The open E starts a run but is never taken for its first note, and can't start one over a riff just learned. | UT (`Setlist`, `SetlistRows`, `PluckStartedSession`, `TempoModePracticeSession`), RT (`RiffPathScreenTest`) |
| Usability (0.30.0) | While playing, the whole tab shows at up to twice the normal text size on a 360 x 740 dp screen, and notes never cover the strings' names. The trophy marks only what was just learned or mastered, and a new player sees no row of zeros. | UT (`SummaryIcon`), RT (`RiffPathScreenTest`) |
| Reliability (0.31.0) | A song or page that fails to load, or a song that takes over 15 seconds, says so and can be tried again. At the largest text size on a 360 x 640 dp screen no button in the add-song or note sheet is squeezed. | RT (`NothingStuckScreenTest`); being offline on a device not yet checked |
| Learnability (0.32.0) | One bad place no longer costs a whole piece: it is found from the misses, practised in at most 7 short passes, and leads back to the piece. | UT (`TrickyPassageTest`, `TrickyDrillTest`), RT (`TrickyBitScreenTest`); whether it helps a player not yet checked |
| Functional correctness (0.32.1) | Whatever finishes late (a stopped sound, a closing microphone, a saved take, a page, an approval) never undoes what came after it: checked in every order on five models, each of which breaks when the old behaviour is put back. | TLA+ (`docs/tla`), UT (`MicrophoneTurnsTest`, `NewestTakeTest`), RT (`HandoverScreenTest`); video takes with a real camera DEV pending |
| Functional correctness (0.32.2) | Each pluck counts once and a string left ringing never counts, in every built-in lesson, however long the strings ring. | UT (`PluckCountingTest`, through the real listening pipeline with synthesized strings); with a real bass DEV pending |
| Functional correctness (0.37) | Today's parts are derived only from today's finished runs, so playing more never empties one (checked with random days); a date's songs are taught in order and rehearsed at the end; called notes count in any octave, checked against every note from the open E to the 7th fret of the G string, with a guard for the one confusion found; a ringing string never starts the jam opened from another part. | UT (`DailySetPlanner`, `Gig`, `NoteCall`, `TuneUpWatch`), RT (`DailySetScreenTest`), TLC (`JamThreads`), DEV pending |
| Functional correctness (0.38) | A chord counts only when every note that can be told apart sounds, over strings still ringing, in every built-in chord lesson; a missing note is named. The top note of an octave can't be told apart, and the app says so. Every pitch goes to the staff and back unchanged, and a song written on either saves the same. Generated bass lines fill their bars exactly. | UT (`ChordDetectorTest`, `BuiltInLessonsPluckedTest`, `StaffScoreTest`, `LessonWriterTest`, `BassLineWriterTest`, `FollowRunTest`), RT (`SkillsScreenTest`, `WriteSongScreenTest`); chords on a real bass DEV pending |
| Usability (0.38.1) | A player looking at the strings hears when something went right: a chord, a note read or named, a good run. Each strum of a chord is judged once, and a right one stays right while it fades. | UT (`ChordCheckTest`, `SummaryIconTest`), RT (`SkillsScreenTest`); the first chord check on a real bass was right |
| Functional correctness (0.42) | A note reached by a slide, hammer-on or pull-off counts without a new pluck, and only then. A shared song arrives exactly as written, beside any other with its name, and its file can't name files of the phone, other pages, or a tempo or size no song has. The sheet has every symbol once, ends its lines at bars and stays inside its margins. | UT (`SlidPracticeTest`, `ArrivalTest`, `WriterToolsTest`, `SharedSongTest`, `SheetLayoutTest`), RT (`WriteToolsScreenTest`, `ShareSongScreenTest`); the PDF file itself is written by Android and DEV pending |
| Functional correctness (0.43) | Every mark is written, saved, shared and read back unchanged, and a song from an older version opens as it was. Repeats are played, heard and scored in the order they are written. A dead note is played by the synth and never scored; bends and vibrato still count as their note. Slap, pop and let ring change the sound and the page but are not judged. | UT (`NotationTest`, `PlayedOrderTest`, `BarSignsTest`, `MarkedPracticeTest`, with simulated strings), RT (`MarksScreenTest`); with a real bass DEV pending |
| Functional correctness (0.44) | The first jam asks once where to start and nothing listens until it is answered. The set that finds the level moves two levels after two riffs alike and earns no mineral; minerals come only from levels played, and none is lost by starting elsewhere. A set in which no string was heard never lowers the level. An older profile keeps every mineral. A bar loop is never recorded as a run. | UT (`JamProfileTest`, `JamConductorTest`, `JamSessionTest` with a simulated band and bassist, `BarLoopTest`, `LessonPassTest`), RT (`JamScreenTest`, `ExperiencedPlayerScreenTest`), TLA+ (`JamThreads`); DEV open: no experienced bassist has tried the levels |
| Functional correctness (0.45) | A day counts with one finished run that has a right note, or with about 20 right notes from any screen, stored by local day; days that counted before still do. Home, the reminder and the widget read the same state. The widget is drawn again when a screen is left and after midnight, and never shows a streak of zero. A chord is named from its written notes, inversions included, or as the notes themselves when it has no common name. | UT |
| Functional correctness (0.48.0) | A phrase counts as known only when played without the tab and without a note being shown; every note of every built-in song is in one phrase of 3 to 7 notes. The microphone is off while the phrase sounds and is sung. Knowing every phrase replaces slow runs only, never those at full speed, and lists saved by earlier versions load unchanged. A song being played or heard cannot be slid. | UT (`PhrasesTest`, `MemorizeDrillTest`, `StuckWatchTest`, `MemorizedStepTest`, `SetlistRepositoryTest`, `LetterMemoryTest`), RT (`MemorizeScreenTest`, `StudySongScreenTest`); with a real bass DEV pending |
| Reliability (0.49.0) | A restore changes everything or nothing: the phone is switched off at every single step, and again while it recovers, and the old or the new progress is always whole (`ProgressBackupTest`). A test fails if a new store is missing from the file. |
| Functional correctness (0.47.2) | On four simulated basses unlike the app's own, the second of two quick notes in Happy Birthday counts and one left out does not. Jam notes are heard over the string before them: at least 65 of 66, 61 before; a wrong, missing or repeated note over a string that rings on does not count. |
| Functional correctness (0.47.1) | A run or a tricky bit with missed notes is never followed by a faster one. The tab moves as far for each beat in every built-in lesson. Simulated talking and singing count as at most 3 notes in 16 runs, 19 before, and an open string that rings along with another is not counted. |
| Functional correctness (0.47) | A new key changes how notes are written and never how they sound. Repeats, loops and parts of a song start in the key of their bars. |
| Functional correctness (0.46) | A song changed on another screen is shown and shared as it is now, and sharing never ends without a word. The audio holds the whole song, repeats and rests included. A chord is named by ear with no hint of what to expect: at least 93% of the eight shapes on all twelve roots, on simulated basses that are not the app's own synth; each strum is told once, only when two looks at it agree, and one that stays unclear is admitted. Beside moderate simulated traffic, traffic alone is never named and at most 7 chords in 32 get a wrong name. | UT (`ChordEarTest`, `ChordListenerTest`, `ChordInStreetTest`, `ChordNamesTest`), RT (`ShareSongScreenTest`, `SongPartsScreenTest`, `SkillsScreenTest`); encoding the audio and a real bass DEV pending |
| Functional appropriateness | The app compares against a *known* expected note instead of open transcription, the simplest reliable approach for "wait until I play it right". | Design (charter) |

## 2. Performance efficiency

| Sub-characteristic | How | Verified by |
|---|---|---|
| Time behaviour (0.10) | Tuner readings every 23 ms over 93 ms windows, with the pitch search done on a 4×-decimated signal to keep CPU low; practice readings every 46 ms. | UT (`SlidingWindowAudioSource`, `DecimatingPitchDetector`), DEV pending |
| Time behaviour | Transcription runs on a background dispatcher behind a cancellable progress dialog. Audio capture and pitch detection run on `Dispatchers.IO`; UI only renders. Practice uses 4096-sample buffers (~93 ms) so tempo mode can keep up; the tab staff redraws per frame from the beat clock, not per buffer. | UT (`PracticeController`, `Metronome` virtual time), DEV |
| Resource utilization | Decoding downmixes and resamples chunk by chunk and stops at 6 minutes (~32 MB of samples); the model file is memory-mapped and the interpreter closed after use. `onDraw` allocates nothing (layouts cached on size change); the microphone is released in `onPause`; metronome tone generator released on pause. | LINT (`DrawAllocation`), DEV |
| Capacity | Exercises and history are small text files; parsing is linear. | UT |

## 3. Compatibility

| Sub-characteristic | How | Verified by |
|---|---|---|
| Co-existence | Mic is held only while Tuner/Practice/Recorder are visible; playback stops when leaving the recorder. | DEV |
| Interoperability | Plays YouTube videos through YouTube's official IFrame Player API (no downloading, as YouTube's terms require). Imports ASCII tabs, MusicXML 4.0 (plain or `.mxl`), Guitar Pro 7+ (`.gp`) and MIDI; receives files and text from any app through the share sheet; shares takes out through the share sheet. Exports its own human-readable tab text. | UT (all parsers, `ZipArchiveReader`, `SongFileImporter`, `TabTextWriter` round trip), DEV (share sheet) |

## 4. Interaction capability (usability)

| Sub-characteristic | How | Verified by |
|---|---|---|
| Appropriateness recognizability | Home shows progress, the two tools with one-line explanations, and the next exercise. | RT, DEV |
| Learnability | New players see onboarding copy ("Tune up, then play your first exercise") and a "Start here" recommendation; each mode explains itself under the toggle; empty states explain what to do. | RT |
| Operability (0.10) | Playing softly is enough: a gate that only a plucked string opens (0.40) and a detector that listens for the expected note hear quiet plucks, so lessons don't require force. The tuner never guesses the string: you pick it, or it goes lowest first. | UT (`PluckGate`, `StreetNoiseTest`, `TargetedPitchDetector`, `GuidedTuner`) |
| Operability (0.12) | Settings let the player choose light, dark or system theme and one of four text sizes on top of the phone's font size. Find a song, photo/PDF tabs and YouTube learning all happen inside the app; Listen mode tells the player not to play during step 1. | UT (`ThemeMode`, `TextSize`), RT (settings, song finder), DEV |
| Operability | Primary actions in the thumb zone (Practise, Start/Stop, Record); all tap targets ≥ 48 dp; edge-to-edge insets keep every button above the navigation bar; screen stays on while playing. | RT (primary view shown), LINT, DEV |
| User error protection | Leaving the lesson editor with unsaved edits asks first; a lesson can't lose its last note or its title. Deleting a take or song asks first; import validates input and explains failures; denied microphone access explains why and links to Settings; leaving mid-take saves the take. | DEV |
| User engagement | Play-along turns any song into a stop-and-go game with unlimited tries. |
| User engagement (0.20) | The jam answers the moment people reach for their phone: one tap, no choices, music within seconds, difficulty that follows the player, an end after a few minutes that asks rather than autoplays. Mistakes never stop the music or take anything away. | UT, RT, DEV pending |
| User engagement (progress) | Streak, weekly runs and mastery progress; end-of-run summary with rating, score, "New best" and "Mastered" badges and a one-tap next exercise (peak-end design). | UT (`PracticeStatsCalculator`, `PracticeSummaryBuilder`), RT |
| Inclusivity | Text in `sp`; colour roles meet M3 contrast in light and dark; every icon button has a spoken label; section titles are headings for TalkBack (API 28+); live regions announce feedback; tuner status is said in words, not only colour. | LINT, RT |
| User assistance | Plain-language tuner guidance ("Too low · tighten the string"); hints on every input. | DEV |
| Self-descriptiveness | Takes are titled by date instead of file names; exercises show level, tempo, note count and best score. | UT (`RecordingDisplayFormatter`) |

## 5. Reliability

| Sub-characteristic | How | Verified by |
|---|---|---|
| Faultlessness | TDD: every logic class has failing-first tests; full suite green at each commit. | UT |
| Availability | Everything except YouTube play-along works offline; no account needed. | Design |
| Fault tolerance | Corrupt imported files and history lines are skipped, not fatal; unparsable tabs/scores raise a readable message. | UT |
| Recoverability | Microphone denial is recoverable via Settings; an interrupted take is saved; history is append-only text. | DEV, UT |

## 6. Security

| Sub-characteristic | How | Verified by |
|---|---|---|
| Confidentiality (0.13) | Reading the tab in a video uses the same approved capture session as hearing it: pictures of the screen are read in memory about once a second and never saved. PDFs and photos are read on the phone. | Manifest review, DEV |
| Confidentiality (0.12) | Text recognition for photos/PDFs runs on the device (bundled ML Kit model). Hearing a video directly needs the player's approval in Android's capture prompt each time, runs only while Listen mode listens (with an ongoing notification), and the captured sound is analysed in memory and never saved. The song finder is an ordinary in-app browser; WaveFret sends nothing to the sites it opens. | Manifest review, DEV |
| Confidentiality | `RECORD_AUDIO` and `CAMERA` are requested only when a screen needs them. `INTERNET` (since 0.9) is used only to load YouTube's embedded player for a video the player chose; no WaveFret data is sent anywhere, there are no accounts, analytics or ads, and transcription runs on the device. Takes leave the device only when the player shares one: a FileProvider exposes just that file, read-only, to the app they pick. | Manifest review |
| Integrity | YouTube video ids are checked against YouTube's id format before they are placed in the player page, and the page's JavaScript bridge only receives player events. All XML (MusicXML, Guitar Pro) goes through `SafeXmlDocumentParser` (no entity expansion, no external DTDs); file names are URL-encoded so titles can't escape the storage folder; shared files are parsed, never executed. | UT |
| Accountability / authenticity | Not applicable: single-user, no accounts. | — |

## 7. Maintainability

| Sub-characteristic | How | Verified by |
|---|---|---|
| Modularity | `common` has no feature knowledge; `recording`, `tuner`, `practice` depend only on `common`, never on each other. | Code review |
| Reusability | Audio pipeline, pitch detection, beat clock and metronome are shared by tuner and practice. | UT |
| Analysability | KDoc on every function; meaningful names; one class, one job. | Code review |
| Modifiability | Framework classes behind small interfaces (`PcmAudioSource`, `AudioRecorder`, `Clock`, `MetronomeClickPlayer`). | UT with fakes |
| Testability | Logic is framework-free and fake-driven; screens covered by Robolectric. | UT, RT |

## 8. Flexibility (portability)

| Sub-characteristic | How | Verified by |
|---|---|---|
| Adaptability | Light and dark themes; scrollable layouts for small phones and large font sizes; tunings are data (`BassTuning`), so 5-string or drop tunings need no engine change. | RT (light/dark) |
| Installability | Standard APK, minSdk 24. | Build |
| Replaceability | Practice data is plain text (`imported_tabs/*.wavefret.txt`, `practice_results.tsv`). | UT |
| Scalability | Not applicable (local, single user). | — |

## 9. Safety

| Sub-characteristic | How | Verified by |
|---|---|---|
| Operational constraint / risk identification | Metronome at a moderate fixed volume (80% of media volume, short 40 ms clicks) through the media stream, so the system volume controls it. | DEV |
| Fail safe / hazard warning | No hazards beyond audio volume identified. | — |

---

## Known gaps

- No physical device or emulator was available when 0.6.0 was built, so the
  **DEV** rows (audio latency, mic behaviour, metronome timing, TalkBack
  walk-through) still need a manual pass on a phone.
- Play-along and Listen mode with YouTube have only been checked with rendered screens and unit tests, not on a phone with network access.
- Tablet / landscape layouts are not specialised yet (content stretches full width).
- English and Spanish (0.25); names of jam riffs stay in English, and the Spanish has not been read by anyone else yet.
- Rhythm is now part of lessons (0.16) but doesn't count towards difficulty yet; recordings and videos give no rests (tap the rhythm or add them in the editor).
- The riff steps (0.23) are checked with unit tests and rendered screens; nobody has yet learned a riff with them on a phone.
- Starting a riff by plucking the open E (0.29) has not been tried with a bass: how reliably it starts, and how often a stray pluck does.
- A rhythm guessed from a tab's spacing (0.22) is only as good as the spacing: triplets, pickup bars and changes of time signature are read wrong, and lessons imported before 0.22 keep one beat per note until their rhythm is tapped.
- Sheet music reading is experimental: rhythm isn't read; on a real 100-dpi piano/vocal PDF 2 notes are still missed and an end-repeat sign reads as one note.
- Reading tabs from videos depends on the video showing a clear tab staff; tab pages that repeat exactly are only counted once.
- The synthesized bass (lessons and ear training) has only been checked by measuring its pitch, tone and fading, not listened to on a phone.
- The jam has been played on one phone with one bass (0.25), and it heard the notes well. The counted rounds of 0.26 worked there too: 5 of 5 riffs nailed, then 3 of 5 when the level had jumped. The gentler climb of 0.27 gave 4 and then 5 of 5 riffs at level 4. Levels 11 to 15 have only been tried with simulated players, and cover notes and rhythm: the jam cannot hear techniques such as slap, slides or hammer-ons.
- Play it back ear training (microphone after the speaker) has only been checked with unit tests and rendered screens, not with a bass on a phone.
- Tempo-mode timing is not calibrated for the phone's audio delay (speaker and microphone), so offsets may all read late on a real device; only the analysis window's delay (46 ms) is taken off. Steadiness is unaffected.
- Naming chords by ear (0.46) has only met simulated basses. It cannot tell a note from the same note an octave or two higher, so an octave reads as one note, and close chords high on the neck are wrong more often (29 of 40 right before the last tuning). In simulation 92 chords of 96 are named right in a quiet room; beside moderate traffic 37 are, 45 get no name and 14 a wrong one.
- The audio file (0.46) is made by the phone's own AAC encoder, which the tests replace: that it plays, and in WhatsApp, has not been checked on a phone.
- The widget (0.45) has been checked with rendered views and simulated alarms, not on a phone's home screen.
- Text recognition, playback capture and the song finder have only been checked with unit tests and rendered screens, not on a phone.
- Transcription accuracy on real songs is still unmeasured; the new rules were checked against synthetic audio and synthetic model output.
