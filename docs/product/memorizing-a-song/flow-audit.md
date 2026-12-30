# Flow audit: from the home screen to a phrase played without the tab

WaveFret 0.48.0, 2026-12-29. Method: `happy-path-audit`. Touch, bass in hand.
Everything is **traced** from the code, not measured on a phone, except where it
says otherwise. No seconds are given for taps, because the method's timings are
for a mouse. Counting starts on the home screen.

- **Goal:** the first phrase of Happy Birthday, played without the tab.
- **A. Returning player:** the riff is at step 3.
- **B. Just played:** the summary of a good run in step 2 is on screen.

## Steps

| # | Flow | Screen | Action | Wait | Decision |
|---|---|---|---|---|---|
| 1 | A | Home | Tap the riff's button | | which card |
| 2 | A | Practice | Tap "Memorize it", under "Hear how it sounds" | | memorize or play |
| 1 | B | Summary | Tap "Memorize it", the main button | | memorize or again |
| 3 / 2 | both | Memorize | Tap "Start" | | |
| 4 / 3 | both | Memorize | Play up to two notes by their letter (only with Do-Re-Mi) | up to 8 s before each is shown | |
| 5 / 4 | both | Memorize | Listen, then sing | the phrase twice, 5 to 16 s | |
| 6 / 5 | both | Memorize | Play it | 1.5 s to get ready | |

## Totals

| Flow | Taps | Fields | Screens after the start | Decisions |
|---|---|---|---|---|
| A, before | 3 | 0 | 2 | 2 |
| A, now | 2, or 3 the first time | 0 | 2 | 2 |
| B, before | 2 | 0 | 1 | 1 |
| B, now | 2 the first time, then 1 | 0 | 1 | 1 |

The first time ever, add one tap to allow the microphone.

## Reductions

| Proposal | Taps | Effort | Trade-off | Decision |
|---|---|---|---|---|
| Start by itself once a phrase is known: the player has read what this is and has just asked for it | -1 | small | sound starts on opening; "Stop" is where "Start" was | built |
| Start by itself the first time too | -1 | none | nobody would have read what is about to happen, which confused the player in the jam (0.21) | no |
| Open Memorize straight from Home | -1 | medium | a third button for the same riff on a full screen | no |
| Skip the listening for phrases already heard today | 0, about 10 s | small | singing it first is part of learning it | no |

## Budget

- A: 3 taps the first time, 2 after that. B: 2, then 1. No fields.
- `MemorizeScreenTest` fails if a returning player has to press Start.

## Not verified

- Whether players sing, or wait in silence. Only a person can tell.
- How long a real microphone takes to hear the first note.
