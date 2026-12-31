Dr. Unslopovich's diagnosis
Verdict: It counted down to the big day, and forgot it at a single touch.
Stack: native Android, Kotlin, Views, Material 3
Reviewed: the date's screen in full; Home, reminder and widget, chords, accompanying, reading, tuner, hands, jam and run summaries, writing and settings from one screenshot or more each. Tasks: see how ready the songs are, and practise one. From Robolectric screenshots, dark English and light Spanish at the largest text. Not on a phone.
Score (the date's screen): before 14/24 Admitted. Task path 2 · Truth 2 · Native fit 3 · States 1 · Access 3 · Specificity 3
After: 21/24 Discharged. Task path 4 · Truth 4 · Native fit 3 · States 3 · Access 4 · Specificity 3
Performance: Not profiled.

Critical (fixed)
- GigActivity.kt: "Forget this date" deleted the plan with neither undo nor question -> Undo

Noticeable (fixed)
- GigActivity.kt: songs showed 7% and could not be opened -> a touch practises them
- GigActivity.kt: "in the order you'll learn them" was the order of the list -> the order they are ticked in
- GigActivity.kt: Back dropped changes without a word -> it asks
- GigActivity.kt: Save was the loudest button with nothing to save, and an explanation came before the songs -> both only when they are news
- MainActivity.kt: a deleted song counted in "1 of 2 songs ready" and not in the bar -> in neither

Minor (fixed)
- 26 wide buttons in 13 layouts: the icon stood far from its words -> beside them
- strings.xml: "Welcome back." before the useful half -> gone. Found on 2026-12-25 and left then
- strings.xml: idioms and a sentence that needed reading twice -> plain words, below

Waived
- fixed-text-size, LessonEditorActivity.kt:128 and JamActivity.kt:168: they read the text size setting, not ignore it
- buzzword-copy, ChordTabs.kt:94: a comment about chords

Worth keeping
- One bar per song, with the step or the day its turn comes.

Not checked
- A real phone, TalkBack read aloud, performance, a fresh reviewer.

Rewritten
- "Welcome back. Ready for today's practice?" -> "Ready for today's practice?", and the two like it
- "That was tight." -> "Nearly every note."
- "Put the band where your feed is" -> "Open the jam instead of scrolling"
- "Your thumb knows where the feed lives. Move that app off your home screen and leave this in its place: one tap, one pluck, music." -> "Put the jam on your home screen, where the app you scroll most is now. One tap opens it."
- "A score this low often means that, not that you forgot the notes. The click doesn't wait." -> "With a score this low, you probably got lost in the song. It doesn't mean you forgot the notes: the click doesn't wait."
- New: "Date forgotten", "Save your changes?", "Don't save"
- The same lines in Spanish.
