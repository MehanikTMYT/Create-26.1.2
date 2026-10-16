# Create 26.1.2 client QA helpers (source me). Xvfb :99, MC window 854x480 at (213,120).
export DISPLAY=:99
QA=/root/home/forks/worktrees/create-26.1.2/work/final-client-qa
REPO=/root/home/forks/worktrees/create-26.1.2
CLOG=${CLOG:-$QA/client.log}
shot() { import -window root "$QA/screenshots/$1.png"; echo "shot $1"; }
chat() { xdotool key t; sleep 0.7; xdotool type --delay 25 "$1"; sleep 0.3; xdotool key Return; sleep ${2:-1}; }
key() { xdotool key "$@"; }
click() { W=$(xdotool search --name "Minecraft" | head -1); [ -n "$W" ] && xdotool windowfocus $W 2>/dev/null; xdotool mousemove $(($1-3)) $(($2-2)); sleep 0.3; xdotool mousemove $1 $2; sleep 0.6; xdotool mousedown ${3:-1}; sleep 0.45; xdotool mouseup ${3:-1}; sleep ${4:-1}; }
waitlog() { # pattern timeout
  for i in $(seq 1 ${2:-120}); do grep -qa "$1" "$CLOG" && return 0; grep -qa "Crash report saved" "$CLOG" && { echo CRASH; return 2; }; sleep 1; done; echo "timeout waiting $1"; return 1; }
startclient() {
  cd $REPO; export JAVA_HOME="$($REPO/scripts/ensure-jdk25.sh)" PATH="$JAVA_HOME/bin:$PATH" GRADLE_USER_HOME=/tmp/create-cloud-gradle-home
  setsid nohup timeout 14400 ./gradlew runClient --no-daemon -Dmaven.repo.local=/tmp/create-cloud-m2 --console=plain > "$CLOG" 2>&1 < /dev/null &
  waitlog "Loaded 58 train hat" 400 && sleep 30
}
stopclient() { pkill -f "clientRunProgram[A]rgs"; sleep 5; }
# title -> Create Test World (new superflat creative world) -> joined
newtestworld() {
  click 470 571 5   # past mod-warning / accessibility screen
  click 536 467 10  # Create Test World
  shot "${1:-world}-create-screen"; click 480 567 1   # Create New World
  waitlog "joined the game" 240; sleep 25
}

# title flow by keyboard: warnings -> title -> world list (first = most recent) -> play
toworld() { # optional: number of Down presses in list
  for i in $(seq 1 30); do grep -qa "Loaded 58 train hat" "$CLOG" && break; sleep 5; done; sleep 40
  key Tab; sleep 0.5; key Down; sleep 0.5; key Return; sleep 5      # warnings screen: Proceed (harmless on title)
  key Tab; sleep 0.5; key Return; sleep 5                            # Singleplayer
  key Tab; sleep 0.5; for i in $(seq 1 ${1:-0}); do key Down; sleep 0.4; done; key Return
  waitlog "joined the game" 240; sleep 20; }
# in-world click at the crosshair: no pointer movement (it would turn the camera)
use() { xdotool mousedown ${1:-3}; sleep 0.08; xdotool mouseup ${1:-3}; sleep ${2:-1}; }
# from a fresh client: wait for the warnings screen, proceed, open the most recent world (or ${1} Downs further)
enter() {
  for i in $(seq 1 60); do grep -qa "Loaded 58 train hat" "$CLOG" && break; sleep 5; done; sleep 45
  key Tab; sleep 0.5; key Tab; sleep 0.5; key Down; sleep 0.5; key Return; sleep 5   # warnings -> Proceed
  key Return; sleep 5                                                                 # title: Singleplayer
  key Tab; sleep 0.5; for i in $(seq 1 ${1:-0}); do key Down; sleep 0.4; done; key Return
  waitlog "joined the game" 240; sleep 25; }
startbg() { cd $REPO; export JAVA_HOME="$($REPO/scripts/ensure-jdk25.sh)" PATH="$JAVA_HOME/bin:$PATH" GRADLE_USER_HOME=/tmp/create-cloud-gradle-home
  setsid nohup timeout 14400 ./gradlew runClient --no-daemon -Dmaven.repo.local=/tmp/create-cloud-m2 --console=plain > "$CLOG" 2>&1 < /dev/null & sleep 3; }
# is the pause menu ("Game Menu") open?
ispause() { mkdir -p /tmp/claude-0; import -window root -crop 110x24+582+196 +repage /tmp/claude-0/qa-pausechk.png 2>/dev/null; local d=$(compare -metric AE -fuzz 8% $QA/scripts/ref-pause.png /tmp/claude-0/qa-pausechk.png null: 2>&1); [ "${d%%.*}" -lt 150 ] 2>/dev/null; }
# close whatever screen is open and make sure we are in game (not paused)
ingame() { key Escape; sleep 1.2; if ispause; then key Escape; sleep 1; fi; }
