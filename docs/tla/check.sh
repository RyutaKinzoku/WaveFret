#!/bin/sh
# Checks every hand-over model as the app is now, then once more with each
# known mistake put back, which must break the property named beside it.
# Usage: docs/tla/check.sh [path to tla2tools.jar]    Exits 1 if any fails, 2 if it cannot run.
# Without a path it looks in ~/.local/share/tlaplus.

# Checks one line of the list below: model, mistake, property it must break
# ("-" when the model is as the app is and everything must hold).
check_one() {
  jar=$1 model=$2 bug=$3 property=$4
  work=$(mktemp -d)
  trap 'rm -rf "$work"' EXIT
  cp "$model.tla" "$work"
  sed "s/Bug = \"none\"/Bug = \"$bug\"/" "$model.cfg" > "$work/run.cfg"
  [ "$bug" = "notFixed" ] && sed -i "s/Fixed = TRUE/Fixed = FALSE/" "$work/run.cfg"
  if [ "$property" != "-" ]; then
    kind=PROPERTY
    grep -q "^INVARIANTS.* $property" "$model.cfg" && kind=INVARIANT
    sed -i "/^INVARIANTS\|^PROPERTIES/d" "$work/run.cfg"
    echo "$kind $property" >> "$work/run.cfg"
  fi
  output=$(cd "$work" && java -XX:+UseSerialGC -Xmx512m -cp "$jar" tlc2.TLC -workers 1 -coverage 1 \
    -metadir "$work/states" -config run.cfg "$model" 2>&1)
  if [ "$property" = "-" ]; then
    # TurnNobodyHears is a mistake of JamThreads, so it never happens in the app as it is
    states=$(echo "$output" | sed -n 's/.* \([0-9,]*\) distinct states found, 0 .*/\1/p' | tail -1)
    unused=$(echo "$output" | awk '/^The coverage statistics/ {last=""} /^<[A-Z].*>: .*:0$/ && !/^<TurnNobodyHears / {last=last" "$1} END {print last}')
    if echo "$output" | grep -q "No error has been found" && [ -z "$unused" ]; then
      echo "ok    $model: all hold, $states states"; return 0
    fi
    echo "FAIL  $model:$unused $(echo "$output" | grep -m1 Error)"; return 1
  fi
  # An error while evaluating the model also stops TLC, but breaks no property.
  if echo "$output" | grep -q "$property .*violated"; then
    echo "ok    $model: $bug breaks $property"; return 0
  fi
  echo "FAIL  $model: $bug does not break $property"; return 1
}

if [ "$1" = "--one" ]; then
  shift; check_one "$@"; exit
fi
jar=$(realpath "${1:-$HOME/.local/share/tlaplus/tla2tools.jar}")
[ -f "$jar" ] || { echo "No tla2tools.jar at $jar; docs/tla/README.md says where to get it"; exit 2; }
command -v java > /dev/null || PATH="$PATH:/opt/android-studio/jbr/bin"
command -v java > /dev/null || { echo "No java found; Android Studio has one in its jbr/bin folder"; exit 2; }
cd "$(dirname "$0")" || exit 2
xargs -P 4 -L 1 ./check.sh --one "$jar" <<'RUNS'

MicrophoneHandover none -
MicrophoneHandover waitsOnlyForTheLast AtMostOneMicrophone
MicrophoneHandover waitsForNobody AtMostOneMicrophone
MicrophoneHandover neverCloses CancelledListenersStop
MicrophoneHandover neverCloses AListenerGetsItsTurn
CameraTakes none -
CameraTakes bindsEveryAnswer TheCameraIsOffWhenTheScreenSaysSo
CameraTakes anyEndClearsTheNewest EveryTakeCanBeStopped
CameraTakes flipsWhileRecording NothingCutsATakeShort
CameraTakes staysReadyWhileChanging NothingCutsATakeShort
CameraTakes anyEndStopsTheScreen ASoundTakeIsShown
CameraTakes screenIgnoresTheEnd TheScreenNoticesTheEnd
ListenStart none -
ListenStart startsTwice StopReachesEveryListener
ListenStart waitOutlivesTheScreen NothingListensAfterLeaving
ListenStart neverCloses StoppedListenersClose
VideoPlayer none -
VideoPlayer hearsOldLoads ReadyMeansThereIsAPlayer
VideoPlayer hearsAfterLeaving NothingPollsAfterLeaving
VideoPlayer noTimeLimit LoadingEnds
HearLesson none -
HearLesson cleansUpLate APlayingLessonCanBeStopped
HearLesson cleansUpLate TheLessonIsNotTakenForThePlayer
HearLesson neverEnds TheMicrophoneComesBack
JamThreads none -
JamThreads listensWhileAsking NothingListensBeforeTheAnswer
JamThreads answerTakesTheRinging NoRingingStringStartsASet
JamThreads notFixed NoRingingStringStartsASet
JamThreads notFixed OnlyHeardTurnsCount
JamThreads notFixed NoSharedCheck
RUNS
[ $? -eq 0 ] || exit 1
