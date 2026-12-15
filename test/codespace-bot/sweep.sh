#!/usr/bin/env bash
set -u

REPO="${1:-$(pwd)}"
PHASE="${2:-all}"
WORK=/tmp/gr-test/sweep
BOTDIR=/tmp/gr-test/bot
RESULTS=/tmp/gr-test/sweep-results.txt
PASS_COUNT=0
FAIL_COUNT=0
SKIP_COUNT=0
SERVER_PID=""
CONSOLE_FD_OPEN=""
PORT=25600

VERSIONS=(1.20 1.20.1 1.20.2 1.20.3 1.20.4 1.20.5 1.20.6 1.21 1.21.1 1.21.2 1.21.3 1.21.4 1.21.5 1.21.6 1.21.7 1.21.8 1.21.9 1.21.10 1.21.11 26.1 26.1.1 26.1.2 26.2 26.3 26.4)

mkdir -p "$WORK" "$BOTDIR" "$WORK/jars"
touch "$RESULTS"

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

cleanup_servers() {
  pkill -TERM -f '/tmp/gr-test/' 2>/dev/null || true
  sleep 3
  pkill -KILL -f '/tmp/gr-test/' 2>/dev/null || true
  sleep 1
}

find_jdk() {
  local want="$1"
  local candidate
  for candidate in "/usr/lib/jvm/java-${want}-openjdk-amd64" "/usr/lib/jvm/java-${want}-openjdk" "$HOME/.sdkman/candidates/java/${want}-openjdk" /opt/java-${want} "/tmp/jdk${want}"; do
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

ensure_jdk() {
  local want="$1"
  local found
  found=$(find_jdk "$want")
  if [ -z "$found" ]; then
    found=$(download_temurin "$want" || true)
  fi
  echo "$found"
}

cleanup_servers
if [ ! -f "$BOTDIR/bot.mjs" ]; then
  cp "$REPO/test/codespace-bot/bot.mjs" "$BOTDIR/bot.mjs"
fi
if [ ! -d "$BOTDIR/node_modules/mineflayer" ]; then
  log "Installing mineflayer"
  (cd "$BOTDIR" && npm init -y >/dev/null 2>&1 && timeout 600 npm install mineflayer@latest --no-audit --no-fund && timeout 300 npm install minecraft-data@latest --no-audit --no-fund) || log "mineflayer install failed"
fi
JAVA25=$(ensure_jdk 25)
JAVA21=$(ensure_jdk 21)
JAVA17=$(ensure_jdk 17)
log "JAVA25=$JAVA25 JAVA21=$JAVA21 JAVA17=$JAVA17"

java_for() {
  case "$1" in
    1.20|1.20.1|1.20.2|1.20.3|1.20.4) echo "$JAVA17" ;;
    26.*) echo "$JAVA25" ;;
    *) echo "$JAVA21" ;;
  esac
}

fetch() {
  local url="$1"
  local dest="$2"
  if [ ! -f "$dest" ]; then
    log "Downloading $url"
    curl -fsSL --retry 3 --retry-delay 5 -m 900 -o "$dest" "$url" || return 1
  fi
}

fill_download() {
  python3 - "$1" "$2" <<'PYEOF'
import json, sys, urllib.request
project, version = sys.argv[1], sys.argv[2]
req = urllib.request.Request(f"https://fill.papermc.io/v3/projects/{project}/versions/{version}/builds", headers={"User-Agent": "GeoRestrict-sweep"})
builds = json.load(urllib.request.urlopen(req, timeout=30))
downloads = builds[0]["downloads"]
key = "server:default" if "server:default" in downloads else list(downloads.keys())[0]
print(downloads[key]["url"])
PYEOF
}

modrinth_file() {
  python3 - "$1" "${2:-paper}" <<'PYEOF'
import json, sys, urllib.request, urllib.parse
slug = sys.argv[1]
loaders = urllib.parse.quote(json.dumps([sys.argv[2]]))
url = f"https://api.modrinth.com/v2/project/{slug}/version?loaders={loaders}"
req = urllib.request.Request(url, headers={"User-Agent": "GeoRestrict-sweep/2.2.0"})
versions = json.load(urllib.request.urlopen(req, timeout=30))
print(versions[0]["files"][0]["url"])
PYEOF
}

VIA_DIR="$WORK/via"
mkdir -p "$VIA_DIR"
VIAVERSION_JAR="$VIA_DIR/ViaVersion.jar"
VIABACKWARDS_JAR="$VIA_DIR/ViaBackwards.jar"
fetch "$(modrinth_file viaversion)" "$VIAVERSION_JAR" || log "ViaVersion download failed"
fetch "$(modrinth_file viabackwards)" "$VIABACKWARDS_JAR" || log "ViaBackwards download failed"
ls -lh "$VIA_DIR" || true

write_props() {
  local dir="$1"
  cat > "$dir/server.properties" <<EOF
online-mode=false
white-list=false
server-port=$PORT
view-distance=4
simulation-distance=4
sync-chunk-writes=false
EOF
  echo "eula=true" > "$dir/eula.txt"
}

write_plugin_config() {
  local dir="$1"
  local extra="${2:-}"
  mkdir -p "$dir/plugins/GeoRestrict"
  {
    echo "configVersion: 7"
    echo "gatewayUrl: \"http://127.0.0.1:1/\""
    echo "blockOnLookupFailure: true"
    echo "countries: [CN]"
    echo "updateCheck: false"
    if [ -n "$extra" ]; then
      echo "$extra"
    fi
  } > "$dir/plugins/GeoRestrict/config.yml"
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
  while [ "$tries" -lt 20 ] && kill -0 "$SERVER_PID" 2>/dev/null; do
    sleep 1
    tries=$((tries + 1))
  done
  kill "$SERVER_PID" 2>/dev/null || true
  wait "$SERVER_PID" 2>/dev/null || true
  cleanup_servers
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
  timeout 240 node "$BOTDIR/bot.mjs" "$@" > "$out" 2>&1
  local code=$?
  cat "$out"
  return $code
}

is_via_version() {
  case "$1" in
    26.2|26.3|26.4) return 0 ;;
    *) return 1 ;;
  esac
}

bot_spawn() {
  local tag="$1"
  local version="$2"
  local user="$3"
  local logname="$4"
  if is_via_version "$version"; then
    if run_bot "$logname" --host 127.0.0.1 --port "$PORT" --username "$user" --expect spawn --timeout 120000 --version 1.21.11; then
      record PASS "$tag"
      return 0
    fi
  else
    if run_bot "$logname" --host 127.0.0.1 --port "$PORT" --username "$user" --expect spawn --timeout 120000; then
      record PASS "$tag"
      return 0
    fi
  fi
  if grep -q -E "No data available for version|Outdated client|This server is version" "$WORK/bot-$logname.log" 2>/dev/null; then
    record SKIP "$tag-clientlib"
  else
    record FAIL "$tag"
  fi
  return 1
}

boot_and_bot() {
  local software="$1"
  local version="$2"
  local java="$3"
  local jar="$4"
  local plugin_jar="$5"
  local use_via="$6"
  local tag="$4"
  local safe_version
  safe_version=$(echo "$version" | tr -cd '0-9')
  local dir="$WORK/${software}-${version}"
  mkdir -p "$dir/plugins"
  cp "$plugin_jar" "$dir/plugins/"
  write_plugin_config "$dir"
  if [ "$use_via" = "via" ]; then
    if [ -f "$VIAVERSION_JAR" ]; then cp "$VIAVERSION_JAR" "$dir/plugins/"; fi
    if [ -f "$VIABACKWARDS_JAR" ]; then cp "$VIABACKWARDS_JAR" "$dir/plugins/"; fi
  fi
  write_props "$dir"
  rm -rf "$dir/world" "$dir"/level.dat* 2>/dev/null || true
  start_server "$dir" "$java" -Xmx1G -jar "$jar" nogui
  if ! wait_log "$dir" "Done (" 360; then
    record FAIL "${software}-${version}-boot"
    tail -15 "$dir/server.log" || true
    stop_server
    return
  fi
  if grep -q "GeoRestrict" "$dir/server.log"; then
    record PASS "${software}-${version}-boot"
  else
    record FAIL "${software}-${version}-pluginload"
    grep -i "georestrict" "$dir/server.log" | head -5 || true
    stop_server
    return
  fi
  console_cmd "op Bot${safe_version}"
  sleep 1
  bot_spawn "${software}-${version}-bot" "$version" "Bot${safe_version}" "${software}-${version}"
  stop_server
}

phase_paper() {
  local version
  for version in "${VERSIONS[@]}"; do
    local jar="$WORK/jars/paper-${version}.jar"
    mkdir -p "$WORK/jars"
    local url=""
    url=$(fill_download paper "$version" 2>/dev/null || true)
    if [ -z "$url" ]; then
      record SKIP "paper-${version}-upstream"
      continue
    fi
    if ! fetch "$url" "$jar"; then
      record SKIP "paper-${version}-download"
      continue
    fi
    local via="direct"
    if is_via_version "$version"; then
      via="via"
    fi
    boot_and_bot paper "$version" "$(java_for "$version")" "$jar" "$REPO/target/georestrict-2.2.0.jar" "$via"
  done
}

phase_paper_retry() {
  VERSIONS=(26.1.1 26.1.2 26.2 26.3 1.21.6)
  phase_paper
  phase_kicks
}

phase_folia() {
  local versions
  versions=$(python3 - <<'PYEOF'
import json, urllib.request
req = urllib.request.Request("https://fill.papermc.io/v3/projects/folia/versions", headers={"User-Agent": "GeoRestrict-sweep"})
meta = json.load(urllib.request.urlopen(req, timeout=30))
print(" ".join(v["version"]["id"] for v in meta["versions"]))
PYEOF
)
  local version
  for version in "${VERSIONS[@]}"; do
    local found=""
    for candidate in $versions; do
      if [ "$candidate" = "$version" ]; then
        found=1
      fi
    done
    if [ -z "$found" ]; then
      record SKIP "folia-${version}-upstream"
      continue
    fi
    local jar="$WORK/jars/folia-${version}.jar"
    local url=""
    url=$(fill_download folia "$version" 2>/dev/null || true)
    if [ -z "$url" ] || ! fetch "$url" "$jar"; then
      record SKIP "folia-${version}-download"
      continue
    fi
    local via="direct"
    if is_via_version "$version"; then
      via="via"
    fi
    boot_and_bot folia "$version" "$(java_for "$version")" "$jar" "$REPO/target/georestrict-2.2.0.jar" "$via"
  done
}

phase_purpur() {
  local version
  for version in "${VERSIONS[@]}"; do
    local jar="$WORK/jars/purpur-${version}.jar"
    mkdir -p "$WORK/jars"
    if ! fetch "https://api.purpurmc.org/v2/purpur/${version}/latest/download" "$jar"; then
      record SKIP "purpur-${version}-upstream"
      continue
    fi
    local via="direct"
    if is_via_version "$version"; then
      via="via"
    fi
    boot_and_bot purpur "$version" "$(java_for "$version")" "$jar" "$REPO/target/georestrict-2.2.0.jar" "$via"
  done
}

phase_fabric() {
  local vfp_jar="$WORK/jars/ViaFabricPlus.jar"
  fetch "$(modrinth_file viafabricplus fabric 2>/dev/null || true)" "$vfp_jar" || log "ViaFabricPlus download failed"
  local loader installer
  loader=$(curl -fsSL -m 30 "https://meta.fabricmc.net/v2/versions/loader" | python3 -c "import json,sys; print(json.load(sys.stdin)[0]['version'])")
  installer=$(curl -fsSL -m 30 "https://meta.fabricmc.net/v2/versions/installer" | python3 -c "import json,sys; print(json.load(sys.stdin)[0]['version'])")
  local version
  for version in "${VERSIONS[@]}"; do
    local jar="$WORK/jars/fabric-server-${version}.jar"
    local url="https://meta.fabricmc.net/v2/versions/loader/${version}/${loader}/${installer}/server/jar"
    if ! fetch "$url" "$jar"; then
      record SKIP "fabric-${version}-upstream"
      continue
    fi
    local dir="$WORK/fabric-${version}"
    mkdir -p "$dir/mods"
    cp "$REPO/mods/fabric/target/georestrict-fabric-2.2.0.jar" "$dir/mods/"
    if is_via_version "$version" && [ -f "$vfp_jar" ]; then
      cp "$vfp_jar" "$dir/mods/"
    fi
    write_props "$dir"
    start_server "$dir" "$(java_for "$version")" -Xmx1G -jar "$jar" nogui
    if ! wait_log "$dir" "Done (" 360; then
      record FAIL "fabric-${version}-boot"
      tail -15 "$dir/server.log" || true
      stop_server
      continue
    fi
    record PASS "fabric-${version}-boot"
    local safe_version
    safe_version=$(echo "$version" | tr -cd '0-9')
    console_cmd "op Bot${safe_version}"
    sleep 1
    bot_spawn "fabric-${version}-bot" "$version" "Bot${safe_version}" "fabric-${version}"
    stop_server
  done
}

loader_latest() {
  python3 - "$1" "$2" <<'PYEOF'
import sys, urllib.request, xml.etree.ElementTree as ET
kind, mc = sys.argv[1], sys.argv[2]
if kind == "forge":
    url = "https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml"
    prefix = mc + "-"
else:
    url = "https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml"
    if mc == "1.20.1":
        url = "https://maven.neoforged.net/releases/net/neoforged/forge/maven-metadata.xml"
        prefix = mc + "-"
    elif mc.startswith("1.20."):
        prefix = "20." + mc.split(".")[2] + "."
    elif mc.startswith("1.21"):
        prefix = "21." + (mc.split(".")[2] if len(mc.split(".")) == 3 else "0") + "."
    else:
        prefix = mc + "." if len(mc.split(".")) == 3 else mc + ".0."
data = urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "GeoRestrict-sweep"}), timeout=60).read()
root = ET.fromstring(data)
versions = [e.text for e in root.iter("version") if e.text and e.text.startswith(prefix)]
print(versions[-1] if versions else "")
PYEOF
}

phase_loaders() {
  local subset=(1.20.1 1.21.1 1.21.4 1.21.11 26.1.2 26.4)
  local kind version
  for kind in forge neoforge; do
    for version in "${subset[@]}"; do
      local latest
      latest=$(loader_latest "$kind" "$version" 2>/dev/null || true)
      if [ -z "$latest" ]; then
        record SKIP "${kind}-${version}-upstream"
        continue
      fi
      local group_path="net/minecraftforge/forge"
      local host="https://maven.minecraftforge.net"
      local artifact="forge"
      if [ "$kind" = "neoforge" ]; then
        host="https://maven.neoforged.net/releases"
        if [ "$version" = "1.20.1" ]; then
          group_path="net/neoforged/forge"
          artifact="forge"
        else
          group_path="net/neoforged/neoforge"
          artifact="neoforge"
        fi
      fi
      local installer="$WORK/jars/${kind}-${latest}-installer.jar"
      mkdir -p "$WORK/jars"
      if ! fetch "$host/$group_path/$latest/${artifact}-${latest}-installer.jar" "$installer"; then
        record SKIP "${kind}-${version}-download"
        continue
      fi
      local dir="$WORK/${kind}-${version}"
      mkdir -p "$dir/mods"
      write_props "$dir"
      if ! timeout 900 "$(java_for "$version")" -jar "$installer" --installServer "$dir" > "$WORK/${kind}-${version}-install.log" 2>&1; then
        record FAIL "${kind}-${version}-install"
        tail -12 "$WORK/${kind}-${version}-install.log" || true
        continue
      fi
      cp "$REPO/mods/${kind}/target/georestrict-${kind}-2.2.0.jar" "$dir/mods/"
      local args_file
      args_file=$(find "$dir/libraries" -name unix_args.txt | head -1)
      if [ -z "$args_file" ]; then
        record FAIL "${kind}-${version}-args"
        continue
      fi
      start_server "$dir" "$(java_for "$version")" -Xmx1G "@$args_file" nogui
      if ! wait_log "$dir" "Done (" 420; then
        record FAIL "${kind}-${version}-boot"
        tail -15 "$dir/server.log" || true
        stop_server
        continue
      fi
      record PASS "${kind}-${version}-boot"
      local safe_version
      safe_version=$(echo "$version" | tr -cd '0-9')
      console_cmd "op Bot${safe_version}"
      sleep 1
      bot_spawn "${kind}-${version}-bot" "$version" "Bot${safe_version}" "${kind}-${version}"
      stop_server
    done
  done
}

phase_spigot() {
  local subset=(1.20.6 1.21.11 26.4)
  local bt="$WORK/jars/BuildTools.jar"
  mkdir -p "$WORK/jars"
  if ! fetch "https://hub.spigotmc.org/jenkins/job/BuildTools/lastSuccessfulBuild/artifact/target/BuildTools.jar" "$bt"; then
    record SKIP spigot-buildtools-download
    return
  fi
  local version
  for version in "${subset[@]}"; do
    local bdir="$WORK/buildtools-${version}"
    mkdir -p "$bdir"
    if ! (cd "$bdir" && timeout 1500 "$JAVA21" -jar "$bt" --rev "$version" > build.log 2>&1); then
      record SKIP "spigot-${version}-buildtools"
      tail -8 "$bdir/build.log" || true
      continue
    fi
    local sjars
    sjars=$(ls "$bdir"/spigot-*.jar "$bdir"/craftbukkit-*.jar 2>/dev/null | head -4)
    if [ -z "$sjars" ]; then
      record SKIP "spigot-${version}-nojar"
      continue
    fi
    local jar
    for jar in $sjars; do
      local kind
      kind=$(basename "$jar" | cut -d- -f1)
      local dir="$WORK/${kind}-${version}"
      mkdir -p "$dir/plugins"
      cp "$REPO/target/georestrict-2.2.0.jar" "$dir/plugins/"
      if is_via_version "$version"; then
        if [ -f "$VIAVERSION_JAR" ]; then cp "$VIAVERSION_JAR" "$dir/plugins/"; fi
        if [ -f "$VIABACKWARDS_JAR" ]; then cp "$VIABACKWARDS_JAR" "$dir/plugins/"; fi
      fi
      write_plugin_config "$dir"
      write_props "$dir"
      start_server "$dir" "$(java_for "$version")" -Xmx1G -jar "$jar" nogui
      if wait_log "$dir" "Done (" 360; then
        record PASS "${kind}-${version}-boot"
        local safe_version
        safe_version=$(echo "$version" | tr -cd '0-9')
        console_cmd "op Bot${safe_version}"
        sleep 1
        bot_spawn "${kind}-${version}-bot" "$version" "Bot${safe_version}" "${kind}-${version}"
      else
        record FAIL "${kind}-${version}-boot"
        tail -12 "$dir/server.log" || true
      fi
      stop_server
    done
  done
}

phase_kicks() {
  local dir="$WORK/paper-26.4-kick"
  mkdir -p "$dir/plugins"
  cp "$REPO/target/georestrict-2.2.0.jar" "$dir/plugins/"
  if [ -f "$VIAVERSION_JAR" ]; then cp "$VIAVERSION_JAR" "$dir/plugins/"; fi
  if [ -f "$VIABACKWARDS_JAR" ]; then cp "$VIABACKWARDS_JAR" "$dir/plugins/"; fi
  write_plugin_config "$dir" "blockLocalConnections: true"
  echo "[]" > "$dir/ops.json"
  write_props "$dir"
  local jar="$WORK/jars/paper-26.4.jar"
  start_server "$dir" "$JAVA25" -Xmx1G -jar "$jar" nogui
  if wait_log "$dir" "Done (" 360; then
    if run_bot paper26-kick --host 127.0.0.1 --port "$PORT" --username BotKick26 --expect kick --expect-text "Local network connections are not allowed" --timeout 120000 --version 1.21.11; then
      record PASS paper26-localblock-bot-via
    else
      record FAIL paper26-localblock-bot-via
    fi
  else
    record FAIL paper26-kick-boot
    tail -15 "$dir/server.log" || true
  fi
  stop_server
}

case "$PHASE" in
  paper) phase_paper; phase_kicks ;;
  paper-retry) phase_paper_retry ;;
  folia) phase_folia ;;
  purpur) phase_purpur ;;
  fabric) phase_fabric ;;
  loaders) phase_loaders ;;
  spigot) phase_spigot ;;
  all) phase_paper; phase_folia; phase_purpur; phase_fabric; phase_loaders; phase_spigot ;;
  *) echo "unknown phase $PHASE"; exit 2 ;;
esac

echo "SWEEP-SUMMARY phase=$PHASE pass=$PASS_COUNT fail=$FAIL_COUNT skip=$SKIP_COUNT" | tee -a "$RESULTS"
