# Checking the jam's timing with TLA+

`JamThreads.tla` models how the jam's three workers hand over to each other:
the screen, the band and the microphone. TLA+'s checker, TLC, tries every
order in which their steps can happen, which tests cannot.

It checks the model, not the Kotlin. When the hand-over in `JamActivity`,
`TuneUpWatch` or `JamSession.playInto` changes, change the model too.

`Fixed = FALSE` is the app up to 0.28.0 and `Fixed = TRUE` is 0.28.1.

| Property | Up to 0.28.0 | 0.28.1 |
|---|---|---|
| `TheRecapIsNotSkipped` | broken | holds |
| `OnlyHeardTurnsCount` | broken | holds |
| `NoSharedCheck` | broken | holds |
| `NoSetWithoutABand`, `NoFrozenScreen`, `AtMostOneLiveMicrophone` | holds | holds |
| `ABrokenSpeakerEndsTheSet`, `OldMicrophonesStop` (eventually) | holds | holds |

To run it, get `tla2tools.jar` (1.8.0) from the
[TLA+ releases](https://github.com/tlaplus/tlaplus/releases) and, in this folder:

```
java -cp /path/to/tla2tools.jar tlc2.TLC JamThreads
```

The app does not need TLA+ to build. What one set can contain is checked on
the real code instead: `JamConductorTest.everyPossibleSetKeepsItsPromises`
plays every combination of nailed, half-right and missed goes.
