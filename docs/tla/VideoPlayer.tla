---------------------------- MODULE VideoPlayer -----------------------------
(* A YouTube player loading in a web page, whose messages wait their turn   *)
(* on the main thread.                                                      *)
(* PageSays: PlayerEvents.onReady, onLoadFailed   Hear: what they post      *)
(* Timeout: loadTimeout   Retry: load   Leave: release                      *)
(* All in YouTubePlayAlongPlayer                                            *)
EXTENDS Naturals
CONSTANTS Loads, Bug       \* Loads: 1..n   Bug: "none", or a mistake to put back
VARIABLES load,            \* number of the current load
          loaded,          \* loads whose player is really there
          messages,        \* messages posted and not handled: <<load, what>>
          timer,           \* the time limit is running
          status,          \* what the screen says: "loading", "failed", "ready"
          polling,         \* the player is asked its position again and again
          left             \* the player left the screen
vars == <<load, loaded, messages, timer, status, polling, left>>

TypeOK == /\ load \in Loads /\ loaded \subseteq Loads
          /\ messages \subseteq (Loads \X {"ready", "failed"})
          /\ timer \in BOOLEAN /\ status \in {"loading", "failed", "ready"}
          /\ polling \in BOOLEAN /\ left \in BOOLEAN

Init == /\ load = 1 /\ loaded = {} /\ messages = {} /\ timer = TRUE
        /\ status = "loading" /\ polling = FALSE /\ left = FALSE

PageSays(what) ==
    /\ ~left /\ load \notin loaded
    /\ messages' = messages \cup {<<load, what>>}
    /\ loaded' = IF what = "ready" THEN loaded \cup {load} ELSE loaded
    /\ UNCHANGED <<load, timer, status, polling, left>>

Hear(m) ==
    /\ m \in messages /\ messages' = messages \ {m}
    /\ IF (m[1] = load \/ Bug = "hearsOldLoads") /\ (~left \/ Bug = "hearsAfterLeaving")
          THEN /\ timer' = FALSE /\ status' = m[2]
               /\ polling' = (polling \/ m[2] = "ready")
          ELSE UNCHANGED <<timer, status, polling>>
    /\ UNCHANGED <<load, loaded, left>>

Timeout == /\ timer /\ Bug # "noTimeLimit"
           /\ timer' = FALSE /\ status' = "failed"
           /\ UNCHANGED <<load, loaded, messages, polling, left>>

Retry == /\ ~left /\ status = "failed" /\ load + 1 \in Loads
         /\ load' = load + 1 /\ timer' = TRUE /\ status' = "loading" /\ polling' = FALSE
         /\ UNCHANGED <<loaded, messages, left>>

Leave == /\ ~left /\ left' = TRUE /\ timer' = FALSE /\ polling' = FALSE
         /\ UNCHANGED <<load, loaded, messages, status>>

Next == \/ Timeout \/ Retry \/ Leave
        \/ \E what \in {"ready", "failed"} : PageSays(what)
        \/ \E m \in messages : Hear(m)
Spec == /\ Init /\ [][Next]_vars /\ WF_vars(Timeout)
        /\ WF_vars(\E m \in messages : Hear(m))

ReadyMeansThereIsAPlayer == status = "ready" => load \in loaded
NothingPollsAfterLeaving == left => ~polling
LoadingEnds == status = "loading" ~> (status # "loading" \/ left)
=============================================================================
