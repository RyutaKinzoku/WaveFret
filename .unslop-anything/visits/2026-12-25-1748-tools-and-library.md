Dr. Unslopovich's diagnosis
Verdict: Search for a song it doesn't have and it says you own none, and at the largest text size one way of adding a song has no height at all.
Stack: Kotlin, Android Views, Material 3. Phones.
Reviewed: tuner, recorder, library, add-a-song and edit-note sheets, ear training, lesson editor, tap the rhythm, song finder, listen, play along, reminder, settings, in 0.30.0. Top tasks: tune, add a song. From screens rendered by tests (411 x 891 dp dark; 360 x 740 dp light, Spanish, largest text), not a running phone. Offline behaviour read from code.
Score: ~15/24 Admitted  Task path 3 · Truth 2 · Native fit ~3 · States ~2 · Access ~2 · Specificity 3
Performance: Not profiled.

Treated in 0.31.0: all Critical and Noticeable findings, and the same squeezing in the edit-note sheet. Still open: Minor and Ask first.

Critical
- app/src/main/res/layout/bottom_sheet_add_song.xml:2 The sheet doesn't scroll. At the largest text size "Tab or sheet music from a photo or PDF" measures 0 dp high, so it can't be reached (17 dp on a 360 x 640 dp phone with normal text). -> Put the options in a NestedScrollView, as the songs-to-learn sheet has.
- app/src/main/java/com/example/wavefret/practice/SongLibraryActivity.kt:245 A search with no match shows "No songs here yet. Add a tab...", though the library is full. -> Say nothing matches the words searched, and offer to find that song.
- app/src/main/java/com/example/wavefret/practice/playalong/YouTubePlayAlongPlayer.kt:135 With no internet the player's script never loads and nothing reports it, so play along and listen stay on "Loading the song..." with Play disabled. Read from code, not run. -> Report a failed load or a long wait, with "Try again".

Noticeable
- app/src/main/java/com/example/wavefret/practice/songsearch/SongFinderActivity.kt:215 A page that fails to load isn't handled, and "Use the tab on this page" stays enabled over it. Read from code. -> A message with "Try again", and the button off until a page has loaded.
- app/src/main/java/com/example/wavefret/eartraining/EarTrainingActivity.kt:176 The answers can be tapped before the notes are played, and a tap by mistake counts as an answer and can end the streak. -> Enable them once the notes have been heard.

Minor
- app/src/main/java/com/example/wavefret/practice/SongLibraryActivity.kt:293 "Songs to learn" carries the trophy, which since 0.30.0 means something just learned. -> Another icon.
- app/src/main/res/values/strings.xml:42 Ear training opens with "Right: 0 of 0 · streak 0". -> Show it after the first answer.
- app/src/main/res/layout/item_exercise_picker.xml:51 At the largest text size "Recommended" touches the lesson's details. -> A gap between them.

Ask first
- app/src/main/res/layout/bottom_sheet_add_song.xml:22 Eight ways to add a song at once, and "Songs to learn" is already a filter in the library. -> Fewer first choices, the rest behind "More ways". Moves controls the player may use.

Worth keeping
- The tuner: one letter, one needle, "Too low · tighten the string", and a sound for each string. Healthy.
- Recorder, reminder and settings. Healthy.
- Deleting a take asks first, and so does leaving a lesson with unsaved changes.

Not checked
- A real phone, TalkBack, measured contrast, landscape, tablets, performance, being offline on a device.
- Pages inside the finder's browser, the video player, dialogs with the keyboard open.
