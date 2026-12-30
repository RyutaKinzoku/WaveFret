Dr. Unslopovich's diagnosis
Verdict: It asked players to learn "by heart", then hid the only two strings they needed.
Stack: native Android, Kotlin, Views, Material 3
Reviewed: Memorize (then "By heart"), the practice screen's way in, the end-of-run sheet. Task: play a phrase without the tab. From Robolectric screenshots: dark English, light Spanish at 150% text on 360 x 640 dp. Not on a phone.
Score: before 15/24 Admitted. Task path 2 · Truth 3 · Native fit 3 · States 3 · Access 1 · Specificity 3
After: 20/24 Outpatient. Task path 3 · Truth 3 · Native fit 4 · States 3 · Access 3 · Specificity 4
Performance: Not profiled.

Critical (fixed)
- activity_memorize.xml: the tab was cut off below G and D on a small phone with large text -> above the note count; a test checks that all of it is visible

Noticeable (fixed)
- strings.xml: "By heart" is an idiom, and the app already said "from memory" -> "Memorize"
- strings.xml: "in time", "no clock", "if a note doesn't come" -> plain words
- PracticeActivity.kt: a pluck no longer started the next run on this one sheet -> it does again
- MemorizeActivity.kt: returning players pressed Start for what they had just asked for -> starts by itself

Minor (fixed)
- activity_memorize.xml: button icons stood far from their words -> beside them, as on the practice screen

Worth keeping
- One big instruction at a time, and a forgotten note shown alone.

Not checked
- A real phone, TalkBack read aloud, performance, and whether a new player understands it unaided.

Rewritten
- "By heart" -> "Memorize"; "Learn it by heart" -> "Memorize it"; "You know 1 of 4 by heart." -> "Memorized: 1 of 4"
- "If a note doesn't come, you see just that one." -> "If you forget a note, you see just that one."
- "No tab, no clock. Take your time." -> "Play it without the tab. Take your time."
- "Both phrases, one after the other. No tab." -> "Play both phrases, one after the other, without the tab."
- "It comes back next time." -> "You get another go at it next time."
- "The rest comes back next time you open this." -> "Next time you go on with the rest."
- "The whole song is in your head. Now play it in time." -> "You know the whole song. Now play it with the click."
- "Play it in time" -> "Play it with the click"; "2 of 6 notes" -> "Notes: 2 of 6"
- The same lines in Spanish.
