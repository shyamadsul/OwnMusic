#!/bin/bash
# Installs the package in a bare system, starts the app on a virtual screen and looks at the picture.
set -euo pipefail
if command -v apt-get >/dev/null; then
  export DEBIAN_FRONTEND=noninteractive; apt-get update -q >/dev/null; apt-get install -y -q ./dist/*.deb xvfb xauth imagemagick >/dev/null; run=1-wave
else
  dnf install -y -q xorg-x11-server-Xvfb xorg-x11-xauth ImageMagick alsa-lib freetype fontconfig libX11 libXext libXi libXrender libXtst mesa-libGL which findutils >/dev/null; chmod +x dist/*.AppImage; export APPIMAGE_EXTRACT_AND_RUN=1; run="$(ls "$PWD"/dist/*.AppImage)"
fi
export run; cat > /tmp/go.sh <<'G'
"$run" > /tmp/log 2>&1 & p=$!; sleep 25; kill -0 $p || { cat /tmp/log; exit 1; }
import -window root /tmp/shot.png; n=$(identify -format %k /tmp/shot.png); echo "colours: $n"; [ "$n" -gt 200 ] || { cat /tmp/log; exit 1; }; kill $p
G
xvfb-run -a -s "-screen 0 1400x900x24" bash /tmp/go.sh; . /etc/os-release; echo "works on $PRETTY_NAME"
