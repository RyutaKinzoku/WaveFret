# Flow audit: preparing for a date

Traced from the code of 0.53.1; not timed on a phone. Touch, so no seconds are given.

- **Start:** the app is open on Home, with a date and two songs planned.
- **A. Practise one of its songs**, one not yet in the player's riffs.
- **B. Plan a new date** with two songs.
- **C. Finish a run** and know whether the last note was right.

## Steps

| Flow | Before (0.53.1) | Now (0.54.0) |
|---|---|---|
| A | All riffs, Add one of my lessons, the song in a list of every lesson, its Start button | The date's card, the song |
| B | The card, the day button, the day, OK, Choose songs, two songs, Choose, Save | the same |
| C | Play the last note; since 0.53.1 its color stays for a second | the same |

A song over 60 notes asks for its part the first time: one more tap in A, before and now.

## Totals

| Flow | Taps before | Taps now | Fields | Decisions now |
|---|---|---|---|---|
| A | 4, with a long list to search | 2 | 0 | 1 |
| B | 9 | 9 | 0, the name is optional | 2 |
| C | 0 | 0, and 1 s of waiting | 0 | 0 |

## Reductions

| Proposal | Taps | Effort | Trade-off | Decision |
|---|---|---|---|---|
| Open a song from the date's screen | -2 | small | none | built |
| Offer Save only for a change, and ask on leaving with one | 0 | small | one more dialog, only when something would be lost | built |
| Suggest a day | -2 | small | a guessed day is wrong nearly always | no |
| Save a new date by itself once it has a day and a song | -1 | small | nobody would know when it is planned | no |

## Budget

- A: 2 taps. B: 9. `GigScreenTest` fails if a song can't be opened from the date.

## Not verified

- On a phone, or with someone who has never planned a date.
