# Flow audit: from the home screen to playing

WaveFret 0.28.1, 2026-12-25. Method: `happy-path-audit`. Touch, bass in hand.
Everything is **traced** from the code, not measured on a phone. No seconds are
estimated for taps, because the method's timings are for a mouse. Counting starts
on the home screen; opening the app is one more tap.

## Result in 0.29.0

All three reductions are built. Traced from the code again, not measured.

| Flow | 0.28.1 | 0.29.0 by touch | 0.29.0 by plucking |
|---|---|---|---|
| A | 1 | 1 | 1, plus a pluck |
| B | 10 | 6 | 2, plus 4 plucks |
| C | 3 | 2 | 1, plus a pluck |

A pluck also starts the next step, so B needs fewer taps than the target of 5.
The very first run still needs "Start" and one tap to allow the microphone.
The rest of this document describes 0.28.1.

## Totals

| Flow | Taps | Screens after home | Text typed |
|---|---|---|---|
| A. First Jam note | 1, plus a pluck | 1 | 0 |
| B. First riff learned, every step passed first time | 10 | 2, plus 4 summaries | 0 |
| C. Carry on with a riff another day, to the next run | 3 | 2 | 0 |

The first time ever, add one tap to allow the microphone.

## A. First Jam note

| # | Screen | Action | Wait |
|---|---|---|---|
| 1 | Home | Tap "Start the band" | |
| 2 | Jam | Pluck the open E | Listen (2 bars) and count (1 bar): about 12 s at 60 BPM |
| 3 | Jam | Play | |

The Jam icon and the reminder skip step 1. After a set, a pluck starts the next
one. Nothing worth cutting: the wait is the preparation time the player asked for.

## B. First riff learned ("Shave and a Haircut")

| # | Screen | Action | Bass in hand |
|---|---|---|---|
| 1 | Home | Tap "Open my riffs" | |
| 2 | Play something | Tap "Start" (about 22 other riffs on show) | |
| 3 | Riff, step 1 | Tap "Start", play | yes |
| 4 | Summary | Tap "Go to the next step" | yes |
| 5 | Riff, step 2 | Tap "Start", play | yes |
| 6 | Summary | Tap "Go to the next step" | yes |
| 7 | Riff, step 3 | Tap "Start", play | yes |
| 8 | Summary | Tap "Go to the next step" | yes |
| 9 | Riff, step 4 | Tap "Start", play | yes |
| 10 | Summary | Tap "Done" | yes |

Each failed run adds one tap. "Hear how it sounds" is one more, and optional.

## What it costs

- 8 of the 10 taps come while the player is holding the bass.
- "Try again" starts the run by itself. "Go to the next step" only closes the
  summary, so the player has to tap "Start" as well
  (`PracticeActivity.showSummary`, `onNextStep = summarySheet::dismiss`).
- The help says "Hear it once, then play it", but nothing plays unless the player
  taps for it. The Jam always plays the riff first.
- The home card names the next riff but opens the list, not the riff.

## Reductions

| # | Proposal | Taps, flow B | Taps, flow C | Effort | Trade-off |
|---|---|---|---|---|---|
| 1 | "Go to the next step" starts the run, with a longer count to get ready | 10 → 7 | 3 | Small | Less time to read the step's help |
| 2 | The home card opens the next riff; "All my riffs" stays as a second button | 7 → 6 | 3 → 2 | Small | One more button on the card |
| 3 | Pluck the open E to start or try again, as in the Jam | 6 → 5 | 2 → 1 | Medium | A stray pluck could start a run |

Retries also stop costing a tap with 3.

## Budget

| Flow | Today | Target after 1 to 3 |
|---|---|---|
| A | 1 | 1 |
| B | 10 | 5 |
| C | 3 | 1 |

## Also seen

With an empty list, "Shave and a Haircut" is shown twice: as the first riff and
again under "Riffs people recognise" (`SetlistRows.build`).

## Not verified

Taps on a real phone, where people hesitate, and whether a pluck is heard as
reliably on the riff screen as in the Jam.
