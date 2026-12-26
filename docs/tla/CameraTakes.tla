---------------------------- MODULE CameraTakes -----------------------------
(* The recorder screen, the camera and the video takes it writes.           *)
(* TurnOn, Flip, Bind: CameraXVideoRecorder.startPreview and its listener   *)
(* TurnOff: CameraXVideoRecorder.release                                    *)
(* Record, Stop: RecorderActivity.startRecording, stopRecording             *)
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
          saysRecording    \* the screen says it is recording
vars == <<on, bound, ready, pending, take, active, saysRecording>>

TypeOK == /\ on \in BOOLEAN /\ bound \in BOOLEAN /\ ready \in BOOLEAN
          /\ pending \in 0..2
          /\ take \in [Takes -> {"none", "recording", "stopping"}]
          /\ active \in Takes \cup {0}
          /\ saysRecording \in BOOLEAN

Init == /\ on = FALSE /\ bound = FALSE /\ ready = FALSE /\ pending = 0
        /\ take = [t \in Takes |-> "none"] /\ active = 0 /\ saysRecording = FALSE

End(t) == IF t # 0 /\ take[t] = "recording" THEN [take EXCEPT ![t] = "stopping"] ELSE take

AskForPreview == /\ pending < 2
                 /\ pending' = pending + 1
                 /\ ready' = (ready /\ Bug = "staysReadyWhileChanging")

TurnOn == /\ ~on /\ ~saysRecording
          /\ AskForPreview /\ on' = TRUE
          /\ UNCHANGED <<bound, take, active, saysRecording>>

Flip == /\ on /\ (~saysRecording \/ Bug = "flipsWhileRecording")
        /\ AskForPreview
        /\ UNCHANGED <<on, bound, take, active, saysRecording>>

(* Answers come in order, so only the last one answers the newest request.  *)
Bind == /\ pending > 0
        /\ pending' = pending - 1
        /\ IF (on /\ pending = 1) \/ Bug = "bindsEveryAnswer"
              THEN /\ bound' = TRUE /\ ready' = TRUE
                   /\ take' = [t \in Takes |-> IF take[t] = "recording" THEN "stopping" ELSE take[t]]
              ELSE UNCHANGED <<bound, ready, take>>
        /\ UNCHANGED <<on, active, saysRecording>>

TurnOff == /\ on /\ ~saysRecording
           /\ on' = FALSE /\ bound' = FALSE /\ ready' = FALSE
           /\ take' = End(active) /\ active' = 0
           /\ UNCHANGED <<pending, saysRecording>>

Record(t) == /\ on /\ ready /\ ~saysRecording /\ take[t] = "none"
             /\ take' = [take EXCEPT ![t] = "recording"]
             /\ active' = t /\ saysRecording' = TRUE
             /\ UNCHANGED <<on, bound, ready, pending>>

Stop == /\ saysRecording
        /\ saysRecording' = FALSE /\ take' = End(active)
        /\ UNCHANGED <<on, bound, ready, pending, active>>

EndsByItself(t) == /\ take[t] = "recording" /\ take' = End(t)
                   /\ UNCHANGED <<on, bound, ready, pending, active, saysRecording>>

Finalize(t) == /\ take[t] = "stopping"
               /\ take' = [take EXCEPT ![t] = "none"]
               /\ active' = IF active = t \/ Bug = "anyEndClearsTheNewest" THEN 0 ELSE active
               /\ saysRecording' = (saysRecording /\ (active # t \/ Bug = "screenIgnoresTheEnd"))
               /\ UNCHANGED <<on, bound, ready, pending>>

Next == \/ TurnOn \/ Flip \/ Bind \/ TurnOff \/ Stop
        \/ \E t \in Takes : Record(t) \/ EndsByItself(t) \/ Finalize(t)
Spec == /\ Init /\ [][Next]_vars
        /\ WF_vars(Bind) /\ \A t \in Takes : WF_vars(Finalize(t))

TheCameraIsOffWhenTheScreenSaysSo == ~on => ~bound
EveryTakeCanBeStopped == \A t \in Takes : take[t] = "recording" => saysRecording /\ active = t
NothingCutsATakeShort == saysRecording => pending = 0
TheScreenNoticesTheEnd ==
    (saysRecording /\ \A t \in Takes : take[t] # "recording") ~>
    (~saysRecording \/ \E t \in Takes : take[t] = "recording")
=============================================================================
