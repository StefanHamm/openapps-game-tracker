#!/usr/bin/env bash
# Repeatable build-and-upload script for ScoreDeck Android apps to connected end devices via ADB.
# Works on Linux, macOS, WSL, and Git Bash on Windows.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
SETTINGS_FILE="${REPO_ROOT}/settings.gradle.kts"
VERSIONS_FILE="${REPO_ROOT}/versions.properties"
LOCAL_PROPS_FILE="${REPO_ROOT}/local.properties"

APPS_ARG=""
EXCLUDE_ARG=""
VARIANT="debug"
SERIAL=""
CONNECT_ARGS=()
ALL_DEVICES=0
SKIP_BUILD=0
CLEAN_BUILD=0
CLEAN_INSTALL=0
GRANT_PERMISSIONS=0
LAUNCH=0
LIST_ONLY=0
DRY_RUN=0

usage() {
  cat <<'EOF'
Usage: ./scripts/deploy.sh [options]

Repeatable build-and-upload script for ScoreDeck `:apps:*` modules via ADB.

Options:
  --apps <list>          Comma-separated app names (e.g. hub,flipseven). Default: all `:apps:*` modules.
  --exclude <list>       Comma-separated app names to skip (e.g. template).
  --variant <name>       Build variant: debug (default) or release.
  --serial <id>          Target ADB device serial or host:port.
  --connect <host:port>  Connect via Wireless ADB before deploying (repeatable, comma-separated supported).
  --all-devices          Install onto every online connected Android device.
  --skip-build           Skip Gradle build and install existing APKs.
  --clean-build          Run Gradle clean before assembling.
  --clean-install        Uninstall existing app package before installing.
  --grant-permissions    Pass -g to adb install to grant runtime permissions.
  --launch               Launch installed app(s) after installation.
  --list                 List discovered apps and connected ADB devices, then exit.
  --dry-run              Print Gradle and ADB commands without executing them.
  -h, --help             Show this help message.

Examples:
  ./scripts/deploy.sh
  ./scripts/deploy.sh --apps hub,flipseven --all-devices
  ./scripts/deploy.sh --skip-build --clean-install --launch --apps hub
  ./scripts/deploy.sh --connect 192.168.1.50:5555,192.168.1.51:5555 --all-devices --apps flipseven
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --apps) APPS_ARG="$2"; shift 2 ;;
    --exclude) EXCLUDE_ARG="$2"; shift 2 ;;
    --variant) VARIANT="$2"; shift 2 ;;
    --serial) SERIAL="$2"; shift 2 ;;
    --connect) CONNECT_ARGS+=("$2"); shift 2 ;;
    --all-devices) ALL_DEVICES=1; shift ;;
    --skip-build) SKIP_BUILD=1; shift ;;
    --clean-build) CLEAN_BUILD=1; shift ;;
    --clean-install) CLEAN_INSTALL=1; shift ;;
    --grant-permissions) GRANT_PERMISSIONS=1; shift ;;
    --launch) LAUNCH=1; shift ;;
    --list) LIST_ONLY=1; shift ;;
    --dry-run) DRY_RUN=1; shift ;;
    -h|--help) usage; exit 0 ;;
    *) echo "Unknown option: $1" >&2; usage; exit 1 ;;
  esac
done

if [[ "${VARIANT}" != "debug" && "${VARIANT}" != "release" ]]; then
  echo "Invalid --variant '${VARIANT}'. Expected 'debug' or 'release'." >&2
  exit 1
fi

step() { printf '\n==> %s\n' "$1"; }
ok()   { printf '  [OK] %s\n' "$1"; }
warn() { printf '  [WARN] %s\n' "$1" >&2; }
fail() { printf '  [FAIL] %s\n' "$1" >&2; }

resolve_adb() {
  if command -v adb >/dev/null 2>&1; then
    command -v adb
    return 0
  fi

  local sdk_dir=""
  if [[ -f "${LOCAL_PROPS_FILE}" ]]; then
    sdk_dir="$(grep -E '^[[:space:]]*sdk\.dir=' "${LOCAL_PROPS_FILE}" | head -n1 | cut -d'=' -f2- | tr -d '\r' || true)"
    sdk_dir="${sdk_dir//\\:/:}"
    sdk_dir="${sdk_dir//\\\\/\\}"
  fi

  local candidates=()
  [[ -n "${sdk_dir}" ]] && candidates+=("${sdk_dir}/platform-tools/adb" "${sdk_dir}/platform-tools/adb.exe")
  [[ -n "${ANDROID_HOME:-}" ]] && candidates+=("${ANDROID_HOME}/platform-tools/adb" "${ANDROID_HOME}/platform-tools/adb.exe")
  [[ -n "${ANDROID_SDK_ROOT:-}" ]] && candidates+=("${ANDROID_SDK_ROOT}/platform-tools/adb" "${ANDROID_SDK_ROOT}/platform-tools/adb.exe")
  candidates+=("${HOME}/Android/Sdk/platform-tools/adb" "${HOME}/Library/Android/sdk/platform-tools/adb")

  for c in "${candidates[@]}"; do
    if [[ -x "${c}" ]]; then
      printf '%s\n' "${c}"
      return 0
    fi
  done

  echo "Could not locate 'adb'. Add Android platform-tools to PATH or configure sdk.dir in local.properties." >&2
  exit 1
}

get_app_id() {
  local app="$1"
  local build_file="${REPO_ROOT}/apps/${app}/build.gradle.kts"
  local app_id=""
  app_id="$(sed -nE 's/.*applicationId[[:space:]]*=[[:space:]]*"([^"]+)".*/\1/p' "${build_file}" | head -n1 || true)"
  if [[ -z "${app_id}" ]]; then
    app_id="$(sed -nE 's/.*namespace[[:space:]]*=[[:space:]]*"([^"]+)".*/\1/p' "${build_file}" | head -n1 || true)"
  fi
  printf '%s' "${app_id}"
}

get_version_prop() {
  local key="$1"
  if [[ ! -f "${VERSIONS_FILE}" ]]; then
    printf '?'
    return
  fi
  local val
  val="$(grep -E "^${key}=" "${VERSIONS_FILE}" | head -n1 | cut -d'=' -f2- | tr -d '\r' || true)"
  printf '%s' "${val:-?}"
}

resolve_apk_path() {
  local app="$1"
  local apk_dir="${REPO_ROOT}/apps/${app}/build/outputs/apk/${VARIANT}"
  [[ -d "${apk_dir}" ]] || return 1

  local meta="${apk_dir}/output-metadata.json"
  if [[ -f "${meta}" ]]; then
    local out_file
    out_file="$(sed -nE 's/.*"outputFile"[[:space:]]*:[[:space:]]*"([^"]+)".*/\1/p' "${meta}" | head -n1 || true)"
    if [[ -n "${out_file}" && -f "${apk_dir}/${out_file}" ]]; then
      printf '%s' "${apk_dir}/${out_file}"
      return 0
    fi
  fi

  if [[ -f "${apk_dir}/${app}-${VARIANT}.apk" ]]; then
    printf '%s' "${apk_dir}/${app}-${VARIANT}.apk"
    return 0
  fi

  local first_apk
  first_apk="$(find "${apk_dir}" -maxdepth 1 -type f -name '*.apk' | head -n1 || true)"
  if [[ -n "${first_apk}" ]]; then
    printf '%s' "${first_apk}"
    return 0
  fi

  return 1
}

contains_item() {
  local needle="$1"; shift
  local item
  for item in "$@"; do
    [[ "${item}" == "${needle}" ]] && return 0
  done
  return 1
}

# Discover apps from settings.gradle.kts
mapfile -t ALL_APPS < <(sed -nE 's/^[[:space:]]*include\([[:space:]]*":apps:([A-Za-z0-9_-]+)"[[:space:]]*\).*/\1/p' "${SETTINGS_FILE}" | tr -d '\r')
if [[ ${#ALL_APPS[@]} -eq 0 ]]; then
  echo "No ':apps:*' modules found in ${SETTINGS_FILE}." >&2
  exit 1
fi

SELECTED_APPS=()
if [[ -n "${APPS_ARG}" ]]; then
  IFS=',' read -r -a REQ_RAW <<< "${APPS_ARG}"
  for raw in "${REQ_RAW[@]}"; do
    norm="${raw#:apps:}"
    norm="${norm#apps/}"
    norm="${norm#apps:}"
    norm="$(printf '%s' "${norm}" | tr -d '[:space:]')"
    [[ -z "${norm}" ]] && continue
    if ! contains_item "${norm}" "${ALL_APPS[@]}"; then
      echo "Unknown app '${norm}'. Available apps: ${ALL_APPS[*]}" >&2
      exit 1
    fi
    SELECTED_APPS+=("${norm}")
  done
else
  SELECTED_APPS=("${ALL_APPS[@]}")
fi

if [[ -n "${EXCLUDE_ARG}" ]]; then
  IFS=',' read -r -a EXCL_RAW <<< "${EXCLUDE_ARG}"
  FILTERED=()
  for app in "${SELECTED_APPS[@]}"; do
    skip=0
    for ex in "${EXCL_RAW[@]}"; do
      ex_norm="${ex#:apps:}"
      ex_norm="$(printf '%s' "${ex_norm}" | tr -d '[:space:]')"
      if [[ "${app}" == "${ex_norm}" ]]; then
        skip=1
        break
      fi
    done
    [[ ${skip} -eq 0 ]] && FILTERED+=("${app}")
  done
  SELECTED_APPS=("${FILTERED[@]}")
fi

if [[ ${#SELECTED_APPS[@]} -eq 0 ]]; then
  echo "No apps selected after applying filters." >&2
  exit 1
fi

ADB_BIN="$(resolve_adb)"

CONNECT_TARGETS=()
if [[ ${#CONNECT_ARGS[@]} -gt 0 ]]; then
  for raw_conn in "${CONNECT_ARGS[@]}"; do
    IFS=',' read -r -a parsed_conn <<< "${raw_conn}"
    for endpoint in "${parsed_conn[@]}"; do
      endpoint="$(printf '%s' "${endpoint}" | tr -d '[:space:]')"
      [[ -z "${endpoint}" ]] && continue
      CONNECT_TARGETS+=("${endpoint}")
    done
  done
fi

if [[ ${#CONNECT_TARGETS[@]} -gt 0 ]]; then
  FAILED_CONNECT_TARGETS=()
  for endpoint in "${CONNECT_TARGETS[@]}"; do
    step "Connecting to Wireless ADB endpoint ${endpoint}"
    if [[ ${DRY_RUN} -eq 1 ]]; then
      echo "  [DRY-RUN] ${ADB_BIN} connect ${endpoint}"
    else
      conn_out="$("${ADB_BIN}" connect "${endpoint}" 2>&1 || true)"
      echo "  ${conn_out}"
      if [[ "${conn_out}" =~ failed|cannot|unable ]]; then
        if [[ ${ALL_DEVICES} -eq 1 ]]; then
          warn "Failed to connect to Wireless ADB device '${endpoint}' (continuing due to --all-devices)."
          FAILED_CONNECT_TARGETS+=("${endpoint}")
          continue
        fi
        echo "Failed to connect to Wireless ADB device '${endpoint}'." >&2
        exit 1
      fi
    fi
  done

  if [[ ${ALL_DEVICES} -eq 1 && ${#FAILED_CONNECT_TARGETS[@]} -gt 0 ]]; then
    warn "Could not connect to: ${FAILED_CONNECT_TARGETS[*]}. Deployment will continue for currently online devices."
  fi

  if [[ -z "${SERIAL}" && ${ALL_DEVICES} -eq 0 ]]; then
    if [[ ${#CONNECT_TARGETS[@]} -eq 1 ]]; then
      SERIAL="${CONNECT_TARGETS[0]}"
    else
      echo "Multiple --connect endpoints supplied. Also pass --all-devices or specify --serial <id>." >&2
      exit 1
    fi
  fi
fi

ONLINE_DEVICES=()
PROBLEM_DEVICES=()
while IFS= read -r line; do
  line="$(printf '%s' "${line}" | tr -d '\r')"
  [[ -z "${line}" || "${line}" == List\ of\ devices* || "${line}" == \** ]] && continue
  dev_serial="$(awk '{print $1}' <<< "${line}")"
  dev_state="$(awk '{print $2}' <<< "${line}")"
  if [[ "${dev_state}" == "device" ]]; then
    ONLINE_DEVICES+=("${dev_serial}")
  else
    PROBLEM_DEVICES+=("${dev_serial}:${dev_state}")
  fi
done < <("${ADB_BIN}" devices -l)

if [[ ${LIST_ONLY} -eq 1 ]]; then
  step "Discovered App Modules (${VARIANT} variant)"
  printf '  %-14s %-18s %-28s %-14s %s\n' "APP" "MODULE" "APPLICATION_ID" "VERSION" "APK_READY"
  for app in "${ALL_APPS[@]}"; do
    app_id="$(get_app_id "${app}")"
    vname="$(get_version_prop "apps.${app}.versionName")"
    vcode="$(get_version_prop "apps.${app}.versionCode")"
    if resolve_apk_path "${app}" >/dev/null 2>&1; then
      apk_ready="Yes"
    else
      apk_ready="No"
    fi
    printf '  %-14s %-18s %-28s %-14s %s\n' "${app}" ":apps:${app}" "${app_id}" "${vname} (${vcode})" "${apk_ready}"
  done

  step "Connected ADB Devices (${ADB_BIN})"
  "${ADB_BIN}" devices -l
  exit 0
fi

for pd in "${PROBLEM_DEVICES[@]}"; do
  warn "Ignoring device ${pd%%:*} (state: ${pd#*:}) - check USB debugging authorization or cable."
done

TARGET_DEVICES=()
if [[ ${ALL_DEVICES} -eq 1 ]]; then
  if [[ ${#ONLINE_DEVICES[@]} -eq 0 ]]; then
    if [[ ${DRY_RUN} -eq 1 ]]; then
      TARGET_DEVICES=("<connected-device>")
    else
      echo "No online Android devices found. Connect a device or pass --connect <ip:port>." >&2
      exit 1
    fi
  else
    TARGET_DEVICES=("${ONLINE_DEVICES[@]}")
  fi
elif [[ -n "${SERIAL}" ]]; then
  if contains_item "${SERIAL}" "${ONLINE_DEVICES[@]}"; then
    TARGET_DEVICES=("${SERIAL}")
  elif [[ ${DRY_RUN} -eq 1 ]]; then
    TARGET_DEVICES=("${SERIAL}")
  else
    echo "Requested device '${SERIAL}' is not online. Online devices: ${ONLINE_DEVICES[*]:-none}" >&2
    exit 1
  fi
else
  if [[ ${#ONLINE_DEVICES[@]} -eq 1 ]]; then
    TARGET_DEVICES=("${ONLINE_DEVICES[0]}")
  elif [[ ${#ONLINE_DEVICES[@]} -eq 0 ]]; then
    if [[ ${DRY_RUN} -eq 1 ]]; then
      TARGET_DEVICES=("<connected-device>")
    else
      echo "No online Android devices found. Connect a device or pass --connect <ip:port>." >&2
      exit 1
    fi
  else
    fail "Multiple online devices detected: ${ONLINE_DEVICES[*]}"
    echo "Specify one with --serial <id> or deploy to all with --all-devices." >&2
    exit 1
  fi
fi

VARIANT_CAP="$(tr '[:lower:]' '[:upper:]' <<< "${VARIANT:0:1}")${VARIANT:1}"

step "Deployment Plan"
echo "  Apps     : ${SELECTED_APPS[*]}"
echo "  Variant  : ${VARIANT}"
echo "  Devices  : ${TARGET_DEVICES[*]}"
echo "  ADB      : ${ADB_BIN}"

# Step 1: Build selected apps in one Gradle invocation
if [[ ${SKIP_BUILD} -eq 0 ]]; then
  GRADLE_TASKS=()
  if [[ ${CLEAN_BUILD} -eq 1 ]]; then
    for app in "${SELECTED_APPS[@]}"; do
      GRADLE_TASKS+=(":apps:${app}:clean")
    done
  fi
  for app in "${SELECTED_APPS[@]}"; do
    GRADLE_TASKS+=(":apps:${app}:assemble${VARIANT_CAP}")
  done

  step "Building APKs via Gradle"
  echo "  ${REPO_ROOT}/gradlew ${GRADLE_TASKS[*]}"
  if [[ ${DRY_RUN} -eq 0 ]]; then
    (cd "${REPO_ROOT}" && ./gradlew "${GRADLE_TASKS[@]}")
    ok "Build completed."
  else
    echo "  [DRY-RUN] Skipping Gradle execution."
  fi
else
  step "Skipping Gradle build (--skip-build)"
fi

# Step 2: Upload / install to target device(s)
HAS_FAILURE=0
SUMMARY_LINES=()

for dev in "${TARGET_DEVICES[@]}"; do
  step "Uploading to ${dev}"
  for app in "${SELECTED_APPS[@]}"; do
    app_id="$(get_app_id "${app}")"
    vname="$(get_version_prop "apps.${app}.versionName")"
    vcode="$(get_version_prop "apps.${app}.versionCode")"

    apk_path=""
    if apk_path="$(resolve_apk_path "${app}")"; then
      :
    elif [[ ${DRY_RUN} -eq 1 ]]; then
      apk_path="${REPO_ROOT}/apps/${app}/build/outputs/apk/${VARIANT}/${app}-${VARIANT}.apk"
    else
      fail "Built APK not found for :apps:${app} (${VARIANT}). Run without --skip-build first."
      HAS_FAILURE=1
      SUMMARY_LINES+=("${dev}|${app}|${vname} (${vcode})|MISSING_APK")
      continue
    fi

    if [[ "${apk_path}" == *-unsigned.apk ]]; then
      warn "${app}: APK '${apk_path}' is unsigned and may be rejected by Android."
    fi

    if [[ ${CLEAN_INSTALL} -eq 1 && -n "${app_id}" ]]; then
      if [[ ${DRY_RUN} -eq 1 ]]; then
        echo "  [DRY-RUN] ${ADB_BIN} -s ${dev} uninstall ${app_id}"
      else
        if "${ADB_BIN}" -s "${dev}" uninstall "${app_id}" >/dev/null 2>&1; then
          echo "  Uninstalled existing ${app_id}"
        else
          echo "  Package ${app_id} not currently installed (continuing)."
        fi
      fi
    fi

    INSTALL_ARGS=(-s "${dev}" install -r)
    [[ "${VARIANT}" == "debug" ]] && INSTALL_ARGS+=(-d)
    [[ ${GRANT_PERMISSIONS} -eq 1 ]] && INSTALL_ARGS+=(-g)
    INSTALL_ARGS+=("${apk_path}")

    status="OK"
    if [[ ${DRY_RUN} -eq 1 ]]; then
      echo "  [DRY-RUN] ${ADB_BIN} ${INSTALL_ARGS[*]}"
      status="DRY-RUN"
    else
      echo "  Installing ${app} v${vname}..."
      set +e
      inst_out="$("${ADB_BIN}" "${INSTALL_ARGS[@]}" 2>&1)"
      inst_rc=$?
      set -e
      if [[ ${inst_rc} -eq 0 && "${inst_out}" == *Success* ]]; then
        ok "${app} (${app_id}) installed."
      else
        HAS_FAILURE=1
        status="FAILED"
        fail "${app} failed to install: ${inst_out}"
        if [[ "${inst_out}" == *INSTALL_FAILED_UPDATE_INCOMPATIBLE* ]]; then
          warn "Signature mismatch detected. Re-run with --clean-install."
        fi
      fi
    fi

    if [[ ${LAUNCH} -eq 1 && ( "${status}" == "OK" || "${status}" == "DRY-RUN" ) && -n "${app_id}" ]]; then
      if [[ ${DRY_RUN} -eq 1 ]]; then
        echo "  [DRY-RUN] ${ADB_BIN} -s ${dev} shell am start -n ${app_id}/.MainActivity"
      else
        if "${ADB_BIN}" -s "${dev}" shell am start -n "${app_id}/.MainActivity" >/dev/null 2>&1; then
          ok "Launched ${app_id}/.MainActivity"
        else
          warn "Installed, but failed to launch ${app_id}."
        fi
      fi
    fi

    SUMMARY_LINES+=("${dev}|${app}|${vname} (${vcode})|${status}")
  done
done

step "Deployment Summary"
printf '  %-24s %-14s %-14s %s\n' "DEVICE" "APP" "VERSION" "STATUS"
for row in "${SUMMARY_LINES[@]}"; do
  IFS='|' read -r r_dev r_app r_ver r_stat <<< "${row}"
  printf '  %-24s %-14s %-14s %s\n' "${r_dev}" "${r_app}" "${r_ver}" "${r_stat}"
done

exit ${HAS_FAILURE}
