----------------------------- MODULE JamThreads -----------------------------
(***************************************************************************)
(* The jam screen's three workers and how they hand over to each other:    *)
(*   main  - buttons, leaving and coming back, starting and ending a set   *)
(*   band  - composes turns and writes them to the speaker                 *)
(*   mics  - listen; between sets, an open E starts the next one. After    *)
(*           leaving and coming back an old one can still be finishing.    *)
(*                                                                         *)
(* Fixed = FALSE is JamActivity up to 0.28.0, Fixed = TRUE is 0.28.1.      *)
(* The first jam ever opens with a question (0.44): nothing listens until   *)
(* it is answered, and a string still ringing then must fall silent first. *)
(* Assumption: a set that is heard to its end outlasts any single          *)
(* microphone reading (minutes against 23 ms).                             *)
(***************************************************************************)
CONSTANTS
  Fixed,
  Bug  \* "none", or a mistake to put back: "listensWhileAsking", "answerTakesTheRinging"

VARIABLES
  mainPc,       \* "idle", or halfway through stopping: "toRecap", "toStart"
  resumed,      \* the screen is in front
  screen,       \* "ask", "answered" (start, just after the answer), "start", "play", "recap"
  band,         \* "none", "loading", "playing", "ended", "failed"
  stream,       \* "none", "ok", "broken"
  session,      \* what the microphones see: is there a set to play in?
  sharedCheck,  \* the one tune-up check of the old code: "needsQuiet" or "open"
  mic,          \* mic[m]: pc "off", "top", "feed", "post"; cancelled; check; isStale
  ringing,      \* a string is sounding
  quietSince,   \* the strings have been silent since the last set ended
  unheard,      \* a turn was scored although nobody could hear it
  badRestart,   \* a string left ringing started a set over the recap, or right after the answer
  unheardSaved  \* such a score reached the player's saved level

vars == <<mainPc, resumed, screen, band, stream, session, sharedCheck, mic,
          ringing, quietSince, unheard, badRestart, unheardSaved>>

Mics == {1, 2}
Off == [pc |-> "off", cancelled |-> FALSE, check |-> "open", isStale |-> FALSE]

Init ==
  /\ mainPc = "idle" /\ resumed = FALSE /\ screen \in {"ask", "start"}
  /\ band = "none" /\ stream = "none" /\ session = FALSE
  /\ sharedCheck = "open" /\ mic = [m \in Mics |-> Off]
  /\ ringing = FALSE /\ quietSince = TRUE
  /\ unheard = FALSE /\ badRestart = FALSE /\ unheardSaved = FALSE

-----------------------------------------------------------------------------
(* The player *)
StringPlucked ==
  /\ ~ringing /\ ringing' = TRUE
  /\ UNCHANGED <<mainPc, resumed, screen, band, stream, session, sharedCheck, mic, quietSince, unheard, badRestart, unheardSaved>>

StringStops ==
  /\ ringing /\ ringing' = FALSE /\ quietSince' = TRUE
  /\ UNCHANGED <<mainPc, resumed, screen, band, stream, session, sharedCheck, mic, unheard, badRestart, unheardSaved>>

-----------------------------------------------------------------------------
(* Main thread *)

Started(micAfter) ==
  /\ band' = "loading" /\ stream' = "ok" /\ screen' = "play" /\ unheard' = FALSE
  /\ mic' = micAfter

TapStart ==
  /\ mainPc = "idle" /\ resumed /\ band = "none" /\ screen # "ask"
  /\ Started(mic)
  /\ UNCHANGED <<mainPc, resumed, session, sharedCheck, ringing, quietSince, badRestart, unheardSaved>>

\* The answer opens the start screen and only then the microphone.
Answer ==
  /\ mainPc = "idle" /\ resumed /\ screen = "ask" /\ screen' = "answered"
  /\ quietSince' = ~ringing
  /\ \E m \in Mics :
       /\ mic[m].pc = "off"
       /\ mic' = [mic EXCEPT ![m] = [Off EXCEPT !.pc = "top", !.check = IF Bug = "answerTakesTheRinging" THEN "open" ELSE "needsQuiet"]]
  /\ UNCHANGED <<mainPc, resumed, band, stream, session, sharedCheck, ringing, unheard, badRestart, unheardSaved>>

HandleReady(m) ==
  /\ mainPc = "idle" /\ mic[m].pc = "post" /\ ~mic[m].cancelled
  /\ LET back == [mic EXCEPT ![m].pc = "top"] IN
     IF band = "none" /\ (screen # "ask" \/ Bug = "listensWhileAsking")
     THEN /\ Started(back)
          /\ badRestart' = (badRestart \/ (screen \in {"recap", "answered"} /\ ~quietSince))
     ELSE /\ mic' = back /\ UNCHANGED <<band, stream, screen, unheard, badRestart>>
  /\ UNCHANGED <<mainPc, resumed, session, sharedCheck, ringing, quietSince, unheardSaved>>

Loaded ==
  /\ mainPc = "idle" /\ band = "loading"
  /\ band' = "playing" /\ session' = TRUE
  /\ UNCHANGED <<mainPc, resumed, screen, stream, sharedCheck, mic, ringing, quietSince, unheard, badRestart, unheardSaved>>

\* stopBand(), first half: the microphones stop seeing the set. The fixed code
\* first makes their checks out of date. (Doing that when a set starts is not
\* enough: a silence while the band loads would open the check again.)
OutOfDate(mics) == [m \in Mics |-> [mics[m] EXCEPT !.isStale = TRUE]]
StopBand(next) ==
  /\ mainPc' = next /\ band' = "none" /\ stream' = "none" /\ session' = FALSE
  /\ quietSince' = ~ringing

FinishSet ==
  /\ mainPc = "idle" /\ band \in {"ended", "failed"}
  /\ StopBand(IF band = "ended" THEN "toRecap" ELSE "toStart")
  /\ unheardSaved' = (unheardSaved \/ unheard)
  /\ mic' = OutOfDate(mic)
  /\ UNCHANGED <<resumed, screen, sharedCheck, ringing, unheard, badRestart>>

\* stopBand(), second half: the old code only now asked for quiet first.
Stopped ==
  /\ mainPc # "idle" /\ mainPc' = "idle"
  /\ sharedCheck' = "needsQuiet"
  /\ screen' = IF mainPc = "toRecap" THEN "recap" ELSE "start"
  /\ UNCHANGED <<resumed, band, stream, session, mic, ringing, quietSince, unheard, badRestart, unheardSaved>>

Leave ==
  /\ mainPc = "idle" /\ resumed /\ resumed' = FALSE
  /\ mic' = [m \in Mics |-> IF mic[m].pc = "off" THEN mic[m] ELSE [mic[m] EXCEPT !.cancelled = TRUE, !.isStale = @ \/ band # "none"]]
  /\ IF band = "none"
     THEN UNCHANGED <<mainPc, band, stream, session, quietSince, unheardSaved>>
     ELSE StopBand("toStart") /\ unheardSaved' = (unheardSaved \/ unheard)
  /\ UNCHANGED <<screen, sharedCheck, ringing, unheard, badRestart>>

ComeBack(m) ==
  /\ mainPc = "idle" /\ ~resumed /\ mic[m].pc = "off"
  /\ resumed' = TRUE /\ sharedCheck' = "open" /\ quietSince' = TRUE
  /\ \E first \in {"open", "needsQuiet"} : \* opened normally, or after another part of the day
       mic' = IF screen = "ask" /\ Bug # "listensWhileAsking" THEN mic
              ELSE [mic EXCEPT ![m] = [Off EXCEPT !.pc = "top", !.check = first]]
  /\ UNCHANGED <<mainPc, screen, band, stream, session, ringing, unheard, badRestart, unheardSaved>>

-----------------------------------------------------------------------------
(* Microphone threads: one reading is look for a set, then feed the check *)
Look(m) ==
  /\ mic[m].pc = "top"
  /\ mic' = [mic EXCEPT ![m] = IF @.cancelled THEN Off ELSE IF session THEN @ ELSE [@ EXCEPT !.pc = "feed"]]
  /\ UNCHANGED <<mainPc, resumed, screen, band, stream, session, sharedCheck, ringing, quietSince, unheard, badRestart, unheardSaved>>

Feed(m) ==
  /\ mic[m].pc = "feed"
  /\ LET before == IF ~Fixed THEN sharedCheck ELSE IF mic[m].isStale THEN "needsQuiet" ELSE mic[m].check
         after == IF ringing THEN before ELSE "open"
         canBeReady == ringing /\ before = "open"
     IN \E isReady \in (IF canBeReady THEN BOOLEAN ELSE {FALSE}) :
          /\ mic' = [mic EXCEPT ![m].pc = IF isReady THEN "post" ELSE "top", ![m].check = after, ![m].isStale = FALSE]
          /\ sharedCheck' = IF Fixed THEN sharedCheck ELSE after
  /\ UNCHANGED <<mainPc, resumed, screen, band, stream, session, ringing, quietSince, unheard, badRestart, unheardSaved>>

\* A cancelled reading never reaches the main thread.
DropReady(m) ==
  /\ mic[m].pc = "post" /\ mic[m].cancelled
  /\ mic' = [mic EXCEPT ![m] = Off]
  /\ UNCHANGED <<mainPc, resumed, screen, band, stream, session, sharedCheck, ringing, quietSince, unheard, badRestart, unheardSaved>>

-----------------------------------------------------------------------------
(* Band thread *)
StreamBreaks ==
  /\ stream = "ok" /\ stream' = "broken"
  /\ UNCHANGED <<mainPc, resumed, screen, band, session, sharedCheck, mic, ringing, quietSince, unheard, badRestart, unheardSaved>>

\* The old code went on composing and scoring turns that were never played.
TurnNobodyHears ==
  /\ ~Fixed /\ band = "playing" /\ stream = "broken"
  /\ unheard' = TRUE /\ band' \in {"playing", "ended"}
  /\ UNCHANGED <<mainPc, resumed, screen, stream, session, sharedCheck, mic, ringing, quietSince, badRestart, unheardSaved>>

GiveUp ==
  /\ Fixed /\ band = "playing" /\ stream = "broken" /\ band' = "failed"
  /\ UNCHANGED <<mainPc, resumed, screen, stream, session, sharedCheck, mic, ringing, quietSince, unheard, badRestart, unheardSaved>>

LastChord ==
  /\ band = "playing" /\ stream = "ok" /\ band' = "ended"
  /\ \A m \in Mics : mic[m].pc \in {"off", "top"}
  /\ UNCHANGED <<mainPc, resumed, screen, stream, session, sharedCheck, mic, ringing, quietSince, unheard, badRestart, unheardSaved>>

-----------------------------------------------------------------------------
MicStep(m) == Look(m) \/ Feed(m) \/ HandleReady(m) \/ DropReady(m)
Next ==
  \/ StringPlucked \/ StringStops
  \/ TapStart \/ Answer \/ Loaded \/ FinishSet \/ Stopped \/ Leave
  \/ StreamBreaks \/ TurnNobodyHears \/ GiveUp \/ LastChord
  \/ \E m \in Mics : ComeBack(m) \/ MicStep(m)

Spec == Init /\ [][Next]_vars
        /\ WF_vars(Loaded) /\ WF_vars(FinishSet) /\ WF_vars(Stopped)
        /\ WF_vars(GiveUp) /\ WF_vars(TurnNobodyHears)
        /\ \A m \in Mics : WF_vars(MicStep(m))

(* What must always hold *)
NoRingingStringStartsASet == ~badRestart
\* Only the answer leaves the question, so no set starts at a level nobody chose.
NothingListensBeforeTheAnswer == screen = "ask" => \A m \in Mics : mic[m].pc = "off"
OnlyHeardTurnsCount == ~unheardSaved
\* Two readings never work on the same tune-up check at once.
NoSharedCheck == Fixed \/ ~(\A m \in Mics : mic[m].pc = "feed")

\* A set is only seen while a band is there to play it.
NoSetWithoutABand == session => band # "none"
\* Never stuck on the playing screen without a band.
NoFrozenScreen == (screen = "play" /\ mainPc = "idle") => band # "none"
AtMostOneLiveMicrophone == ~(\A m \in Mics : mic[m].pc # "off" /\ ~mic[m].cancelled)

(* What must eventually happen *)
ABrokenSpeakerEndsTheSet == (band = "playing" /\ stream = "broken") ~> (band # "playing")
OldMicrophonesStop == \A m \in Mics : mic[m].cancelled ~> (mic[m].pc = "off")
=============================================================================
