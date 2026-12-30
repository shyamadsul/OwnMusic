#!/bin/bash
# Usage: appimage.sh <app folder> <appimagetool> <runtime file> <out folder>
set -euo pipefail
top="$(cd "$(dirname "$0")/.." && pwd)"; version="$(sed -n 's/\r$//;s/^app\.version=//p' "$top/gradle.properties")"; dir="$(mktemp -d)/1-wave.AppDir"
mkdir -p "$dir/usr/share/icons/hicolor/256x256/apps"; cp -r "$1/." "$dir/usr/"; cp "$top/packaging/1-wave.desktop" "$dir/"; cp "$top/desktop/icons/256.png" "$dir/1-wave.png"; cp "$top/desktop/icons/256.png" "$dir/usr/share/icons/hicolor/256x256/apps/1-wave.png"
printf '#!/bin/sh\nexec "$(dirname "$(readlink -f "$0")")/usr/bin/1-wave" "$@"\n' > "$dir/AppRun"; chmod 755 "$dir/AppRun"; mkdir -p "$4"
ARCH=x86_64 "$2" --appimage-extract-and-run --no-appstream --runtime-file "$3" "$dir" "$4/1-wave-$version-Linux-x86_64.AppImage"
