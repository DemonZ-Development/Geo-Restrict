#!/usr/bin/env bash
set -u

REPO="${1:-$(pwd)}"
WORK=/tmp/gr-test
BOTDIR="$WORK/bot"
RESULTS="$WORK/results.txt"
PASS_COUNT=0
FAIL_COUNT=0
SKIP_COUNT=0
SERVER_PID=""
CONSOLE_FD_OPEN=""

mkdir -p "$WORK" "$BOTDIR"
: > "$RESULTS"
pkill -TERM -f 'gr-test/paper-' 2>/dev/null || true
pkill -TERM -f 'gr-test/folia-server' 2>/dev/null || true
pkill -TERM -f 'gr-test/fabric-server' 2>/dev/null || true
pkill -TERM -f 'gr-test/velocity.jar' 2>/dev/null || true
pkill -TERM -f 'gr-test/bungeecord.jar' 2>/dev/null || true
pkill -TERM -f 'gr-test/pumpkin-server' 2>/dev/null || true
pkill -TERM -f 'gr-test/forge/libraries' 2>/dev/null || true
pkill -TERM -f 'gr-test/neoforge/libraries' 2>/dev/null || true
sleep 3
pkill -KILL -f 'gr-test/paper-' 2>/dev/null || true
pkill -KILL -f 'gr-test/folia-server' 2>/dev/null || true
pkill -KILL -f 'gr-test/fabric-server' 2>/dev/null || true
pkill -KILL -f 'gr-test/velocity.jar' 2>/dev/null || true
pkill -KILL -f 'gr-test/bungeecord.jar' 2>/dev/null || true
pkill -KILL -f 'gr-test/pumpkin-server' 2>/dev/null || true
pkill -KILL -f 'gr-test/forge/libraries' 2>/dev/null || true
pkill -KILL -f 'gr-test/neoforge/libraries' 2>/dev/null || true

log() {
  echo "[$(date +%H:%M:%S)] $*"
}

record() {
  echo "$1 $2" | tee -a "$RESULTS"
  case "$1" in
    PASS) PASS_COUNT=$((PASS_COUNT + 1)) ;;
    FAIL) FAIL_COUNT=$((FAIL_COUNT + 1)) ;;
    SKIP) SKIP_COUNT=$((SKIP_COUNT + 1)) ;;
  esac
}

find_jdk() {
  local want="$1"
  local candidate
  for candidate in "/usr/lib/jvm/java-${want}-openjdk-amd64" "/usr/lib/jvm/java-${want}-openjdk" "$HOME/.sdkman/candidates/java/${want}-openjdk" /opt/java-${want}; do
    if [ -x "$candidate/bin/java" ]; then
      echo "$candidate/bin/java"
      return 0
    fi
  done
  for candidate in /usr/local/sdkman/candidates/java/* "$HOME"/.sdkman/candidates/java/*; do
    if [ -x "$candidate/bin/java" ] && "$candidate/bin/java" -version 2>&1 | head -1 | grep -q "\"${want}\\."; then
      echo "$candidate/bin/java"
      return 0
    fi
  done
  ls -d /usr/lib/jvm/*"${want}"* 2>/dev/null | head -1 | sed 's|$|/bin/java|'
}

download_temurin() {
  local want="$1"
  local dest="/tmp/jdk${want}"
  if [ ! -x "$dest/bin/java" ]; then
    echo "Downloading Temurin JDK ${want}" >&2
    curl -fsSL -o "/tmp/jdk${want}.tar.gz" "https://api.adoptium.net/v3/binary/latest/${want}/ga/linux/x64/jdk/hotspot/normal/eclipse" || return 1
    mkdir -p "/tmp/jdk${want}-extract"
    tar -xzf "/tmp/jdk${want}.tar.gz" -C "/tmp/jdk${want}-extract"
    mv "$(ls -d /tmp/jdk${want}-extract/jdk*/ | head -1)" "$dest"
  fi
  echo "$dest/bin/java"
}

JAVA25=$(find_jdk 25)
if [ -z "${JAVA25}" ]; then
  JAVA25=$(download_temurin 25 || true)
fi
JAVA21=$(find_jdk 21)
if [ -z "${JAVA21}" ]; then
  JAVA21=$(download_temurin 21 || true)
fi
log "JAVA25=$JAVA25 JAVA21=$JAVA21"
"$JAVA25" -version 2>&1 | head -1 || true
"$JAVA21" -version 2>&1 | head -1 || true

MVN=$(command -v mvn || true)
if [ -z "$MVN" ]; then
  log "Downloading Maven"
  curl -fsSL -o /tmp/maven.tar.gz "https://archive.apache.org/dist/maven/maven-3/3.9.11/binaries/apache-maven-3.9.11-bin.tar.gz" || exit 1
  tar -xzf /tmp/maven.tar.gz -C /tmp
  MVN=/tmp/apache-maven-3.9.11/bin/mvn
fi
log "MVN=$MVN"

log "Building plugin jar"
if [ ! -f "$REPO/target/georestrict-2.2.0.jar" ]; then
  (cd "$REPO" && "$MVN" -B package -DskipTests) >> "$WORK/build-plugin.log" 2>&1 || { record FAIL build-plugin; tail -30 "$WORK/build-plugin.log"; }
fi
log "Building mod jars"
if [ ! -f "$REPO/mods/fabric/target/georestrict-fabric-2.2.0.jar" ]; then
  (cd "$REPO" && "$MVN" -B -f mods/pom.xml package -DskipTests) >> "$WORK/build-mods.log" 2>&1 || { record FAIL build-mods; tail -30 "$WORK/build-mods.log"; }
fi

log "Installing mineflayer"
cp "$REPO/test/codespace-bot/bot.mjs" "$BOTDIR/bot.mjs"
cp "$REPO/test/codespace-bot/probe.py" "$BOTDIR/probe.py"
if [ ! -d "$BOTDIR/node_modules/mineflayer" ]; then
  (cd "$BOTDIR" && npm init -y >/dev/null 2>&1 && timeout 600 npm install mineflayer@latest --no-audit --no-fund && timeout 300 npm install minecraft-data@latest --no-audit --no-fund) >> "$WORK/npm-mineflayer.log" 2>&1 || log "mineflayer install issue; see $WORK/npm-mineflayer.log"
fi

fill_download() {
  python3 - "$1" "$2" <<'PYEOF'
import json, sys, urllib.request
project, version = sys.argv[1], sys.argv[2]
if version == "latest":
    meta = json.load(urllib.request.urlopen(f"https://fill.papermc.io/v3/projects/{project}/versions"))
    version = meta["versions"][0]["version"]["id"]
builds = json.load(urllib.request.urlopen(f"https://fill.papermc.io/v3/projects/{project}/versions/{version}/builds"))
downloads = builds[0]["downloads"]
key = "server:default" if "server:default" in downloads else list(downloads.keys())[0]
print(downloads[key]["url"])
PYEOF
}

fetch() {
  local url="$1"
  local dest="$2"
  if [ ! -f "$dest" ]; then
    log "Downloading $url"
    curl -fsSL -o "$dest" "$url" || return 1
  fi
}

write_props() {
  local dir="$1"
  local port="$2"
  cat > "$dir/server.properties" <<EOF
online-mode=false
white-list=false
enforce-whitelist=false
server-port=$port
level-name=world
gamemode=survival
difficulty=peaceful
spawn-protection=0
view-distance=4
simulation-distance=4
max-players=5
sync-chunk-writes=false
motd=GeoRestrict codespace test
EOF
  echo "eula=true" > "$dir/eula.txt"
}

start_server() {
  local dir="$1"
  shift
  rm -f "$dir/console.in"
  mkfifo "$dir/console.in"
  (cd "$dir" && exec "$@" < console.in > server.log 2>&1) &
  SERVER_PID=$!
  exec 3<>"$dir/console.in"
  CONSOLE_FD_OPEN=1
  log "Started pid $SERVER_PID in $dir"
}

console_cmd() {
  if [ -n "$CONSOLE_FD_OPEN" ]; then
    echo "$1" >&3
  fi
}

wait_log() {
  local dir="$1"
  local pattern="$2"
  local timeout_s="$3"
  local elapsed=0
  while [ "$elapsed" -lt "$timeout_s" ]; do
    if grep -q "$pattern" "$dir/server.log" 2>/dev/null; then
      return 0
    fi
    if ! kill -0 "$SERVER_PID" 2>/dev/null; then
      return 1
    fi
    sleep 2
    elapsed=$((elapsed + 2))
  done
  return 1
}

stop_server() {
  console_cmd "stop"
  local tries=0
  while [ "$tries" -lt 30 ] && kill -0 "$SERVER_PID" 2>/dev/null; do
    sleep 1
    tries=$((tries + 1))
  done
  kill "$SERVER_PID" 2>/dev/null || true
  wait "$SERVER_PID" 2>/dev/null || true
  pkill -TERM -f 'gr-test/paper-' 2>/dev/null || true
  pkill -TERM -f 'gr-test/folia-server' 2>/dev/null || true
  pkill -TERM -f 'gr-test/fabric-server' 2>/dev/null || true
  pkill -TERM -f 'gr-test/velocity.jar' 2>/dev/null || true
  pkill -TERM -f 'gr-test/bungeecord.jar' 2>/dev/null || true
  pkill -TERM -f 'gr-test/pumpkin-server' 2>/dev/null || true
  pkill -TERM -f 'gr-test/forge/libraries' 2>/dev/null || true
  pkill -TERM -f 'gr-test/neoforge/libraries' 2>/dev/null || true
  sleep 2
  pkill -KILL -f 'gr-test/paper-' 2>/dev/null || true
  pkill -KILL -f 'gr-test/folia-server' 2>/dev/null || true
  pkill -KILL -f 'gr-test/fabric-server' 2>/dev/null || true
  pkill -KILL -f 'gr-test/velocity.jar' 2>/dev/null || true
  pkill -KILL -f 'gr-test/bungeecord.jar' 2>/dev/null || true
  pkill -KILL -f 'gr-test/pumpkin-server' 2>/dev/null || true
  pkill -KILL -f 'gr-test/forge/libraries' 2>/dev/null || true
  pkill -KILL -f 'gr-test/neoforge/libraries' 2>/dev/null || true
  if [ -n "$CONSOLE_FD_OPEN" ]; then
    exec 3>&- 2>/dev/null || true
    CONSOLE_FD_OPEN=""
  fi
  SERVER_PID=""
}

run_bot() {
  local name="$1"
  shift
  local out="$WORK/bot-$name.log"
  log "Bot scenario $name: node bot.mjs $*"
  timeout 180 node "$BOTDIR/bot.mjs" "$@" > "$out" 2>&1
  local code=$?
  cat "$out"
  return $code
}

run_probe() {
  local name="$1"
  shift
  local out="$WORK/probe-$name.log"
  log "Protocol probe $name: python3 probe.py $*"
  timeout 60 python3 "$BOTDIR/probe.py" "$@" > "$out" 2>&1
  local code=$?
  cat "$out"
  return $code
}

check_mod_logs() {
  local name="$1"
  local dir="$2"
  if grep -q "Unsupported Minecraft runtime operation" "$dir/server.log" 2>/dev/null; then
    record FAIL "$name-runtime-errors"
    grep -n "Unsupported Minecraft runtime operation" "$dir/server.log" | head -10 || true
    return 1
  fi
  record PASS "$name-no-runtime-errors"
  if grep -q "discord.com/invite/GYsTt96ypf" "$dir/server.log" 2>/dev/null; then
    record PASS "$name-startup-banner"
  else
    record FAIL "$name-startup-banner"
  fi
  console_cmd "georestrict stats"
  if wait_log "$dir" "GeoRestrict Stats" 20; then
    record PASS "$name-console-stats"
  else
    record FAIL "$name-console-stats"
  fi
}

write_mod_config() {
  local dir="$1"
  mkdir -p "$dir/config/georestrict"
  cat > "$dir/config/georestrict/config.yml" <<'EOF'
configVersion: 7
gatewayUrl: "http://127.0.0.1:1/"
blockOnLookupFailure: true
blockLocalConnections: true
countries: [CN]
updateCheck: false
EOF
}

paper_scenario() {
  local name="$1"
  local version="$2"
  local java="$3"
  local port="$4"
  local extra_config="$5"
  local expect="$6"
  local bot_user="$7"
  local expect_text="${8:-}"
  local command="${9:-}"
  local protocol="${10:-}"
  local dir="$WORK/$name"
  mkdir -p "$dir/plugins/GeoRestrict"
  local jar="$WORK/paper-${version}.jar"
  if ! fetch "$(fill_download paper "$version")" "$jar"; then
    record SKIP "$name-download"
    return
  fi
  cp "$REPO/target/georestrict-2.2.0.jar" "$dir/plugins/"
  if [ "$expect" != "spawn" ]; then
    echo "[]" > "$dir/ops.json"
  fi
  {
    echo "configVersion: 7"
    echo "gatewayUrl: \"http://127.0.0.1:1/\""
    echo "blockOnLookupFailure: true"
    echo "countries: [CN]"
    echo "updateCheck: false"
    if [ -n "$extra_config" ]; then
      echo "$extra_config"
    fi
  } > "$dir/plugins/GeoRestrict/config.yml"
  write_props "$dir" "$port"
  start_server "$dir" "$java" -Xmx1G -jar "$jar" nogui
  if ! wait_log "$dir" "Done (" 420; then
    record FAIL "$name-boot"
    tail -20 "$dir/server.log" || true
    stop_server
    return
  fi
  record PASS "$name-boot"
  if [ "$expect" = "spawn" ]; then
    console_cmd "op $bot_user"
    sleep 2
  fi
  local bot_args=(--host 127.0.0.1 --port "$port" --username "$bot_user" --expect "$expect" --timeout 90000)
  if [ -n "$expect_text" ]; then
    bot_args+=(--expect-text "$expect_text")
  fi
  if [ -n "$command" ]; then
    bot_args+=(--command "$command")
  fi
  if run_bot "$name" "${bot_args[@]}"; then
    record PASS "$name-bot"
  elif grep -Eq "No data available for version|Unsupported protocol version" "$WORK/bot-$name.log" 2>/dev/null; then
    if [ "$expect" = "kick" ] && [ -n "$protocol" ]; then
      if run_probe "$name" --host 127.0.0.1 --port "$port" --protocol "$protocol" --username "$bot_user" --expect-text "$expect_text"; then
        record PASS "$name-probe-kick"
      else
        record FAIL "$name-probe-kick"
      fi
    else
      record SKIP "$name-bot-clientlib"
    fi
  else
    record FAIL "$name-bot"
  fi
  stop_server
}

paper_scenario paper26-spawn 26.4 "$JAVA25" 25565 "" spawn BotPaper "GeoRestrict Stats" "/georestrict stats"
paper_scenario paper26-check 26.4 "$JAVA25" 25566 "" spawn BotCheck "Geo lookup failed" "/georestrict check 8.8.8.8"
paper_scenario paper26-localblock 26.4 "$JAVA25" 25567 "blockLocalConnections: true" kick BotLocal "Local network connections are not allowed" "" 778
paper_scenario paper2641-spawn 26.4.1 "$JAVA25" 25575 "" spawn BotPaper41 "GeoRestrict Stats" "/georestrict stats"
paper_scenario paper2641-localblock 26.4.1 "$JAVA25" 25576 "blockLocalConnections: true" kick BotLocal41 "Local network connections are not allowed" "" 779
paper_scenario paper121-spawn 1.21.11 "$JAVA21" 25568 "" spawn Bot121 "" ""
paper_scenario paper121-check 1.21.11 "$JAVA21" 25573 "" spawn Bot121Check "Geo lookup failed" "/georestrict check 8.8.8.8"
paper_scenario paper121-localblock 1.21.11 "$JAVA21" 25574 "blockLocalConnections: true" kick Bot121Local "Local network connections are not allowed"

log "Scenario folia-latest"
FOLIA_DIR="$WORK/folia"
mkdir -p "$FOLIA_DIR/plugins/GeoRestrict"
if fetch "$(fill_download folia latest)" "$WORK/folia-server.jar"; then
  cp "$REPO/target/georestrict-2.2.0.jar" "$FOLIA_DIR/plugins/"
  cat > "$FOLIA_DIR/plugins/GeoRestrict/config.yml" <<'EOF'
configVersion: 7
gatewayUrl: "http://127.0.0.1:1/"
blockOnLookupFailure: true
countries: [CN]
updateCheck: false
EOF
  write_props "$FOLIA_DIR" 25569
  start_server "$FOLIA_DIR" "$JAVA25" -Xmx1G -jar "$WORK/folia-server.jar" nogui
  if wait_log "$FOLIA_DIR" "Done (" 240 && grep -q "GeoRestrict enabled" "$FOLIA_DIR/server.log"; then
    record PASS folia-boot
    if run_bot folia --host 127.0.0.1 --port 25569 --username BotFolia --expect spawn --timeout 90000; then
      record PASS folia-bot
    elif grep -q "No data available for version" "$WORK/bot-folia.log" 2>/dev/null; then
      record SKIP folia-bot-clientlib
    else
      record FAIL folia-bot
    fi
  else
    record FAIL folia-boot
    tail -20 "$FOLIA_DIR/server.log" || true
  fi
  stop_server
else
  record SKIP folia-download
fi

log "Scenario fabric-26.4"
FABRIC_DIR="$WORK/fabric"
mkdir -p "$FABRIC_DIR/mods"
FABRIC_URL=$(python3 - <<'PYEOF'
import json, urllib.request
loader = json.load(urllib.request.urlopen("https://meta.fabricmc.net/v2/versions/loader"))[0]["version"]
installer = json.load(urllib.request.urlopen("https://meta.fabricmc.net/v2/versions/installer"))[0]["version"]
print(f"https://meta.fabricmc.net/v2/versions/loader/26.4/{loader}/{installer}/server/jar")
PYEOF
)
if [ -n "$FABRIC_URL" ] && fetch "$FABRIC_URL" "$WORK/fabric-server.jar"; then
  cp "$REPO/mods/fabric/target/georestrict-fabric-2.2.0.jar" "$FABRIC_DIR/mods/"
  write_mod_config "$FABRIC_DIR"
  echo "[]" > "$FABRIC_DIR/ops.json"
  write_props "$FABRIC_DIR" 25570
  start_server "$FABRIC_DIR" "$JAVA25" -Xmx1G -jar "$WORK/fabric-server.jar" nogui
  if wait_log "$FABRIC_DIR" "Done (" 300; then
    record PASS fabric-boot
    sleep 4
    check_mod_logs fabric "$FABRIC_DIR"
    if run_probe fabric --host 127.0.0.1 --port 25570 --protocol 778 --username BotFabric --expect-text "Local network connections are not allowed"; then
      record PASS fabric-probe-kick
    else
      record FAIL fabric-probe-kick
    fi
  else
    record FAIL fabric-boot
    tail -20 "$FABRIC_DIR/server.log" || true
  fi
  stop_server
else
  record SKIP fabric-download
fi

forge_like() {
  local kind="$1"
  local port="$2"
  local bot_user="$3"
  local protocol="$4"
  local dir="$WORK/$kind"
  mkdir -p "$dir/mods"
  local latest=""
  if [ "$kind" = "forge" ]; then
    latest=$(curl -fsSL -m 120 "https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml" | grep -o '<version>26\.4-[^<]*</version>' | tail -1 | sed 's/<[^>]*>//g')
  else
    latest=$(curl -fsSL -m 120 "https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml" | grep -o '<version>26\.4[^<]*</version>' | tail -1 | sed 's/<[^>]*>//g')
  fi
  if [ -z "$latest" ]; then
    record SKIP "$kind-metadata"
    return
  fi
  local group_path="net/minecraftforge/forge"
  local host="https://maven.minecraftforge.net"
  if [ "$kind" = "neoforge" ]; then
    group_path="net/neoforged/neoforge"
    host="https://maven.neoforged.net/releases"
  fi
  local installer="$WORK/${kind}-${latest}-installer.jar"
  if ! fetch "$host/$group_path/$latest/${kind}-${latest}-installer.jar" "$installer"; then
    record SKIP "$kind-download"
    return
  fi
  write_props "$dir" "$port"
  write_mod_config "$dir"
  echo "[]" > "$dir/ops.json"
  if ! timeout 900 "$JAVA25" -jar "$installer" --installServer "$dir" > "$WORK/${kind}-install.log" 2>&1; then
    record FAIL "$kind-install"
    tail -20 "$WORK/${kind}-install.log" || true
    return
  fi
  cp "$REPO/mods/${kind}/target/georestrict-${kind}-2.2.0.jar" "$dir/mods/"
  local args_file
  args_file=$(find "$dir/libraries" -name unix_args.txt | head -1)
  if [ -z "$args_file" ]; then
    record FAIL "$kind-args"
    return
  fi
  start_server "$dir" "$JAVA25" -Xmx1G "@$args_file" nogui
  if wait_log "$dir" "Done (" 300; then
    record PASS "$kind-boot"
    sleep 4
    check_mod_logs "$kind" "$dir"
    if run_probe "$kind" --host 127.0.0.1 --port "$port" --protocol "$protocol" --username "$bot_user" --expect-text "Local network connections are not allowed"; then
      record PASS "$kind-probe-kick"
    else
      record FAIL "$kind-probe-kick"
    fi
  else
    record FAIL "$kind-boot"
    tail -20 "$dir/server.log" || true
  fi
  stop_server
}

log "Scenario forge-26.4"
forge_like forge 25571 BotForge 778
log "Scenario neoforge-26.4"
forge_like neoforge 25572 BotNeo 779

log "Scenario velocity-startup"
VEL_DIR="$WORK/velocity"
mkdir -p "$VEL_DIR/plugins"
if fetch "$(fill_download velocity latest)" "$WORK/velocity.jar"; then
  cp "$REPO/target/georestrict-2.2.0.jar" "$VEL_DIR/plugins/"
  echo "codespace-test-secret" > "$VEL_DIR/forwarding-secret.txt"
  start_server "$VEL_DIR" "$JAVA25" -Xmx1G -jar "$WORK/velocity.jar"
  if wait_log "$VEL_DIR" "GeoRestrict enabled" 180 && grep -q "discord.com/invite/GYsTt96ypf" "$VEL_DIR/server.log"; then
    record PASS velocity-startup
  else
    record FAIL velocity-startup
    tail -20 "$VEL_DIR/server.log" || true
  fi
  console_cmd "end"
  sleep 5
  kill "$SERVER_PID" 2>/dev/null || true
  wait "$SERVER_PID" 2>/dev/null || true
  exec 3>&- 2>/dev/null || true
  CONSOLE_FD_OPEN=""
  SERVER_PID=""
else
  record SKIP velocity-download
fi

log "Scenario bungee-startup"
BUNGEE_DIR="$WORK/bungee"
mkdir -p "$BUNGEE_DIR/plugins"
if fetch "https://hub.spigotmc.org/jenkins/job/BungeeCord/lastSuccessfulBuild/artifact/bootstrap/target/BungeeCord.jar" "$WORK/bungeecord.jar"; then
  cp "$REPO/target/georestrict-2.2.0.jar" "$BUNGEE_DIR/plugins/"
  start_server "$BUNGEE_DIR" "$JAVA21" -Xmx768M -jar "$WORK/bungeecord.jar"
  if wait_log "$BUNGEE_DIR" "GeoRestrict enabled" 180 && grep -q "discord.com/invite/GYsTt96ypf" "$BUNGEE_DIR/server.log"; then
    record PASS bungee-startup
  else
    record FAIL bungee-startup
    tail -20 "$BUNGEE_DIR/server.log" || true
  fi
  console_cmd "end"
  sleep 5
  kill "$SERVER_PID" 2>/dev/null || true
  wait "$SERVER_PID" 2>/dev/null || true
  exec 3>&- 2>/dev/null || true
  CONSOLE_FD_OPEN=""
  SERVER_PID=""
else
  record SKIP bungee-download
fi

log "Scenario pumpkin-26.4"
PUMPKIN_URL="https://github.com/Pumpkin-MC/Pumpkin/releases/download/0.3.0%2B26.4-26.70/pumpkin-X64-Linux"
PUMPKIN_DIR="$WORK/pumpkin"
WASM_SRC="$REPO/adapters/pumpkin/target/wasm32-wasip3/release/georestrict_pumpkin.wasm"
if command -v cargo >/dev/null 2>&1 && [ ! -f "$WASM_SRC" ]; then
  log "Building pumpkin wasm"
  rustup target add wasm32-wasip3 >> "$WORK/pumpkin-build.log" 2>&1 || true
  CARGO_CMD="cargo"
  if rustup toolchain list 2>/dev/null | grep -q nightly; then
    CARGO_CMD="cargo +nightly"
    rustup target add wasm32-wasip3 --toolchain nightly >> "$WORK/pumpkin-build.log" 2>&1 || true
  fi
  rm -f "$WASM_SRC"
  (cd "$REPO/adapters/pumpkin" && timeout 1200 $CARGO_CMD build --locked --release --target wasm32-wasip3) >> "$WORK/pumpkin-build.log" 2>&1 || true
fi
if fetch "$PUMPKIN_URL" "$WORK/pumpkin-server" && [ -f "$WASM_SRC" ]; then
  chmod +x "$WORK/pumpkin-server"
  mkdir -p "$PUMPKIN_DIR/plugins"
  cp "$WASM_SRC" "$PUMPKIN_DIR/plugins/georestrict_pumpkin.wasm"
  (cd "$PUMPKIN_DIR" && timeout 30 "$WORK/pumpkin-server" > first-boot.log 2>&1 < /dev/null) || true
  python3 - "$PUMPKIN_DIR" <<'PYEOF'
import pathlib, re, sys
root = pathlib.Path(sys.argv[1])
toml_path = root / "pumpkin.toml"
if not toml_path.exists():
    matches = list(root.rglob("pumpkin.toml"))
    toml_path = matches[0] if matches else toml_path
text = toml_path.read_text(encoding="utf-8") if toml_path.exists() else ""
text = re.sub(r"online_mode\s*=\s*true", "online_mode = false", text)
text = re.sub(r"encryption\s*=\s*true", "encryption = false", text)
text = re.sub(r"ask_permission_confirmation\s*=\s*true", "ask_permission_confirmation = false", text)
override = '\n[plugins.overrides."georestrict"]\nallowed_permissions = ["fs.read.data", "fs.write.data", "http.outbound"]\n'
if '[plugins.overrides."georestrict"]' not in text:
    if "[plugins.overrides]\n" in text:
        text = text.replace("[plugins.overrides]\n", override.lstrip("\n"), 1)
    else:
        text = text.rstrip() + "\n" + override
toml_path.write_text(text, encoding="utf-8")
PYEOF
  mkdir -p "$PUMPKIN_DIR/plugins/data/georestrict"
  cat > "$PUMPKIN_DIR/plugins/data/georestrict/config.yml" <<'EOF'
configVersion: 7
gatewayUrl: "http://127.0.0.1:1/"
blockOnLookupFailure: true
blockLocalConnections: true
countries: [CN]
updateCheck: false
discord:
  webhook: "http://127.0.0.1:18089/webhook"
  logAllowed: false
  logDenied: true
EOF
  rm -f "$WORK/pumpkin-webhook.json"
  python3 - "$WORK/pumpkin-webhook.json" > "$WORK/pumpkin-webhook.log" 2>&1 <<'PYEOF' &
import http.server, sys
out = sys.argv[1]
class Handler(http.server.BaseHTTPRequestHandler):
    def do_POST(self):
        te = self.headers.get("Transfer-Encoding", "")
        if "chunked" in te.lower():
            chunks = []
            while True:
                line = self.rfile.readline().strip()
                if not line:
                    break
                size = int(line, 16)
                if size == 0:
                    break
                chunks.append(self.rfile.read(size))
                self.rfile.readline()
            body = b"".join(chunks)
        else:
            length = int(self.headers.get("Content-Length", "0"))
            body = self.rfile.read(length)
        with open(out, "wb") as handle:
            handle.write(body)
        self.send_response(204)
        self.end_headers()
    def log_message(self, fmt, *args):
        pass
server = http.server.HTTPServer(("127.0.0.1", 18089), Handler)
server.handle_request()
PYEOF
  WEBHOOK_PID=$!
  (cd "$PUMPKIN_DIR" && exec "$WORK/pumpkin-server" > server.log 2>&1 < /dev/null) &
  SERVER_PID=$!
  BOOT_OK=""
  for _ in $(seq 1 60); do
    if grep -q "GeoRestrict native admission enabled" "$PUMPKIN_DIR/server.log" 2>/dev/null; then
      BOOT_OK=1
      break
    fi
    sleep 2
  done
  if [ -n "$BOOT_OK" ]; then
    record PASS pumpkin-boot
    if run_probe pumpkin --host 127.0.0.1 --port 25565 --protocol 778 --username BotPumpkin --expect-text "Local network connections are not allowed"; then
      record PASS pumpkin-probe-kick
    else
      record FAIL pumpkin-probe-kick
    fi
    sleep 3
    if [ -s "$WORK/pumpkin-webhook.json" ] && grep -q '"embeds"' "$WORK/pumpkin-webhook.json"; then
      record PASS pumpkin-webhook
    else
      record FAIL pumpkin-webhook
      cat "$PUMPKIN_DIR/server.log" | tail -25 || true
    fi
  else
    record FAIL pumpkin-boot
    tail -20 "$PUMPKIN_DIR/server.log" || true
  fi
  kill "$WEBHOOK_PID" 2>/dev/null || true
  wait "$WEBHOOK_PID" 2>/dev/null || true
  kill "$SERVER_PID" 2>/dev/null || true
  wait "$SERVER_PID" 2>/dev/null || true
  SERVER_PID=""
else
  record SKIP pumpkin-unavailable
fi

echo "SUMMARY pass=$PASS_COUNT fail=$FAIL_COUNT skip=$SKIP_COUNT results=$RESULTS" | tee -a "$RESULTS"
cat "$RESULTS"
[ "$FAIL_COUNT" -eq 0 ]
