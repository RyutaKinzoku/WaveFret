---------------------------- MODULE ListenStart -----------------------------
(* Listening to a song: the screen, the wait for Android's permission to    *)
(* hear the phone, and what listens in the end.                             *)
(* TapStart: ListenActivity.onToggleClicked, beginListening                 *)
(* WaitEnds: ListenActivity.startHearingThePhone after its wait             *)
(* TapStop, Leave: ListenActivity.stopListening, onPause                    *)
EXTENDS Naturals
CONSTANTS Listeners, Bug   \* Bug: "none", or the name of a mistake to put back
VARIABLES inFront,         \* the player is looking at the screen
          waits,           \* waits for the phone's sound that still run
          listener,        \* listener[l]: "off", "live", "closing"
          reachable        \* the listener Stop would end, 0 for none
vars == <<inFront, waits, listener, reachable>>

TypeOK == /\ inFront \in BOOLEAN /\ waits \in 0..2
          /\ listener \in [Listeners -> {"off", "live", "closing"}]
          /\ reachable \in Listeners \cup {0}

Init == /\ inFront = TRUE /\ waits = 0 /\ reachable = 0
        /\ listener = [l \in Listeners |-> "off"]

Begin(l) == IF reachable # 0 /\ Bug # "startsTwice"
               THEN UNCHANGED <<listener, reachable>>
               ELSE listener' = [listener EXCEPT ![l] = "live"] /\ reachable' = l

StopIt == /\ listener' = IF reachable = 0 THEN listener
                         ELSE [listener EXCEPT ![reachable] = "closing"]
          /\ reachable' = 0

TapStart(l) == /\ inFront /\ reachable = 0 /\ listener[l] = "off"
               /\ waits = 0 \/ (Bug = "startsTwice" /\ waits < 2)
               /\ \/ Begin(l) /\ UNCHANGED waits
                  \/ waits' = waits + 1 /\ UNCHANGED <<listener, reachable>>
               /\ UNCHANGED inFront

WaitEnds(l) == /\ waits > 0 /\ listener[l] = "off"
               /\ waits' = waits - 1 /\ Begin(l) /\ UNCHANGED inFront

TapStop == inFront /\ reachable # 0 /\ StopIt /\ UNCHANGED <<inFront, waits>>

Leave == /\ inFront /\ inFront' = FALSE /\ StopIt
         /\ waits' = IF Bug = "waitOutlivesTheScreen" THEN waits ELSE 0

Return == ~inFront /\ inFront' = TRUE /\ UNCHANGED <<waits, listener, reachable>>

Closed(l) == /\ listener[l] = "closing" /\ Bug # "neverCloses"
             /\ listener' = [listener EXCEPT ![l] = "off"]
             /\ UNCHANGED <<inFront, waits, reachable>>

Next == \/ TapStop \/ Leave \/ Return
        \/ \E l \in Listeners : TapStart(l) \/ WaitEnds(l) \/ Closed(l)
Spec == /\ Init /\ [][Next]_vars
        /\ WF_vars(\E l \in Listeners : WaitEnds(l)) /\ \A l \in Listeners : WF_vars(Closed(l))

StopReachesEveryListener == \A l \in Listeners : listener[l] = "live" => reachable = l
NothingListensAfterLeaving == ~inFront => \A l \in Listeners : listener[l] # "live"
StoppedListenersClose == \A l \in Listeners : listener[l] = "closing" ~> listener[l] = "off"
=============================================================================
