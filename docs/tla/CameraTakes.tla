---------------------------- MODULE CameraTakes -----------------------------
(* The recorder screen, its sound takes, the camera and its video takes.     *)
(* TurnOn, Flip, Bind: CameraXVideoRecorder.startPreview and its listener   *)
(* TurnOff: CameraXVideoRecorder.release                                    *)
(* Record, RecordSound, Stop: RecorderActivity.startRecording, stopRecording *)
(* Finalize: CameraXVideoRecorder.startRecording's listener,                *)
(*           RecorderActivity.onVideoTakeFinished                           *)
(* EndsByItself: Android ends a take, for example when storage is full      *)
EXTENDS Naturals
CONSTANTS Takes, Bug       \* Bug: "none", or the name of a mistake to put back
VARIABLES on,              \* the screen shows the camera as on
          bound,           \* the camera is really on
          ready,           \* there is a camera to record from
          pending,         \* previews asked for and not answered yet
          take,            \* take[t]: "none", "recording", "stopping"
          active,          \* the take Stop would end, 0 for none
          sound,           \* a take without the camera is being recorded
          saysRecording    \* the screen says it is recording
vars == <<on, bound, ready, pending, take, active, sound, saysRecording>>

TypeOK == /\ on \in BOOLEAN /\ bound \in BOOLEAN /\ ready \in BOOLEAN
          /\ pending \in 0..2
          /\ take \in [Takes -> {"none", "recording", "stopping"}]
          /\ active \in Takes \cup {0}
          /\ sound \in BOOLEAN /\ saysRecording \in BOOLEAN

Init == /\ on = FALSE /\ bound = FALSE /\ ready = FALSE /\ pending = 0
        /\ take = [t \in Takes |-> "none"] /\ active = 0 /\ sound = FALSE /\ saysRecording = FALSE

End(t) == IF t # 0 /\ take[t] = "recording" THEN [take EXCEPT ![t] = "stopping"] ELSE take

AskForPreview == /\ pending < 2
                 /\ pending' = pending + 1
                 /\ ready' = (ready /\ Bug = "staysReadyWhileChanging")

TurnOn == /\ ~on /\ ~saysRecording
          /\ AskForPreview /\ on' = TRUE
          /\ UNCHANGED <<bound, take, active, sound, saysRecording>>

Flip == /\ on /\ (~saysRecording \/ Bug = "flipsWhileRecording")
        /\ AskForPreview
        /\ UNCHANGED <<on, bound, take, active, sound, saysRecording>>

(* Answers come in order, so only the last one answers the newest request.  *)
Bind == /\ pending > 0
        /\ pending' = pending - 1
        /\ IF (on /\ pending = 1) \/ Bug = "bindsEveryAnswer"
              THEN /\ bound' = TRUE /\ ready' = TRUE
                   /\ take' = [t \in Takes |-> IF take[t] = "recording" THEN "stopping" ELSE take[t]]
              ELSE UNCHANGED <<bound, ready, take>>
        /\ UNCHANGED <<on, active, sound, saysRecording>>

TurnOff == /\ on /\ ~saysRecording
           /\ on' = FALSE /\ bound' = FALSE /\ ready' = FALSE
           /\ take' = End(active) /\ active' = 0
           /\ UNCHANGED <<pending, sound, saysRecording>>

Record(t) == /\ on /\ ready /\ ~saysRecording /\ take[t] = "none"
             /\ take' = [take EXCEPT ![t] = "recording"]
             /\ active' = t /\ saysRecording' = TRUE
             /\ UNCHANGED <<on, bound, ready, pending, sound>>

RecordSound == /\ ~on /\ ~saysRecording
               /\ sound' = TRUE /\ saysRecording' = TRUE
               /\ UNCHANGED <<on, bound, ready, pending, take, active>>

Stop == /\ saysRecording
        /\ saysRecording' = FALSE /\ sound' = FALSE
        /\ take' = IF sound THEN take ELSE End(active)
        /\ UNCHANGED <<on, bound, ready, pending, active>>

EndsByItself(t) == /\ take[t] = "recording" /\ take' = End(t)
                   /\ UNCHANGED <<on, bound, ready, pending, active, sound, saysRecording>>

Finalize(t) == /\ take[t] = "stopping"
               /\ take' = [take EXCEPT ![t] = "none"]
               /\ active' = IF active = t \/ Bug = "anyEndClearsTheNewest" THEN 0 ELSE active
               /\ saysRecording' = CASE Bug = "screenIgnoresTheEnd" -> saysRecording
                                     [] Bug = "anyEndStopsTheScreen" -> saysRecording /\ active \notin {0, t}
                                     [] OTHER -> saysRecording /\ active # t
               /\ UNCHANGED <<on, bound, ready, pending, sound>>

Next == \/ TurnOn \/ Flip \/ Bind \/ TurnOff \/ RecordSound \/ Stop
        \/ \E t \in Takes : Record(t) \/ EndsByItself(t) \/ Finalize(t)
Spec == /\ Init /\ [][Next]_vars
        /\ WF_vars(Bind) /\ \A t \in Takes : WF_vars(Finalize(t))

TheCameraIsOffWhenTheScreenSaysSo == ~on => ~bound
EveryTakeCanBeStopped == \A t \in Takes : take[t] = "recording" => saysRecording /\ active = t
ASoundTakeIsShown == sound => saysRecording
NothingCutsATakeShort == saysRecording /\ ~sound => pending = 0
TheScreenNoticesTheEnd ==
    (saysRecording /\ ~sound /\ \A t \in Takes : take[t] # "recording") ~>
    (~saysRecording \/ \E t \in Takes : take[t] = "recording")
=============================================================================
