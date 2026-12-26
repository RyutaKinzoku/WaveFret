------------------------- MODULE MicrophoneHandover -------------------------
(* Screens and parts of a screen take turns with the one microphone.       *)
(* A new listener cancels the one before; a cancelled one still needs a    *)
(* moment to close.                                                         *)
(* Start: PracticeActivity.startRun, listenForPluck                         *)
(* Stop: PracticeActivity.stopPractice, stopListeningForPluck               *)
(* Open, Closing, Closed: AudioRecordPcmSource.audioBufferStream            *)
EXTENDS Naturals, FiniteSets
CONSTANTS Listeners, Bug   \* Bug: "none", or the name of a mistake to put back
VARIABLES pc,              \* pc[l]: "off", "waiting", "open", "closing"
          cancelled,       \* cancelled[l]: told to stop, not stopped yet
          before,          \* before[l]: the listener that was newest when l started
          newest           \* the listener started last, 0 for none
vars == <<pc, cancelled, before, newest>>

TypeOK == /\ pc \in [Listeners -> {"off", "waiting", "open", "closing"}]
          /\ cancelled \in [Listeners -> BOOLEAN]
          /\ before \in [Listeners -> Listeners \cup {0}]
          /\ newest \in Listeners \cup {0}

Init == /\ pc = [l \in Listeners |-> "off"]
        /\ cancelled = [l \in Listeners |-> FALSE]
        /\ before = [l \in Listeners |-> 0]
        /\ newest = 0

CancelAllBut(l) == [m \in Listeners |-> m # l /\ pc[m] # "off"]

Start(l) == /\ pc[l] = "off"
            /\ pc' = [pc EXCEPT ![l] = "waiting"]
            /\ cancelled' = CancelAllBut(l)
            /\ before' = [before EXCEPT ![l] = IF newest = l THEN 0 ELSE newest]
            /\ newest' = l

Stop == /\ \E l \in Listeners : pc[l] # "off" /\ ~cancelled[l]
        /\ cancelled' = CancelAllBut(0)
        /\ UNCHANGED <<pc, before, newest>>

(* Up to 0.32.0 a listener waited only for the one just before it.         *)
MayOpen(l) == CASE Bug = "waitsForNobody" -> TRUE
                [] Bug = "waitsOnlyForTheLast" -> IF before[l] = 0 THEN TRUE ELSE pc[before[l]] = "off"
                [] OTHER -> \A m \in Listeners : pc[m] \notin {"open", "closing"}

Open(l) == /\ pc[l] = "waiting" /\ ~cancelled[l] /\ MayOpen(l)
           /\ pc' = [pc EXCEPT ![l] = "open"]
           /\ UNCHANGED <<cancelled, before, newest>>

GiveUp(l) == /\ pc[l] = "waiting" /\ cancelled[l]
             /\ pc' = [pc EXCEPT ![l] = "off"]
             /\ cancelled' = [cancelled EXCEPT ![l] = FALSE]
             /\ UNCHANGED <<before, newest>>

Closing(l) == /\ pc[l] = "open" /\ cancelled[l]
              /\ Bug # "neverCloses"
              /\ pc' = [pc EXCEPT ![l] = "closing"]
              /\ UNCHANGED <<cancelled, before, newest>>

Closed(l) == /\ pc[l] = "closing"
             /\ pc' = [pc EXCEPT ![l] = "off"]
             /\ cancelled' = [cancelled EXCEPT ![l] = FALSE]
             /\ UNCHANGED <<before, newest>>

Next == Stop \/ \E l \in Listeners : Start(l) \/ Open(l) \/ GiveUp(l) \/ Closing(l) \/ Closed(l)
Spec == /\ Init /\ [][Next]_vars
        /\ \A l \in Listeners : /\ WF_vars(Open(l)) /\ WF_vars(GiveUp(l))
                                /\ WF_vars(Closing(l)) /\ WF_vars(Closed(l))

AtMostOneMicrophone == Cardinality({l \in Listeners : pc[l] \in {"open", "closing"}}) <= 1
CancelledListenersStop == \A l \in Listeners : cancelled[l] ~> pc[l] = "off"
AListenerGetsItsTurn == \A l \in Listeners : pc[l] = "waiting" ~> pc[l] \in {"open", "off"}
=============================================================================
