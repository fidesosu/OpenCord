#!/usr/bin/env sh
# Bumps the Discord client version OpenCord presents itself as (discordVersionName/Code in
# app/build.gradle.kts) to the one of the official Discord app on a connected device.
#
# Usage: scripts/discord-version.sh [--check] [-s SERIAL]
#   --check    only report; exits 1 when app/build.gradle.kts is behind the device
#   -s SERIAL  which adb device to read, when several are connected
#
# Update the official app from the Play Store first, then run this and rebuild.
set -eu

check=false
serial=""
while [ $# -gt 0 ]; do
    case "$1" in
        --check) check=true ;;
        -s) serial="$2"; shift ;;
        -h|--help) sed -n '2,10p' "$0" | sed 's/^# \{0,1\}//'; exit 0 ;;
        *) echo "Unknown argument: $1" >&2; exit 2 ;;
    esac
    shift
done

root=$(cd "$(dirname "$0")/.." && pwd)
gradle="$root/app/build.gradle.kts"

if [ -n "$serial" ]; then adb_cmd="adb -s $serial"; else adb_cmd="adb"; fi

info=$($adb_cmd shell dumpsys package com.discord 2>/dev/null | tr -d '\r') || true
# versionName looks like "355.10 - Stable"; only the number is sent
name=$(printf '%s\n' "$info" | sed -n 's/^ *versionName=\([0-9][0-9.]*\).*/\1/p' | head -n 1)
code=$(printf '%s\n' "$info" | sed -n 's/^ *versionCode=\([0-9]*\).*/\1/p' | head -n 1)

if [ -z "$name" ] || [ -z "$code" ]; then
    echo "Couldn't read the official Discord app's version. Is a device connected (adb devices)" >&2
    echo "with Discord installed? With several devices, pass -s SERIAL." >&2
    exit 2
fi

current_name=$(sed -n 's/^val discordVersionName = "\(.*\)"$/\1/p' "$gradle")
current_code=$(sed -n 's/^val discordVersionCode = \([0-9]*\)$/\1/p' "$gradle")

if [ -z "$current_name" ] || [ -z "$current_code" ]; then
    echo "Couldn't find discordVersionName/discordVersionCode in $gradle" >&2
    exit 2
fi

echo "OpenCord: $current_name ($current_code)"
echo "Device:   $name ($code)"

if [ "$code" -eq "$current_code" ]; then
    echo "Up to date."
    exit 0
fi
if [ "$code" -lt "$current_code" ]; then
    echo "The device's Discord is older than OpenCord's version; update it from the Play Store first." >&2
    exit 2
fi

if [ "$check" = true ]; then
    echo "Out of date: run scripts/discord-version.sh to bump it."
    exit 1
fi

sed -i.bak \
    -e "s/^val discordVersionName = \".*\"$/val discordVersionName = \"$name\"/" \
    -e "s/^val discordVersionCode = [0-9]*$/val discordVersionCode = $code/" \
    "$gradle"
rm -f "$gradle.bak"
echo "Updated app/build.gradle.kts to $name ($code). Rebuild, and check login and the gateway still work."
