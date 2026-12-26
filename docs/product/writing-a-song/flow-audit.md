# Flow audit: writing a song

WaveFret 0.39.0 against 0.40.0, 2026-12-26. Method: `happy-path-audit`. Touch.
Everything is **traced** from the code and from screens rendered by tests, not
measured on a phone. No seconds are given, because the method's timings are for
a mouse.

- **Start:** home screen. **Goal:** a song of 8 notes, each on its own string and
  fret, all quarter notes, heard from its start and saved.
- **Person:** first time writing, keeping the title and tempo the app gives.

## Totals

| | 0.39.0 | 0.40.0 |
|---|---|---|
| Taps | 22 | 20 |
| Scrolls | 3 | 0 |
| Text typed | 0 | 0 |
| Written notes in sight while adding the next (411 dp wide) | the selected one, and half of one before it | 5 on the tab, 4 on the staff |

## Steps

| # | Screen | Action | 0.39.0 | 0.40.0 |
|---|---|---|---|---|
| 1 | Home | Open the songs | 1 tap | 1 tap |
| 2 | Library | Add a song, then Write a song | 2 taps | 2 taps |
| 3 | Writing | First note: choose its fret | 1 tap | 1 tap |
| 4 | Writing | Seven more: tap the string in the empty place, choose the fret | 14 taps | 14 taps |
| 5 | Writing | Hear the whole song | scroll to the list, tap note 1, close its sheet, scroll back, tap Hear: 3 taps | "Hear it all": 1 tap |
| 6 | Writing | Save | 1 tap | 1 tap |

The third scroll of 0.39.0 is reaching Hear, half hidden behind Save. Frets above
6 need one sideways scroll in both.

## What was cut

1. **Hearing it all** is one tap from anywhere on the screen, and afterwards the
   note being written is selected again.
2. **Looking back** needs nothing for the last few notes, and a drag for the rest.
   It used to need the list below, whose rows open a sheet.
3. **Title and tempo** come after the notes, so they no longer push the writing
   controls down.

## Budget

20 taps, 0 scrolls and 0 fields for these 8 notes: 2 taps a note, plus 4.

## Left alone

- Two taps a note (string, then fret) is the floor without a fretboard to tap.
  That would be another way of writing, not a cut.
- Checked by no one with a phone in hand yet.
