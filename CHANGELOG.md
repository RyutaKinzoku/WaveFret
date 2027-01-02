# Changelog

## [0.1.0] - v0: Recorder MVP

- **Session 1** — Project scaffold (Empty Views Activity, Kotlin, minSdk 24)
- **Session 2** — RECORD_AUDIO permission (manifest + runtime request)
- **Session 3** — Toggle Record/Stop button, status text
- **Session 4** — MediaRecorder wired to a testable RecordingSessionController
- **Session 5** — RecyclerView list of past recordings, sorted newest-first
- **Session 6** — Per-recording playback via MediaPlayer, with proper track-switching
- **Session 7** — Duration display, delete with confirmation, locked portrait orientation
- Refactor — split generic infrastructure (Clock, PermissionChecker, storage) into a `common` package, separate from `recording`-specific logic

## [0.2.0] - 2026-09-27

### Added
- Real-time bass tuner: pitch detection via a from-scratch YIN
  implementation, frequency-to-note mapping, and evaluation against
  standard 4-string bass tuning (E-A-D-G).
- Live audio pipeline (`PcmAudioSource`/`AudioRecordPcmSource`) using
  `AudioSource.UNPROCESSED` (falling back to `VOICE_RECOGNITION`) to
  avoid Android's speech noise suppression from destroying the bass
  fundamental.
- Silence gating and median-filter smoothing so the tuner ignores
  background noise and single-frame octave outliers.
- `TunerActivity`: a needle display with string name and cents-offset
  readout, launched from a new button on the main screen.
- Low-pass pre-filter (1 kHz cutoff) and harmonic-lock rejection in
  `YinPitchDetector`, fixing low-E misreads (octave/harmonic confusion
  and noise-driven dropouts) on acoustic bass.
- `TunerDisplayStabilizer`: holds the last reading on screen briefly
  after the signal drops, and only switches strings after several
  consecutive agreeing readings, so the display is readable while
  tuning instead of flickering between notes.

### Architecture
- New `tuner` package (BassString/BassTuning/BassTunings,
  TuningEvaluator, PitchSmoother, SilenceGate, TunerController,
  TunerDisplayFormatter, TunerDisplayStabilizer, TunerActivity)
  alongside `common/audio` (PitchDetector/YinPitchDetector,
  LowPassFilter, LowPassFilteredPitchDetector,
  PcmAudioSource/AudioRecordPcmSource) and `common/music`
  (NoteMapper, Cents) — all reachable only from `recording`/`tuner`,
  never the reverse.

## [0.3.0] - 2026-11-10 - v2: Practice engine

### Added
- Practice screen, opened from a new main-screen button: pick a built-in
  exercise, choose Wait or Tempo mode, and play along on a scrolling tab.
- Wait mode: the expected note is shown and the tab does not advance
  until it is heard (within 40 cents). A sustained note never counts for
  a repeat of the same note — it must be re-plucked — while a legato
  move to a different note registers immediately.
- Tempo mode: a metronome count-in, then one note per beat; each note
  can be hit within half a beat of its beat and is otherwise scored as a
  miss. Final score shown as a percentage of notes hit.
- WaveFret's own plain-text tab format (`title:`, `tempo:`, then tokens
  like `E0 A2 D5`, `#` comments) and five built-in exercises written in it.

### Architecture
- New `practice` package: TabNote, Exercise, TabTextParser,
  BuiltInExercises, NoteMatcher, HitConfirmer, ExpectedNoteJudge,
  PracticeSession with WaitModePracticeSession and
  TempoModePracticeSession, PracticeController, PracticeDisplayFormatter,
  TabStaffLayout, TabStaffView, PracticeActivity.
- New common pieces: `fretFrequencyHz`, `BeatClock`,
  `ElapsedRealtimeClock`, `Metronome`/`MetronomeClickPlayer`/
  `ToneGeneratorClickPlayer`.
- Moved BassString/BassTuning/BassTunings to `common/music` and
  SilenceGate to `common/audio`, so `practice` never depends on `tuner`.
- Moved the audio test doubles out of the shipped source set into
  `test/common/audio`.

## [0.4.0] - 2026-11-10 - v3: Song import

### Added
- "Import tab" on the practice screen: paste an ASCII bass tab as found
  online (`G|--…`, `D|--…`, `A|--…`, `E|--…` systems; surrounding text,
  lyrics and technique marks like `h`, `p`, `/`, `~` are ignored) or
  WaveFret tab text, with an optional title and tempo.
- "Open MusicXML…" in the import dialog: reads the first part of a
  `.musicxml`/`.xml` file or compressed `.mxl` archive. Tab string/fret
  markings are kept; plain notation is placed on the fretboard near the
  previous note's hand position. Rests, chord tones and tied
  continuations are skipped and `<transpose>` is applied.
- Imported songs are saved as WaveFret tab text in `imported_tabs/` and
  listed after the built-in exercises.

### Architecture
- New `practice.songimport` package: AsciiTabParser, SongImporter,
  ImportedExercisesRepository, FretboardPositionFinder,
  MusicXmlBassParser, MusicXmlFileReader.
- New TabTextWriter, the inverse of TabTextParser.

### Not included
- YouTube transcription (Demucs + basic-pitch) is deferred: it needs an
  off-device ML step. PDF/photo OCR remains ruled out.

## [0.5.0] - 2026-11-10 - v4: Difficulty & progression

### Added
- Heuristic difficulty rating (0-100, banded Beginner/Intermediate/
  Advanced) from tempo, hand-position shifts (outside a four-fret span),
  string-crossing distance, neck height and average fret jump.
- Exercise picker lists exercises easiest first, with level, best score,
  a ✓ for mastered ones and → for the recommended next exercise, which
  is selected by default.
- Every completed run (exercise, mode, score, hits, misses, time) is
  appended to `practice_results.tsv` in app storage.

### Architecture
- New `practice.progression` package: DifficultyScorer, DifficultyScore,
  DifficultyLevel, ExerciseProgression, RankedExercise, PracticeMode,
  PracticeResult, PracticeResultsRepository, ExercisePickerItem,
  ExercisePickerItemsBuilder.

## [0.6.0] - 2026-11-10 - UI/UX redesign

### Changed
- New home hub: greeting by player stage, streak / runs this week /
  mastered progress card, Tuner and Recorder cards, and the recommended
  exercise pinned as the primary action in the thumb zone.
- Recorder moved to its own screen: large record button, live timer,
  takes titled by date with play/stop and delete icon buttons, empty state,
  confirmation before delete, and an unfinished take saved when leaving.
- Tuner: cents gauge with an in-tune zone and gliding needle, E A D G
  string badges, plain-language guidance ("Too low · tighten the string").
- Practice: exercise card opening a picker sheet (level, best score,
  mastered, recommended; imported songs deletable), mode explanations,
  tab preview before starting, Start/Stop in the thumb zone, count-in
  feedback, progress bar, and an end-of-run summary sheet with rating,
  score, "New best"/"Mastered" badges, "Try again" and "Next".
- Material 3 colour roles for light and dark, new launcher icon, vector icons.

### Fixed
- Buttons hidden behind the system navigation bar: every screen now pads
  for system bars and display cutouts (edge-to-edge).
- Denied microphone permission now explains itself with a Settings shortcut.

### Added
- `PracticeStatsCalculator`, `PracticeSummaryBuilder`, `PerformanceRating`.
- Robolectric `ScreenRenderTest` (every screen, light and dark).
- `docs/QUALITY.md`: ISO/IEC 25010:2023 quality model.

## [0.7.0] - 2026-11-11 - Song library, more formats, video and sharing

### Added
- Song library (Home → Your songs → Library): search, All / My songs /
  Exercises filters, and sorting by easiest, hardest or A–Z. Every song
  shows its level, tempo, length and best score.
- "Add a song": open a file, paste a tab, or get help with sheet-music
  PDFs and photos (convert to MusicXML with MuseScore, then add it).
- New formats: Guitar Pro 7+ (`.gp`) and MIDI (`.mid`). The bass track is
  picked automatically (named "bass", bass instrument, or lowest part).
- "Share to WaveFret": tabs, MusicXML, MIDI and Guitar Pro files (and
  copied tab text) can be shared into WaveFret from any app.
- Lessons keep each note's original timing (`timing:` line in tab text),
  ready for play-along in a later version.
- Recorder: camera switch for video takes with sound (front or back
  camera, live preview), a video player, and a Share button on every take
  that opens Android's share sheet.

### Fixed
- Guitar Pro archives with unusual zip headers are now read correctly
  (`ZipArchiveReader` reads the central directory).

### Architecture
- `NoteEvent`, `TimedScore`, `NoteEventsLessonBuilder` (shared by every
  timed source), `MidiFileParser`, `GuitarProFileParser`,
  `SongFileFormatDetector`, `SongFileImporter`, `SafeXmlDocumentParser`,
  `SongLibraryQuery`, `RecordingMediaType`, `CameraXVideoRecorder`,
  `RecordingSharer`, `VideoPlayerActivity`, `SongLibraryActivity`.
- New dependency: CameraX 1.6.2.

## [0.8.0] - 2026-11-11 - Audio to lesson

### Added
- Audio files (MP3, M4A, WAV, OGG, FLAC… or the sound of a video) become
  lessons: Add a song → Audio file, share audio into WaveFret, or tap
  "make a lesson" on any Recorder take.
- Two note detectors, chosen per file:
  - **Just my bass**: the app's YIN detector, frame by frame, for clean
    bass recordings or isolated bass stems (most accurate).
  - **Full song**: Spotify's basic-pitch model (Apache-2.0, 200 KB,
    bundled in `assets/basic_pitch`) running on-device with LiteRT;
    only bass-register notes are kept. Rough on busy mixes.
- Tempo is estimated from the spacing of the detected notes.
- Lesson editor: rename, set tempo, preview as tab, and tap any note to
  change string/fret, delete it, or add one after it. Unsaved edits are
  protected. Imported songs can be edited from the library at any time.

### Architecture
- New `common/transcription` package: `NoteTranscriber`,
  `MonophonicTranscriber`, `BasicPitchModel`/`TfLiteBasicPitchModel`,
  `BasicPitchTranscriber`, `BasicPitchWindowing`, `PosteriorgramNoteDecoder`,
  `BasicPitchOutputRoles`, `TempoEstimator`.
- `AudioResampler`, `MediaCodecAudioDecoder` (decodes up to 6 minutes),
  `AudioLessonBuilder`, `LessonEditor`, `LessonNoteFormatter`,
  `LessonEditorActivity`.
- New dependency: LiteRT 1.4.2 (2.x needs a newer Kotlin; see `app/lint.xml`).

### Known limits
- Transcription quality on full mixes has not been measured on real
  songs on a device yet; expect to fix notes in the editor.

## [0.9.0] - 2026-11-11 - Play-along and Listen mode

### Added
- Play-along: lessons made from a song keep that song (a YouTube video or
  the stored audio). "Play along with the song" plays it above the tab and
  stops at every note until you play it right, with unlimited tries, then
  carries on. Notes heard while the song is playing are ignored, so the
  phone speaker can't play the notes for you.
- YouTube: paste a link (Add a song → YouTube video) or share a video from
  the YouTube app to WaveFret. The video plays in YouTube's official
  embedded player while WaveFret listens through the microphone and turns
  the bass line into a lesson that keeps the video's timing. Nothing is
  downloaded from YouTube.
- Listen mode: play a song on a speaker, TV or another phone and WaveFret
  listens, transcribes it, and keeps what it heard as the lesson's audio.
- Lessons made from audio files now keep a copy of the audio for
  play-along (`lesson_audio/`); deleting the song deletes it too.

### Architecture
- `PlayAlongSession` (a `PracticeSession` driven by the song position),
  `YouTubeLinkParser`, `LessonAudioStore`, `LessonMediaSource` (saved as a
  `source:` line in tab text), `Exercise.withTimingsShiftedBy`,
  `WavFileWriter`, `OnDeviceLessonTranscriber`,
  `PlayAlongMediaPlayer` with `AudioFilePlayAlongPlayer` and
  `YouTubePlayAlongPlayer`, `PlayAlongActivity`, `ListenActivity`.
- New permission: `INTERNET`, used only by the YouTube embedded player.

### Known limits
- Not yet tried on a device: YouTube embedding in a WebView, and how well
  the microphone hears a song played from the phone's own speaker.
- Some YouTube videos don't allow embedding; WaveFret says so, and Listen
  mode with another speaker still works for them.

## [0.10.0] - 2026-11-12 - Calm tuner and gentle playing

### Changed
- Tuner rebuilt around the string you're tuning:
  - The needle follows the string in real time (~43 readings a second,
    up from ~5) and glides between readings instead of jumping.
  - Pick a string with the E A D G buttons, or leave it on automatic:
    lowest untuned string first.
  - Readings are only ever measured against the chosen string, with
    harmonics and octave errors folded back onto it, so it can't jump
    to another string.
  - Holding a string within ±5 cents for 0.7 s plays a chime, vibrates,
    marks it tuned (✓) and moves on; tuned strings are skipped.
  - Tap a tuned string to tune it again; "Start over" or leaving the
    tuner marks every string out of tune again.
- Practice, tempo mode and play-along hear soft playing:
  - The noise gate adapts to the room instead of a fixed level that
    dropped quiet plucks.
  - WaveFret listens specifically for the note the lesson expects
    (accepting much weaker, noisier pitches near it, while still
    refusing other notes and the octave above).
  - Readings every 46 ms (was 93 ms), so a note needs to ring for less
    time to count.

### Removed
- `PitchSmoother`, `TunerDisplayStabilizer`, `TuningEvaluator` and their
  display types: the median filter and 4-second hold were what made the
  old tuner lag and jump.

### Architecture
- New: `SlidingWindowAudioSource`, `SignalGate`, `AdaptiveSilenceGate`,
  `DecimatingPitchDetector`, `TargetedPitchDetector`,
  `PracticeListeningPipeline`, `TuningSession`, `TargetedTuningEvaluator`,
  `NeedleSmoother`, `InTuneHoldDetector`, `GuidedTuner`, `TuneChimePlayer`.
- `PracticeSession.expectedFrequencyHz()` lets the pipeline listen for the
  expected note.

## [0.11.0] - 2026-11-12 - Fresh plucks and Find a song

### Fixed
- Notes on the same string as the previous one (and repeated notes) no
  longer pass by themselves: fretting a string that is still ringing, or
  the fading tail of the last note, used to count as playing. WaveFret now
  detects the attack of a real pluck and waits for one before such a note
  counts. Moving to a different string still counts straight away, in
  every mode (wait, tempo, play-along).

### Added
- Find a song (Add a song → Find a song): type a song name and WaveFret
  opens a YouTube search for bass covers or a web search for bass tabs.
  Share the video or tab back to WaveFret and it becomes a lesson named
  after the song (videos through Listen mode). Free: no accounts, API keys
  or AI services, and nothing is downloaded by WaveFret.

### Architecture
- `AttackDetector`; `HitConfirmer.requireFreshAttack()` / `onAttack()`;
  `PracticeSession.onAttack()`; `SongSearchLinks`, `PendingSongTitle`,
  `PendingSongTitleStore`.

## [0.12.0] - 2026-11-12 - Settings, tabs from anywhere, better transcription

### Added
- Settings (gear on the home screen): theme (same as my phone, light or
  dark) and text size (small, default, large, extra large). Text size adds
  to the phone's own font size and applies to every screen.
- Tabs from photos and PDFs (Add a song → Tab from a photo or PDF, or
  share an image/PDF to WaveFret): Google's ML Kit text recognition runs on
  the phone, offline and free; WaveFret rebuilds the tab's columns from
  character positions, restores missing staff-line dashes, and opens the
  result for checking. Sheet music on a staff can't be read yet, and the
  app says so.
- Find a song now works inside the app: a built-in browser searches
  YouTube bass covers or web bass tabs. "Use this video" opens Listen
  mode; "Use the tab on this page" reads the tab text the page shows (no
  download or account needed) and opens it for checking.
- Listen mode hears a YouTube video directly on Android 10+ (Android's
  capture prompt, foreground service while listening; the sound is only
  analysed, never saved), because phone speakers can't play low bass
  notes. The microphone is the fallback. The screen explains the two
  steps (learn the notes, then play along), and saving the lesson opens
  play-along straight away.

### Fixed
- Finished lessons are never suggested again (they can still be
  replayed). Finishing a run in any mode marks a lesson finished; mastery
  (90%+ in tempo mode) is now a separate trophy badge. This also fixes the
  end-of-run suggestion going back to an earlier lesson instead of the
  next harder one.
- Pasted tabs copied from websites, PDFs or photos parse reliably:
  typographic dashes, non-breaking spaces and tab characters, missing
  string names, dead/ghost-note letters, repeat counts after the last bar
  and 5-string systems.
- Audio transcription: the same note plucked several times in a row stays
  several notes (pluck detection); quiet recordings are transcribed (the
  silence level follows the recording); full songs keep only the bass line
  (lowest of simultaneous notes, harmonic ghosts and notes far above the
  bass register dropped) instead of every instrument below E4.

### Removed
- The leave-the-app song search hand-off (`PendingSongTitle`,
  `PendingSongTitleStore`), replaced by the in-app finder.

### Architecture
- `common.appearance` (`ThemeMode`, `TextSize`, `AppearancePreferencesStore`,
  `applyThemeMode`), `common.ui.WaveFretActivity` (base screen applying
  text size), `WaveFretApplication`, `settings.SettingsActivity`.
- `common.textrecognition` (`RecognizedSymbol`, `TextGridBuilder`,
  `MlKitSymbolRecognizer`, `DocumentPageRenderer`);
  `practice.songimport.TabLineGapFiller`, `RecognizedTabTextBuilder`,
  `AsciiTabParser.extractTab`.
- `practice.songsearch.SongFinderActivity`.
- `common.transcription.BassLineExtractor`; pluck splitting and adaptive
  silence in `MonophonicTranscriber`.
- `common.audio.PlaybackCapturePcmSource`, `PlaybackCaptureService`.
- New dependency: `com.google.mlkit:text-recognition` 16.0.1 (bundled
  model, no Play services download).

## [0.32.1] - 2026-12-25 - Checked hand-overs

### Fixed
- Choosing another lesson while one was sounding no longer brings the old
  lesson's tab back.
- Tapping "Hear" to stop and start again at once leaves a sound that can still
  be stopped. The same in the lesson editor.
- Listening to a song no longer starts after you leave the screen, and tapping
  Start twice no longer leaves a listener that Stop cannot reach.
- Video takes: Stop always stops the newest take; turning the camera off
  before it was ready keeps it off; the camera can't be flipped during a take;
  and a take that ends by itself (storage full) is no longer shown as running.
- Every screen that listens to your playing waits until the microphone is free.
- What a YouTube song says after you retry or leave is ignored.

### Added
- Five TLA+ models of these hand-overs, a script that checks them all, and an
  audit of the whole app (`docs/tla`).

## [0.32.0] - 2026-12-25 - The tricky bit

### Added
- **Practise the tricky bit**: when a timed run at a riff or lesson of 12
  notes or more goes wrong in one place, the end card shows just those notes
  and offers to practise them. For a riff, the open E starts it.
- The first pass waits for each note. Then come passes at 60%, 80% and 100% of
  the speed just played, each starting by itself after a one-bar count. Three
  clean passes finish it, and it stops after six timed passes at most.
- The tab is shown while practising the part of a riff played from memory, and
  hidden again for the whole riff. Passes are not recorded and never complete
  or lose a step.

### Changed
- The end card scrolls and opens fully, so its buttons can be reached at any
  text size.

## [0.31.0] - 2026-12-25 - Nothing stuck

### Fixed
- Every way of adding a song can be reached at any text size: the sheet
  scrolls. So does the lesson editor's note sheet, whose buttons were squeezed.
- A search with no match says so and offers to find that song, instead of
  saying there are no songs.
- Play along and Listen say when a YouTube song doesn't load, or takes more
  than 15 seconds, and offer to try again.
- The song finder says when a page doesn't load and offers to try again. "Use
  the tab on this page" waits until there is a page.
- Ear training takes a note's name only once the notes have been played.

## [0.30.0] - 2026-12-25 - Clearer screens

### Changed
- During a run the choices made before playing are hidden, so the whole tab
  fits above the Stop button at any text size.
- The tab names its strings (G D A E), in lessons, play-along and the editor.
- The trophy is only for a riff just learned or a lesson just mastered. A good
  run gets a tick, and one worth repeating gets an "again" sign.
- "Your progress" appears on the home screen once there is some.
- Suggested riffs and songs to learn no longer repeat the same icon.

### Architecture
- `practice`: `SummaryIcon`.

## [0.29.0] - 2026-12-25 - Riffs in fewer taps

### Added
- Pluck the open E to start a riff's run, go on to the next step or try again.
  A ringing string doesn't count, an E out of tune is pointed out, and a riff
  just learned is not started again by a stray pluck.
- The home screen opens the next riff directly; "All riffs" opens the list.

### Changed
- Starting the next step starts its run, with a count of 8 beats instead of 4
  in every timed riff step.
- The count shows how many beats are left, in lessons too, and the tab stays
  readable until two beats before the first note.

### Fixed
- A new player saw "Shave and a Haircut" twice in the list of riffs.
- Pressing Start while a lesson was being played to you stopped the tab from
  scrolling during the run.

### Architecture
- `practice`: `PluckStartedSession`, `PracticeProgress.beatsUntilStart`;
  `practice.jam`: `OpenEPluck`; `practice.showpiece`: `Setlist.riffToOpen`.
- `docs/product/getting-playing/flow-audit.md`: the taps counted before and after.

## [0.28.1] - 2026-12-25 - Checked timing

### Fixed
- A string left ringing at the end of a jam could, very rarely, start the
  next set at once and skip the results.
- If the phone's sound broke during a jam, the rest of the set was scored as
  missed and lowered the level. The jam now stops and offers a new start.

### Architecture
- `docs/tla`: a TLA+ model of the jam's threads, which found both.
- `practice.jam`: `TuneUpWatch`, `JamSession.playInto`.

## [0.28.0] - 2026-12-25 - From salt to diamond

### Added
- Every jam level has a mineral, from Salt to Diamond, collected by finishing
  the level. My minerals shows them all with the skill each one stands for;
  home and the end of a set show the one filling up.
- Five new levels: the major sound, the blue note, disco octaves, driving
  changes and full speed. There are 15 now, and the last can be finished.
- The tuner plays a different sound when all the strings are in tune.

### Changed
- Minerals follow the best level ever reached. The jam can still get easier
  after a hard set, but nothing collected is taken away.
- Tempos rise more gradually, as the top speed is now at level 15.

### Fixed
- The tuner's chime was silent on a phone set to vibrate, and quiet otherwise.
  It now plays at the media volume, louder and longer.

### Architecture
- `practice.jam`: `Mineral`, `MineralProgress`, `MineralGem`,
  `MineralsActivity`; `JamProfile.bestLevel`. `tuner`: `TuneChime`.

## [0.27.0] - 2026-12-24 - One new thing at a time

### Changed
- A jam set brings at most one new skill. A perfect set used to raise the
  level by more than two, so the next one could be far too hard.
- The level only rises while you nail most riffs. It used to keep rising
  even at two riffs in five; in simulated sets it now settles where about
  seven in ten are nailed.
- A riff you didn't nail is followed by one from a skill you already have.

### Architecture
- `practice.jam.JamConductor`: new gains and losses, a ceiling per set and
  easier riffs after a hard one.

## [0.26.0] - 2026-12-24 - Time to get ready

### Changed
- Every go in the jam now has the same three parts: the band plays the riff,
  the drummer alone counts one bar (4, 3, 2, 1) with the first note lit, and
  you play it once. Second goes, simpler versions and the encore are played
  to you first as well; before, they came straight after your turn.
- Listening, getting ready and playing each have their own colour, and one
  line says what to do. It also says when a riff has fewer notes than before.
- The jam starts at about 60 BPM instead of 66 to 84 and speeds up slowly at
  first. A set has 6 riffs instead of 10, because each go takes longer.
- After a rough run in tempo mode the main button is Try again.

### Added
- Tempo mode has three speeds: slow (half), medium (three quarters) and
  full. A lesson starts slow and moves up once a run reaches 80%. Hear how it
  sounds plays at the chosen speed. Slow runs don't count towards mastery.

### Architecture
- `practice.jam`: `TurnPhase` replaces `BandCue.playsRiff`; `JamConductor`
  lines up whole rounds; `TurnLabel.ANSWER` is gone. `practice`:
  `PracticeSpeed`.

## [0.25.0] - 2026-12-24 - En español

### Added
- WaveFret in Spanish. It follows the phone's language; Settings has a new
  Language choice: same as my phone, English or Español. On Android 13 and
  later the choice also shows in the phone's own app settings.
- Exercise names, skills, problems with a file and the daily reminder are
  translated too. Progress is kept when the language changes.

### Changed
- When a file or recording can't become a lesson, the reason is a plain
  sentence instead of a technical one.

### Architecture
- `common.appearance`: `AppLanguage`, `applyLanguage`. `practice`:
  `ShownNames` translates stored titles only when shown.
  `practice.songimport`: `LessonProblem`, `LessonProblemException`.

## [0.24.0] - 2026-12-24 - A bass that sounds like a bass

### Changed
- The synthesized bass is rebuilt from the string's overtones, each fading
  at its own speed: bright at the pluck, then round and warm, dying away
  over seconds. The old one stayed equally bright and barely faded, like an
  organ. It is used for hearing lessons, ear training and the jam.
- A stopped note is damped like a hand on the string instead of cut off.
- Repeated notes differ slightly from each other, as real strokes do.
- Lesson notes are prepared ahead, so long notes don't leave gaps.

## [0.23.0] - 2026-12-24 - Play something

### Added
- "Play something": a list of riffs for when someone asks you to play. What
  you can already play comes first with the fret it starts on, then what you
  are learning, in the order you choose.
- 22 riffs people recognise. Eight are public-domain tunes you can learn
  right away (Shave and a Haircut, Beethoven's Fifth, Jingle Bells, Ode to
  Joy, Habanera, In the Hall of the Mountain King, Korobeiniki, Can-can);
  the other 14 are famous bass riffs whose tab the song finder looks for.
  Any lesson of your own can be added too.
- Four steps to own a riff: find the notes, slowly in time, full speed, from
  memory without the tab. After three rough runs a step gets slower. A step
  once done is never taken away.
- For a long song you pick the part people know, and learn only that.
- After each run: what changed, your first try next to your best, and one
  button for what to do next.

### Changed
- Home shows how many riffs you own instead of how many exercises are
  mastered.

### Architecture
- `practice.showpiece`: `Showpiece`, `ShowStep`, `Setlist`, `SetlistRows`,
  `PartyRiffs`, `SetlistRepository`, `SetlistActivity`, `ShowpieceSummary`.
  `Exercise.excerpt` cuts out a part of a lesson.

## [0.22.0] - 2026-12-24 - A rhythm for any tab

### Added
- Pasted and found ASCII tabs get a rhythm, with silences: from note-length
  letters above the tab (`Q E E H`), from a count next to it
  (`1 + 2 + 3 + 4 +`), or from the spacing of the notes inside each bar. A
  rhythm from spacing is marked as a guess, dead notes (x) stop the note
  before them, and `3/4` or another time signature is respected.
- Tap the rhythm in the lesson editor: hold the pad while a note sounds,
  lift for silence, stop after any note. It finds the tempo, and plays the
  result back at once.
- After saving a tab whose rhythm is unsure, one tap opens it to check.

### Changed
- A chord in a pasted tab becomes its lowest note, as in Guitar Pro and
  MIDI imports, instead of its notes one after another.
- Tabs read from pictures and videos are written without bar lines, since
  their spacing says nothing about time.

### Architecture
- `practice`: `BeatGrid`, `TapRhythm`, `TapPadView`, `TapRhythmSheet`;
  `LessonRhythm.isGuess`. `practice.songimport`: `AsciiTabRhythmReader`,
  `AsciiTabSystem`.

## [0.21.1] - 2026-12-24 - Hear the riff on the phone's speaker

### Fixed
- On the phone's own speaker, the riff you are meant to copy was far
  quieter than the keyboards. The band's bass now gets overtones a small
  speaker can play, and the drums are louder there.
- The band's bass, now audible, isn't mistaken for the player's, so soft
  playing is still heard.
- Keeping a riff never replaces or removes another lesson with the same
  name: it gets the next free number.
- With a wired headset, the jam listens through the phone's microphone
  rather than the headset's.

## [0.21.0] - 2026-12-24 - Swap the scroll

### Added
- Swap the scroll (on the home screen, and offered once after your first
  set): add a Jam icon to your phone's home screen, to leave in your feed
  app's place, and get one reminder a day around the time you usually
  start scrolling. It is off until you turn it on, stays quiet on days you
  already played, and says something different each day.
- The jam works with the phone on its side, with the riff in one line.

### Fixed
- Refusing the microphone in the jam no longer asks again and again.
- The band's instruments are made away from the main thread, so starting
  a set doesn't stutter.

### Architecture
- `practice.reminder`: `ReminderPlanner`, `DailyReminder` (one inexact
  alarm a day; no exact-alarm permission, no reading of other apps' use),
  `HabitActivity`. New permissions: notifications and start at boot, both
  only for the reminder.

## [0.20.0] - 2026-12-24 - The jam

### Added
- Jam: pluck your open E and a band starts. It plays you a two-bar riff,
  you answer it, and the next one arrives on the beat, for about three
  minutes, without touching the phone.
  - The band is synthesized in the app: seven grooves (rock, disco,
    hip-hop, reggae, shuffle, soul, funk) and up to five players, who join
    as you nail riffs.
  - Riffs are composed on the spot from bass idioms, so they never run
    out. Ten skills arrive one at a time, from open strings to walking
    lines, at a level that follows how you play.
  - A hard riff is stripped to its main notes and built back up, one that
    beat you comes back later, and every set ends on a riff you can play.
  - The first pluck also checks the microphone and your tuning, and the
    phone's audio delay is learned while you play.
  - Tap a riff at the end to keep it as a lesson. Sets count for the streak.
- Home is one tap from the jam; long-pressing the app icon goes straight in.

### Fixed
- Five lint warnings that earlier releases reported as none, because the
  check that counted them was wrong.

### Architecture
- `practice.jam`: `JamSession` (no Android in it), `JamConductor`,
  `RiffComposer`, `BandArranger`, `BandRenderer`, `BassListener`,
  `RiffJudge`, `DelayEstimator`; `JamActivity` only carries sound.
- `common.audio`: `DrumSynthesizer`, `KeysSynthesizer`, `BiquadFilter`,
  `MusicStream`, `PlaybackClock`, `CaptureClock`, `OutputRoute`.

## [0.19.0] - 2026-12-10 - Timing feedback in tempo mode

### Added
- Tempo mode says how close to the beat each note was played: "On the
  beat" (within 60 ms), or how many milliseconds early or late, to the
  nearest 10 ms. Notes off the beat are timed against the lesson's written
  rhythm, and a repeated note is timed from its new pluck, not from the
  string still ringing.
- The summary of a tempo-mode run adds a timing line: how many notes were
  on time, your usual offset (the median, so one slip doesn't skew it) and
  how steady you were around it.

### Known limits
- The phone's own audio delay (speaker plus microphone, often 100-250 ms)
  is not calibrated yet, so every note may read a little late; steadiness
  is not affected.

### Architecture
- `practice.HitTiming`, `TimingJudgement`, `progression.TimingSummary`;
  `PracticeProgress.hitOffsetsMillis`; `TempoModePracticeSession` takes a
  detection delay (46 ms by default) and measures from the first matching
  reading after a fresh pluck.

## [0.18.0] - 2026-12-10 - Play it back ear training

### Added
- Ear training has a second mode, Play it back: hear the open E string
  and a mystery note, then play the note on your bass. The microphone
  listens only after the notes have finished, and the note counts in any
  octave, on any string. A wrong note is named so you can try again (only
  the first note counts towards the score), and "Show me" gives the answer.
  Name it and Play it back keep their own score, streak and level.

### Architecture
- `eartraining.PlayedNoteListener` (a note counts once it is steady,
  once per pluck); `EarTrainingQuiz.answerPlayed` and `reveal`, with only
  the first answer to a question scored; `NoteMapper.midiNumberOf`.

## [0.17.0] - 2026-12-10 - Songs to learn in the library, ear training

### Added
- The library lists the 27 songs to learn after your lessons, under their
  stages, with a "Find tab" badge, and a new To learn filter shows only
  them. Tapping one opens the in-app finder for its bass tab or cover; the
  lesson you save from it keeps the song's title, so the song leaves the
  To learn list once it is in your library. The songs' tabs are not
  bundled with the app.
- Ear training (on the home screen): hear the open E string, then a
  mystery note, and pick its name. Each answer shows where the note is on
  the E string and plays it again. It starts with three choices between E
  and A; five right in a row unlock five choices up to B, then all twelve
  notes.

### Architecture
- `eartraining` feature: `EarTrainingQuiz`, `EarTrainingLevel`,
  `EarTrainingQuestion`, `EarTrainingAnswer`, `EarTrainingActivity`.
- `common.audio.SynthNotePlayer` and `SynthNote` (the synthesized bass
  player, shared by lessons and ear training); `NoteMapper.nameOf` and
  `frequencyOf`.
- `SongLibraryQuery.songsToLearnShown`, `SongSource.TO_LEARN`,
  `SongsToLearnAdapter`; the song finder takes search text apart from the
  song's title.

## [0.16.0] - 2026-11-14 - Rests and rhythm, and a song path

### Added
- Rests and note lengths, written as in tab with rhythm (Guitar Pro,
  Songsterr): whole, half, quarter, eighth and sixteenth values.
  - The tab shows each rest as its standard symbols in its own place
    between the notes.
  - "Hear how it sounds" plays each note for its length and keeps the
    rests silent.
  - Tempo mode follows the rhythm: no note is due during a rest, and the
    staff keeps scrolling through it.
  - The lesson editor sets a note's length and the rest after it; deleting
    a note leaves a rest so later notes keep their beat.
  - Songs opened from Guitar Pro, MusicXML or MIDI files keep their note
    lengths and rests (to the nearest sixteenth; silences longer than two
    bars are shortened). ASCII tabs have no standard way to write rests, so
    add them in the editor.
  - New built-in exercises: Counting rests and Staccato eighths.
- Songs to learn (under Add a song): a path of 27 songs in four stages,
  from Foundations to Dynamics and speed, each with the skill it teaches.
  Tapping a song opens the in-app finder for its bass tab or a bass cover;
  the songs themselves are not bundled.

### Architecture
- `practice.LessonRhythm`, `NoteValue`, `LessonTimeline`; `Exercise.rhythm`;
  `beats:` and `rests:` lines in the tab text format.
- `practice.songsearch.SongsToLearn`, `SongToLearn`, `LearningStage`.

## [0.15.1] - 2026-11-14 - Sheet music without false notes from rests and bar lines

### Fixed
- Sheet music no longer reads rests, the gaps between flags and beams,
  repeat-sign dots or the two digits of a time signature as notes: a
  hollow notehead's middle must now be closed all round, and a time
  signature whose digits merged in a low-resolution scan is skipped with
  the clef and key signature.
- A piano score's bar line, which runs down from the staff above, no
  longer passes for the stem of a note beside it.
- Key signature sharps that come out wide in a scan are applied, so F
  reads as F# in E minor on every staff.
- Low notes on a bold ledger line are read instead of being taken for a
  beam.
- On a real 100-dpi piano/vocal PDF, the bass staffs now read 100 of 103
  notes right with one false note, where before about one note in four
  was wrong.

## [0.15.0] - 2026-11-14 - Smooth synth bass, faint video tabs, version in Settings

### Added
- Settings shows the installed version and build number (under About),
  so a tester can tell which build is on the phone.

### Changed
- The synthesized bass sounds smooth instead of strident: each note starts
  from the rounded bend of a finger-plucked string, and a tone filter takes
  off the brightness above the range of a bass amp, while keeping the
  overtones a phone speaker needs to play low notes.

### Fixed
- Listen mode found no tab in bass covers that lay a strip of tab over
  the video with pale grey staff lines: the dark video around the strip
  hid the paper's tone, and the lines were too faint to count as ink. The
  light panel is now found and read on its own, and rows a little darker
  than the rows around them count as staff lines.

### Architecture
- `common.imaging.PaperPanelFinder`; `LuminanceImage.withInkDark` and
  `toRuledPanelBinaryImage`.

## [0.14.2] - 2026-11-13 - Android Studio syncs the project again

### Fixed
- Android Studio 2026.2.1 refused to sync the project ("incompatible
  version (AGP 9.5.1) of the Android Gradle plugin. Latest supported
  version is AGP 9.4.0"). The project now uses the Android Gradle Plugin
  9.4.0, and lint no longer suggests upgrading it.

## [0.14.1] - 2026-11-13 - Make Project works in Android Studio

### Fixed
- Android Studio's Make Project (Build > Make Project) failed with "task
  'unitTestClasses' not found": the Android Gradle Plugin 9 no longer
  creates the aggregate test-compile tasks Studio asks for. The app module
  now provides `unitTestClasses` and `androidTestClasses`, which compile
  the unit and device test sources.

## [0.14.0] - 2026-11-13 - Hear any lesson, piano scores, light-on-dark video tabs

### Added
- Hear any lesson on a synthesized bass (a plucked-string sound): "Hear
  how it sounds" on the practice screen follows along on the tab, and
  "Hear it from the selected note" in the lesson editor plays from the
  note you picked, so a generated lesson can be checked by ear before
  saving. Lessons taken from a song keep its rhythm (long silences
  shortened); others play one note per beat at their tempo.
- Listen mode reads tabs drawn light on a dark background as well as dark
  on light, and says when the video shows no tab, so it is clear the notes
  are being learned by ear.

### Fixed
- Piano and vocal scores (like the sheet music of a song book) were read
  as if every staff were a bass part. WaveFret now tells treble clef from
  bass clef and reads only the bass-clef staffs when a page has both;
  treble-only pages are read in treble clef and moved down into the
  bass's range.
- The clef, key signature and time signature at the start of each staff
  were read as notes, and a key signature's sharps were missed in
  low-resolution scans. They are now skipped, and a key signature is only
  trusted in the standard order of sharps or flats.
- Notes of the staff above no longer leak into a bass staff.
- A staff that lost a line in a poor scan no longer hides the rest of the
  page's sheet music: a 4-line staff only counts as tab when numbers sit
  on its lines.

### Architecture
- `common.audio.PluckedStringSynthesizer` (Karplus-Strong with a
  symmetric loop filter, so the pitch is exact);
  `practice.LessonPlaybackSchedule`/`ScheduledNote`; framework glue
  `LessonSynthPlayer` (streaming `AudioTrack`).
- `common.imaging.LuminanceImage` and `connectedInkShapes`;
  `practice.songimport.scan.Clef`, `ClefDetector`, `StaffHeader`,
  `StaffHeaderFinder`, `VideoFrameTabReader`.
- Android Gradle Plugin 9.5.1, Robolectric 4.18.

## [0.13.0] - 2026-11-13 - Tabs and sheet music from PDFs, tabs from videos, play-along with the right notes

### Added
- PDFs and photos with drawn tab staffs (Guitar Pro, MuseScore, Songsterr
  exports): WaveFret finds the staff lines, tells 4-line tab staffs from
  5-line music staffs, recognizes the fret numbers on each line and maps
  them to strings. When a page has both sheet music and tab, the tab is
  used. The result opens as editable tab.
- Sheet music in bass clef (experimental): filled and hollow noteheads,
  ledger lines, key signature and sharps/flats before a note; pitches are
  read an octave below written (as bass parts are notated) and placed on
  the fretboard. Rhythm isn't read. WaveFret asks the player to check the
  notes.
- Listen mode reads the tab shown in a YouTube video while it hears the
  video directly: about once a second it reads the video picture, joins the
  pages and scrolled views into one tab, and makes the lesson from that tab
  with its timing lined up to the video's sound.
- Any of your lessons can get a song for play-along (practice screen menu):
  a YouTube video (Listen mode lines the lesson up with it) or an audio
  file. The lesson's notes stay exactly as they are; only their timing
  comes from the song.
- Edit lesson in the practice screen menu, for every lesson you added.

### Fixed
- Tabs copied from websites that wrap long lines (the wrapped part, which
  may start with a fret number, is joined back to its line).
- Faint or anti-aliased staff lines and uneven line gaps in low-resolution
  pages and photos.

### Architecture
- `common.imaging` (`BinaryImage`, `InkThreshold`, `PixelRegion`,
  bitmap conversions, `ScreenFrameSource`); `common.textrecognition`
  (`ImageSymbolRecognizer`, `MlKitImageSymbolRecognizer`).
- `practice.songimport.scan` (`StaffFinder`, `Staff`, `StaffLineEraser`,
  `DrawnTabReader`, `NotationStaffReader`, `NotationTabArranger`,
  `ScoreImageReader`, `PageReading`, `ScannedSong`, `ScannedSongAssembler`,
  `DocumentSongReader`, `VideoTabCollector`, `VideoTabLessonBuilder`).
- `practice.songimport.AsciiTabWriter`, `LessonSynchronizer`;
  `OnDeviceLessonTranscriber.transcribeNotes`.

## [0.32.2] - 2026-12-25 - One pluck, one note

### Fixed
- A string left ringing no longer counts as a later note. In Habanera, the A
  still sounding when the F stopped was taken for the next A; in tempo mode two
  plucks could count as four notes.
- A note played over a string that still rings is heard, instead of only once
  that string fades.
- A wrong note no longer lets the right one, still ringing, count after it.

### Changed
- `NotePluckDetector` replaces `AttackDetector`: it listens for the expected
  note getting louder instead of the whole sound. `RingingNoteRemover` takes the
  last note played out of the sound.

### Known limits
- A soft pluck right after a loud one on the same string can be missed.
- Checked with synthesized strings, not yet with a real bass.

## [0.33.0] - 2026-12-25 - Birthday songs

### Added
- "Happy Birthday" (Patty and Mildred Hill, 1893, public domain) among the
  riffs people recognise, with its notes and rhythm, on the first three frets.
- A second birthday song among the songs to look up. Its notes are not
  included: it is sung as traditional, but its authorship is unclear.

## [0.33.1] - 2026-12-25 - Soft plucks

### Fixed
- A soft pluck while another string still rings is heard through a microphone
  that catches little of the lows, also on a bass up to 20 cents out of tune.

## [0.34.0] - 2026-12-25 - Groove lessons

### Added
- 20 groove lessons on the chords and rhythms behind the songs that can only be
  looked up: four-chord circle, disco octaves, twelve-bar blues, walking bass,
  celebration waltz in minor and major, and more. They contain no song's melody
  or signature riff, and name no song.

### Known limits
- When one note is repeated quickly (about three times a second), one or two in
  thirty can be missed. An octave over its own root needs the root stopped.

## [0.35.0] - 2026-12-25 - Fair timing and learning that lasts

### Fixed
- Notes are judged by when they were played. The time the phone takes to play
  the click, record the bass and analyse it no longer counts as being late, nor
  turns short notes into misses. The phone's own delay is learned from steady
  runs, separately for the speaker, wired and wireless headphones.
- Listening no longer runs on the thread that draws the tab and plays the click.

### Changed
- Each timed step of a riff takes three good runs. A bad run takes none away.
- The speed rises a little at a time (60, 70, 70, 80, 90, 100 %) instead of
  jumping from 70 to 100 %, and drops at once after a run below 60 %.
- The tricky bit takes three clean passes at full speed, instead of one.
- Lessons also take three good runs at a speed before suggesting the next.
- Seven groove lessons use chords and keys found for the songs they prepare for.

### Added
- A riff learned from memory comes back on the home screen on other days, until
  it has gone well on three different days; one riff a day at most.
- Eight groove lessons, from a minor show waltz to fast disco in E minor.

## [0.36.0] - 2026-12-25 - Three times, all right

### Changed
- A lesson is passed by three runs all right with the metronome, at any speed:
  the right notes (one miss allowed per 15, because the microphone misses some)
  and evenly timed. At most two count per day. Bad runs take nothing away.
  Before, finishing it once in any mode was enough. Old runs are recounted.
- One run all right leads from slow to medium speed, instead of three.
- "Next lesson" stays on today's lesson until two runs count or four were
  played, then brings back one lesson from another day, then a new one.
- Riffs, lessons and the tricky bit only get faster when the timing is even
  too. An uneven lesson is offered slower.
- An uneven run no longer says "usually right on the beat".

### Added
- The end card of a lesson shows its three dots, which notes were missed and
  when it is enough for today.

## [0.37.0] - 2026-12-25 - Every day, and for someone

### Added
- Today's practice on the home screen: warm-up, one new thing, the jam, behind
  one button. Any part can be played first. What counts as done comes from
  today's finished runs, wherever they were started.
- End cards name the next part, and the open E goes on to it. New material ends
  after three good runs, a lesson's daily limit, or eight tries. The set that
  finishes the day offers nothing more.
- A date to play for or with someone: a name, a day and songs. They become the
  new part one by one; the last ten days (or the last third, if there are fewer
  than thirty) rehearse every song.
- Note calls: once per jam set the band names two notes and the player finds
  them in any octave. A first go shows only the names, later ones the places.
  Missing them never lowers the level.
- "Las Mañanitas" in two halves, and simple bass parts for it and for "Happy
  Birthday" to play under a guitar or a voice.
- The mineral being worked on moved into "Your progress".
- A shape for each kind of mineral: rock, metal, crystal and cut gem.

### Changed
- Slow runs no longer count towards passing a lesson. Lessons passed that way
  are open again. Slow runs still keep the streak.
- Playing something already known is a warm-up, however often; it never uses up
  the day's new part.
- One missed day in seven no longer ends the streak.
- The difficulty score counts rhythm: notes off the beat and shorter than a
  beat. Rhythm that was only guessed is left out.
- The daily reminder opens today's next part instead of always the jam.

### Known limits
- "About 10 minutes" is an estimate, not measured.
- The chords of the "Las Mañanitas" bass part are our own.

## [0.38.0] - 2026-12-26 - Any song, any way

### Added
- Songs of any length are suggested. A long one is split into parts of up to 40
  notes, with "All of it" for the whole song.
- A button that switches every lesson between tab and bass-clef staff.
- Writing a song from scratch, by tapping on the tab or the staff: notes,
  chords, lengths, rests, sharps and flats, with undo.
- "Skills" on the home screen, with ear training and three new pages:
  - Read music: five levels, from the open strings to the notes above the
    staff. Eight in a row at the first try unlock the next level.
  - Chords on the bass: eight kinds on any root, to see, hear and have checked
    note by note, and four lessons that use them.
  - Play with a guitarist: chords in C D E or Do Re Mi, capo, common and
    surprise progressions, practice in following them, and written bass lines.
- Chords in the tab model, in text tabs, in playback and in the difficulty
  score. A chord counts only when all its notes sound.

### Changed
- Songs over 60 notes used to be left out of the suggestions.
- Ear training moved from the home screen into Skills.

### Known limits
- The upper note of an octave blends into the lower one, so it can't be checked.
- Guitar Pro, MusicXML and MIDI files still bring only the lowest note of a
  chord, and no beats per bar.
- The staff has no key signatures or beams, and the jam stays on tab.
- Following a guitarist takes one chord per bar.
- Without headphones, following plays only a count: the microphone would take
  the chords for the bass.
- Chords were tested with synthesized strings, not yet with a real bass.

## [0.38.1] - 2026-12-26 - Hear that it's right

### Added
- The tuner's chime also sounds for a whole chord, a note read right, a right
  answer in ear training and a good run of any lesson. A longer one sounds for
  new notes unlocked, a lesson or riff learned, and chords followed well enough
  to play with someone.

### Fixed
- A right chord no longer turns into "I can't hear…" as it fades.
- The build uses the IDE's own Java instead of any Java 25 already running.

## [0.39.0] - 2026-12-26 - In your hands

### Added
- The first practice of the day opens with the four open strings. One close
  enough passes with a chime; only a string that is clearly out has to be tuned
  exactly. It can be skipped for the day, or switched off in Settings.
- Reading music tells a string that is out of tune from a wrong note. Only the
  open string is ever blamed, and it doesn't count as a mistake.
- Following chords starts by finding each note, with no hurry. The tab shows
  where the current and the next notes are, and a hard run goes back to the
  notes and 10 BPM slower.
- A strummed acoustic guitar plays the chords, on the speaker too.
- Writing a song: "Add note", an empty place where the next note goes, rests
  that are tapped, given a length and deleted like notes, note and rest symbols
  beside the staff, and 14 time signatures from 2/4 to 12/8.

### Changed
- The metronome accents the first beat of the song's own bars, after any
  pickup, and clicks eighths in 6/8 and the like.
- Las Mañanitas is one song, with its bass part right after it. Progress on
  the two old halves is kept.
- "Tap the rhythm" says what it is for, and is hidden while writing a new song.

### Known limits
- The guitar on the speaker has no lows, and the string checks were only tried
  with synthesized sound, not yet with a real bass.
- Lessons and the jam don't yet tell a string out of tune from a wrong note.
- Reading music only recognises a string up to about 70 cents out (150 for a
  low E). Further out it still sounds like another note.
- A jam opened from its own home-screen icon checks only the open E.

## [0.40.0] - 2026-12-26 - Street-proof

### Added
- Writing a song: "Hear it all" plays it from the start, beside "From this
  note". Afterwards the note being written is selected again.

### Changed
- Sound counts only once it starts like a pluck: loud at once, then fading.
  Vehicles, which swell slowly, pass far less often for notes, chords or the
  open E that starts a run. This holds in lessons, the tuner, reading, ear training,
  chords and following a guitarist.
- Writing a song: the tab or staff stays on screen, shows the notes before the
  selected one and can be dragged. Title and tempo follow the notes.
- "Check mine" stops listening once the chord is right.
- The day's tuning check counts as done only when finished or skipped. Closed
  halfway, it comes back at the next practice.

### Fixed
- Street noise after a right chord counted as another strum, which replaced
  "That's the whole chord!" or chimed again.
- Chords are analysed away from the screen's own thread, so a slow phone no
  longer loses pieces of the sound.
- While writing, the tempo on screen is the one heard.

### Known limits
- Traffic was only simulated. A vehicle as loud as the bass still hides notes,
  and one humming near a chord's missing note can now and then pass for it.
- A string already ringing when the microphone opens isn't heard until it is
  plucked again.
- What is counted during a jam's riffs is judged as before.

## [0.41.0] - 2026-12-27

### Added
- **Ties** in Write a song: the same note twice in a row becomes one pluck as
  long as both. The staff draws the curve, and the real length is written above
  the choices. A song can also start with a rest.
- **Which string plays it**, chosen while writing on the staff.
- **Which strings to pluck**: on every tab, and in the jam, the strings of the
  note to play now have their names in a disc and the others a cross. Practice,
  Chords and Read music say it in words too. Nothing shows while the place of a
  note is for the player to find.
- The chord check says which strings to pluck when what it hears isn't the
  chord, instead of listening without an answer.

### Changed
- Chords are shown as near the open strings as their shape allows: an A fifth
  is A open and D fret 2, no longer frets 5 and 7. The pitches are the same.
- The chord screen no longer says to pluck "all the strings".
- A long note that starts between two beats is written up to the next beat
  first, as readers expect.
- Tied symbols have room on the staff instead of touching.

### Fixed
- Adding a note after a rest that opens a timed song no longer fails.
- `docs/tla/check.sh` finds the checker and Java, says so if one is missing, and
  covers `JamThreads`. All the models were run again.

## [0.42.0] - 2026-12-27

### Added
- **Slides, hammer-ons and pull-offs** in Write a song, between notes or whole
  chords. They are drawn as printed ("sl.", "h", "p"), heard, and count in
  practice without a new pluck.
- **Triplets**, **key signatures** and **bar numbers** in Write a song.
- **Repeat this bar**, once the song has a whole one, and a note before the
  first one.
- **Share this song**, under ⋮ in Practice: a file that another WaveFret adds to its
  library, or a PDF with staff and tab.
- Three chord lessons: Octaves together, Chords that slide and Seventh chords.
  With the four there were, every kind of chord has one.

### Changed
- Rests stay as written: an eighth, a quarter and a half rest in a row are three
  rests, in that order, instead of joining into one.
- Title, tempo, time and key signature are folded into one "song settings" row.
- The chord lessons are one tap from the top of Chords, and each says what it
  teaches.
- A song that is opened, shared or pasted keeps the name written inside it and
  never replaces another with the same name.

### Fixed
- "Listening" no longer shows while the microphone is off.
- After a chord, a lower note no longer counts before it is played.
- A # in a song's name is kept.

### Known limits
- The PDF file has not been opened on a phone yet; its pages were checked as
  pictures.
- Repeated bars are written out, not marked with repeat signs.
- A slide needs a note to come from and one to go to.

## [0.43.0] - 2026-12-27

### Added
- **Marks on notes** in Write a song: dead note, slap, pop, staccato, accent,
  palm mute, let ring, vibrato, harmonic, half and full bend. Each is drawn as
  printed and changes the sound when the song is heard.
- **Repeat signs**, for two to nine times. Practice, parts and difficulty use
  the song as it is played; editing, sharing and the PDF keep the signs.
- **Tempo changes** from any bar on, which also follow the practice speed.
- **Chord names and lyrics** over and under the notes.
- One "Marks, chord, words, repeats" button opens all of it.

### Changed
- Practice says how a marked note is played.
- The score counts only notes that can be heard, so dead notes are neither hit
  nor missed.

### Known limits
- Practice judges the note and its timing, not whether it was slapped, bent or
  muted.
- No first and second endings.
- Marks are not read from Guitar Pro, MusicXML or pasted tabs.
- WaveFret 0.42 and older can't open a shared song that has marks.

## [0.44.0] - 2026-12-27

### Added
- **Where should the band start?** The first jam asks once: new to the bass,
  knows some songs, or has played for years. For the last two, the first set
  finds the level, climbing or easing two levels at a time.
- **Too easy / Too hard** after a set moves the next one a whole level.
- **Tap any mineral** to start the jam there. Minerals skipped that way say
  "Not played yet", and one left halfway keeps its percentage.
- **How long have you played?** in Settings. After years, lessons open with
  the metronome at full speed, and one clean, steady run passes them.
- **Loop a few bars** in the practice menu, at 30 to 300 BPM, until stopped.

### Changed
- A mineral is earned only by playing its level to the end; easing off and
  coming back earns nothing. Everyone keeps the ones they
  have, and nobody who has jammed before is asked the question.
- A set in which no string is heard no longer lowers the level.

### Known limits
- A bar loop counts in again after every eight rounds, and isn't recorded.
- A song whose bars aren't known is looped by its notes, once each time.
- The levels were tried with a simulated bassist, not an experienced one.

## [0.45.0] - 2026-12-28

### Added
- **Every kind of playing counts for the day**: notes read, chords checked,
  answers by ear, chords followed, and runs, jams or play-alongs stopped early. About 20
  right notes make the day count, and the app says so.
- **A home screen widget** with the streak, whether today counts and what is
  next. One touch opens it, with the tuner first if the day's check is due.
- **Chord names**: Practice and Write a song name each chord from its notes,
  such as G/D, and the marks sheet offers to write the name down.
- **How to keep your streak**: touch the streak on Home for the rule, and
  whether your one missed day in seven is still left. For the first three days
  Home also says that one lesson is enough.
- Home says when the streak would end today, and counts full days.
- The reminder is offered once, after a day that counts, and "Reminder and
  widget" is in Settings too.

### Changed
- "Today counts" now says what for: your streak. A forgiven day and a streak
  that ended are explained in plain words.
- The reminder and the widget open on top of what was open, so a song half
  written is never closed.
- A streak that ended is shown as days played instead of a zero.
- A run that reaches its end without one right note is no longer recorded.
- The reminder opens the tuner first when the day's check is due, and says
  plainly when the streak would end that night.

### Known limits
- Chords are named from the written notes, not from the microphone.
- Full days are counted from this version on.
- The widget may take a few minutes after midnight to start the new day.

## [0.46.0] - 2026-12-28

### Added
- What chord is this? in Skills: play any chord and see its name and notes,
  one chord after another, hands free. New chords count for the day, and one
  it can't tell gets a "?" instead of a guess.
- Share a song as audio: the synthesized bass plays all of it, repeats
  included, into an .m4a file for WhatsApp or any other app.

### Fixed
- Share did nothing for a song that had been edited and renamed: an older
  Practice screen stayed underneath and still held the old copy. Saving now
  replaces that screen, and Practice always shows the song as it is now.
- If a file can't be made, the message says so.

### Known limits
- Naming by ear has only been tried with simulated basses. Octaves sound like
  one note to it, close chords high on the neck are harder, and beside traffic
  many chords stay unnamed and some get a wrong name.
- The audio file has not been tried on a phone yet.

## [0.47.0] - 2026-12-28

### Added
- A song can change key at any bar: touch a note in that bar, then "Marks,
  chord, words, repeats, key". The new sharps or flats show on the staff, in
  practice and on the PDF, and a tap on a line gives the note of that key.

### Changed
- While a song goes by on the staff, the clef shows the key of the notes beside
  it.
- A sign on the first note shown while writing is no longer cut off.

### Known limits
- A shared song that changes key needs this version or a later one to open.
- A tab doesn't show the key, because its frets already include it.
- Key changes in imported Guitar Pro, MusicXML and scanned files are not kept.

## [0.47.1] - 2026-12-29

### Fixed
- The tab rushed through short notes and crawled through long ones, as if the
  song changed speed. Notes are now as far apart as they last, so it moves as
  evenly as the click. A tab that waits for you keeps even spacing, so the next
  note stays in sight.
- A riff no longer gets faster after a run with missed notes, beyond the one in
  15 the microphone may miss itself: it says "Almost" and keeps the speed. A
  tricky bit gets faster only after a pass without any mistake.
- A man's voice was taken for low notes, because it is three times as high as
  they are.
- An open string that rings along with a lower note, without being touched, no
  longer counts as played.

### Known limits
- A voice on exactly the note that is due can still count.
- Tried with simulated voices and basses, not on a phone.

## [0.47.2] - 2026-12-29

### Added
- For one day, Home says which pain is normal and which means resting. It stays
  in Settings. There is no limit on playing.

### Fixed
- The second of two quick notes on the same string, such as 3-3 on the E string,
  was often missed.
- An open string an octave above the note before it was missed when that note
  stopped; 0.47.1 had made this worse.
- In the jam, a note was missed when the string before it kept ringing.

### Known limits
- In the jam, a high A over a ringing open A can still be missed.
- A very soft bass beside a loud speaker is heard less well.
- A voice on the very note that is due can still count, such as the open G in
  Happy Birthday.
- Tried with simulated basses, not on a phone.

## [0.48.0] - 2026-12-29

### Added
- Memorize a song: hear a phrase, sing it, then play it without the tab and
  without a clock. If a note doesn't come within about four seconds, only that
  note appears. Neighbouring phrases are then joined.
  Once you know a phrase, it starts by itself the next time you open it.
- What you have memorized is kept phrase by phrase. Knowing every phrase replaces
  the slow runs left in step 2; the full-speed runs stay.
- Slide the tab or staff with a finger to study a song without playing it.
- Phones that also use Spanish or another Do-Re-Mi language show "Sol" beside
  "G". Memorizing starts with one or two letters alone, and "Sol" goes away for a
  letter played right on two different days. Tapping the letter shows it again.

### Changed
- The big letter while practising is the note's name. It used to be the string's.
  The string and fret are on the line below.

### Known limits
- The microphone can't tell which finger plucks, so technique isn't judged.
- While memorizing, a missed note may be the microphone's fault; it only costs another go.
- Tried in simulation, not on a phone or with a bass.

## [0.49.0] - 2026-12-30

### Added
- Save my progress, in Settings: your own songs with their audio, results, days,
  riffs, minerals and choices go into one file, wherever you choose. WaveFret
  reads the file back before calling it saved.
- Restore replaces the progress in the app with the one in a file, after showing
  what each of them holds. It changes everything or nothing: if the phone
  switches off halfway, the old progress is back at the next start.

### Known limits
- Recordings, the reminder, the language and this phone's sound delay are not in the file.
- Tried in simulation, not on a phone.

## [0.50.0] - 2026-12-30

### Changed
- WaveFret has its own ID, `io.github.ryutakinzoku.wavefret`, because Google Play
  accepts no `com.example`. Phones take it for a new app: save your progress in
  0.49.0 first, then restore it here.
- "Bass cover on YouTube" opens YouTube itself.

### Added
- The privacy policy, in English and Spanish, from Settings.
- The Google Play page, its icon and banner, and a checklist for publishing (`docs/store`).

### Removed
- Lessons from YouTube videos, playing along with a video, and hearing or reading
  one through screen capture. Lessons already made keep their notes and timing.
  Playing along with your own audio files stays.

### Known limits
- The privacy page needs a contact email and GitHub Pages turned on.
- Checked with tests and rendered screens, not on a phone.

## [0.50.1] - 2026-12-30

### Fixed
- The Google Play file always carries both languages. Without this, a phone set to
  English could have received no Spanish when chosen in Settings.
- The checklist moves progress between phones and copies without deleting anything
  before it is checked.

## [0.51.0] - 2026-12-30

### Added
- **Your hands**: five cards with a picture, for what the app can't hear:
  holding the bass, plucking with two fingers, pressing lightly, which finger
  is which, and keeping the other strings quiet. One comes before a piece
  that needs it, never two in a row, and nothing listens while it is open.
  The hand button on a practice screen shows them all again. Players who said
  they have played for years don't get them.
- The day's warm-up has one short reminder for the hands. It is never scored.
- Small numbers under the tab suggest a finger, only in pieces where the hand
  can stay in one place. Low frets use the little finger, not the ring finger.
- A finished day ends with how many riffs you can play from memory.

### Changed
- A riff you know comes back from memory after 14 days, then 30, then every
  60. If it's forgotten, it comes back the next day and starts at 14 again.
  Riffs still count as known, and at most one a day is asked for.
- Warm-ups take turns: a day with a new riff warms up on the passed lesson
  you left longest, and a day with a new lesson warms up on a riff.
- Home offers a riff to play again only on a day that warms up on it.

### Fixed
- A known riff played badly is no longer praised with "Still yours". The app
  says it was forgotten and offers its notes again.

## [0.52.0] - 2026-12-31

### Added
- Memorizing ends by saying it is enough for today and leads to the next part
  of the day, instead of straight to the whole song without the tab.
- A run without the tab below 50% asks "Lost your place?", explains that the
  click doesn't wait, and offers what helps: the phrases, a slower try, or the
  rest of the day.
- Without the tab, the screen says which phrase the song is in and where the
  next one starts, to join in again after getting lost.
- Both note names together, the letter and Do-Re-Mi, on every screen that names
  a note or a string, if the phone or the app uses a Do-Re-Mi language. The
  tuner's subtitle, songs saved as PDF or tab, and the chords you type to
  accompany someone keep one name.

### Changed
- The last step of a riff goes 70%, 85% and 100% of its speed instead of three
  runs at 100%. The later checks on other days stay at full speed.
- A riff with phrases left to memorize goes on with them the next time.
- A letter the player knows keeps its Do-Re-Mi name. Only the quiz that asks
  for a note by its letter shows the letter alone.

## [0.53.0] - 2026-12-31

### Added
- A date to play for someone has a progress bar on Home, and its own screen has
  one for each song, with the step it is at or the day its turn comes.
- The bar counts good runs and memorized phrases towards playing each song from
  memory. It never goes down, and it is full only once every song is ready.
- A song you have already gone through note by note joins your riffs, and the
  date, at step 2 instead of step 1.

## [0.53.1] - 2026-12-31

### Fixed
- The last note of a run is seen right or wrong for a second before the result
  opens. Stopping or leaving in that second still saves the run.

## [0.54.0] - 2026-12-31

### Added
- Touch a song on the date's screen to practise it. It joins your riffs, and a
  long one asks for its part first.
- A forgotten date can be brought back with Undo, and leaving with changes asks
  whether to save them.

### Changed
- The songs for a date are learned in the order you tick them.
- Save shows only when there is something to save, and the explanation only
  before there is a date.
- Icons stand beside their words on every wide button.
- Plainer words on Home, in the jam's result, the reminder screen and after a
  run that got lost.

### Fixed
- A deleted song no longer counts among the songs of a date on Home.
- Choosing all of a song that had grown past 60 notes no longer loses its steps.

## [0.55.0] - 2027-01-01

### Added
- Notes on the neck, in Skills: play a named note on the string asked for, or
  name a marked fret. One string at a time, then sharps and flats, then frets 5
  to 12. Missed notes come back more often, and progress is saved per place.
- The day's practice starts with eight of them, about a minute. It can be
  skipped for the day, or switched off in Settings.
- The tuner shows the pitch it hears in Hz and, when a string is far off, which
  note it is. When another string seems to be sounding, it says so and gives no
  order to turn a peg.

### Changed
- The tuner no longer takes three times or half of a string's pitch for the
  string itself: it may be another note.

### Fixed
- The tuner could call a string in tune after hearing the right pitch for a
  moment. Now the string has to keep sounding in tune.
- A tuned string keeps its whole name on its button.
- In Read music, the note before, still ringing, is no longer a wrong answer.

## [0.56.0] - 2027-01-01

### Added
- Empty bar before and Empty bar after, in Write a song: a forgotten bar goes
  where it belongs. Tap it, or use Add note and Add rest, to fill it; the bars
  after it stay in place. A note held over the bar line is split there.

## [0.56.1] - 2027-01-01

### Changed
- The buttons for an empty bar are below Undo and Delete, so the note lengths
  stay in sight.

### Fixed
- Shortening or deleting a note or rest in the added bar leaves the bars after
  it in place, also once the bar is full.
- A length that doesn't fit in the added bar becomes as long as the room left.

## [0.57.0] - 2027-01-01

### Removed
- Every name of a song or artist under copyright: the path of 27 songs to
  learn, with its To learn filter, and the famous riffs that had to be looked
  up. The riffs offered are public-domain tunes, and all come with their notes.
  Any other song can still be found by typing its name, and songs already
  saved or on the list stay.

### Fixed
- Messages that explain why something can't be done while writing a song were
  cut after two lines. Messages at the bottom of every screen now show all
  their words, for as long as it takes to read them.
