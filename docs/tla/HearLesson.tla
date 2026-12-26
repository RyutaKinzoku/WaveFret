----------------------------- MODULE HearLesson -----------------------------
(* "Hear how it sounds": the button, the sound, and the microphone that     *)
(* waits for an open E once the sound is over.                              *)
(* TapHear, TapStop: PracticeActivity.onHearClicked, stopHearing            *)
(* Ends: the end of hearingJob   Unwinds: a cancelled hearingJob ending     *)
(* The same button is in LessonEditorActivity, without the microphone.      *)
EXTENDS Naturals
CONSTANTS Sounds, Bug      \* Bug: "none", or the name of a mistake to put back
VARIABLES sound,           \* sound[s]: "off", "playing", "cancelled"
          current,         \* the sound Stop would end, 0 for none
          button,          \* what the button offers: "hear", "stop"
          listening        \* the microphone waits for an open E
vars == <<sound, current, button, listening>>

TypeOK == /\ sound \in [Sounds -> {"off", "playing", "cancelled"}]
          /\ current \in Sounds \cup {0}
          /\ button \in {"hear", "stop"} /\ listening \in BOOLEAN

Init == /\ sound = [s \in Sounds |-> "off"] /\ current = 0
        /\ button = "hear" /\ listening = TRUE

CleanUp == current' = 0 /\ button' = "hear" /\ listening' = TRUE

TapHear(s) == /\ current = 0 /\ sound[s] = "off"
              /\ sound' = [sound EXCEPT ![s] = "playing"]
              /\ current' = s /\ button' = "stop" /\ listening' = FALSE

TapStop == /\ current # 0
           /\ sound' = [sound EXCEPT ![current] = "cancelled"]
           /\ IF Bug = "cleansUpLate"
                 THEN current' = 0 /\ UNCHANGED <<button, listening>>
                 ELSE CleanUp

Ends(s) == /\ sound[s] = "playing" /\ Bug # "neverEnds"
           /\ sound' = [sound EXCEPT ![s] = "off"] /\ CleanUp

Unwinds(s) == /\ sound[s] = "cancelled"
              /\ sound' = [sound EXCEPT ![s] = "off"]
              /\ IF Bug = "cleansUpLate" THEN CleanUp
                 ELSE UNCHANGED <<current, button, listening>>

Next == TapStop \/ \E s \in Sounds : TapHear(s) \/ Ends(s) \/ Unwinds(s)
Spec == /\ Init /\ [][Next]_vars
        /\ \A s \in Sounds : WF_vars(Ends(s)) /\ WF_vars(Unwinds(s))

APlayingLessonCanBeStopped == \A s \in Sounds : sound[s] = "playing" => current = s /\ button = "stop"
TheLessonIsNotTakenForThePlayer == \A s \in Sounds : sound[s] = "playing" => ~listening
TheMicrophoneComesBack == ~listening ~> listening
=============================================================================
