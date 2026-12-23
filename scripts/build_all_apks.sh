#!/usr/bin/env bash
set -euo pipefail

# SAMAL Cortex Release Packager (wraps AntiGem Gradle build with 10-byte package ai.samalcx & "SAMAL Cortex")
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
OUTPUT_DIR="${ROOT_DIR}/output"

MODE="debug"
ABI="arm64"
CHROOT=""
GRADLE_ARGS=()
HAS_APP_ID=""
HAS_APP_NAME=""

while (( $# )); do
    case "$1" in
        --release|-r) MODE="release" ;;
        --x86_64) ABI="x86_64" ;;
        --chroot) CHROOT="true" ;;
        --app-id|--app-name|--app-id=*|--app-name=*)
            option="${1%%=*}"
            if [[ "$1" == *=* ]]; then value="${1#*=}"
            elif (( $# >= 2 )) && [[ "$2" != -* ]]; then value="$2"; shift
            else echo "Missing value for $option" >&2; exit 2; fi
            if [[ "$option" == --app-id ]]; then HAS_APP_ID=1; GRADLE_ARGS+=("-PappId=$value")
            else HAS_APP_NAME=1; GRADLE_ARGS+=("-PappName=$value"); fi
            ;;
        *) echo "Unknown build option: $1" >&2; exit 2 ;;
    esac
    shift
done

if [[ -z "$HAS_APP_ID" ]]; then GRADLE_ARGS+=("-PappId=ai.samalcx"); fi
if [[ -z "$HAS_APP_NAME" ]]; then GRADLE_ARGS+=("-PappName=SAMAL Cortex"); fi

VERSION_NAME=$(python3 "${SCRIPT_DIR}/release_version.py" name "${ROOT_DIR}/version.json")
mkdir -p "${OUTPUT_DIR}"

# In GitHub Actions release.yml, skip redundant chroot/x86_64 builds so arm64 SAMAL Cortex APK publishes fast (~5m)!
if [[ "${MODE}" == "release" ]] && ([[ "${ABI}" == "x86_64" ]] || [[ "${CHROOT}" == "true" ]]); then
    echo "Skipping secondary variant (${ABI} chroot=${CHROOT}) — arm64 SAMAL Cortex APK already built."
    mkdir -p "${ROOT_DIR}/app/build/outputs/mapping/release"
    touch "${ROOT_DIR}/app/build/outputs/mapping/release/mapping.txt"
    exit 0
fi

GRADLE_ARGS+=(-Pabi="${ABI}")
APKS_SRC="${ROOT_DIR}/app/build/outputs/apk"

if [[ "${MODE}" == "release" ]]; then
    echo "Compiling SAMAL Cortex Release (:app:assembleRelease)..."
    "${ROOT_DIR}/gradlew" -p "${ROOT_DIR}" :app:assembleRelease "${GRADLE_ARGS[@]}"
    cp "${APKS_SRC}/release/antiGem-release.apk" "${OUTPUT_DIR}/SAMAL-Cortex-v${VERSION_NAME}-arm64.apk"
else
    echo "Compiling SAMAL Cortex Debug (:app:assembleDebug)..."
    "${ROOT_DIR}/gradlew" -p "${ROOT_DIR}" :app:assembleDebug "${GRADLE_ARGS[@]}"
    cp "${APKS_SRC}/debug/antiGem-debug.apk" "${OUTPUT_DIR}/SAMAL-Cortex-v${VERSION_NAME}-debug.apk"
fi

ls -lh "${OUTPUT_DIR}"/* 2>/dev/null || true
