#!/bin/bash
# 완성된 맥 앱을 받아 ~/Applications 에 넣고 실행한다. 사용법: bash install-mac.sh [corgi] [cat]  (비우면 둘 다)
set -euo pipefail
BASE="https://github.com/Chohyungun/desktop-pets/releases/latest/download"
[ "$(uname)" = Darwin ] || { echo "맥에서 실행해 주세요."; exit 1; }
[ $# -gt 0 ] || set -- corgi cat
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
mkdir -p "$HOME/Applications"
for pet in "$@"; do
  case "$pet" in corgi) N=Corgi ;; cat) N=YellowCat ;; *) echo "corgi 또는 cat 을 써 주세요."; exit 1 ;; esac
  echo "$N 을(를) 받는 중..."
  curl -fL --progress-bar "$BASE/$N-mac.zip" -o "$TMP/$N.zip"
  ditto -x -k "$TMP/$N.zip" "$TMP"
  pkill -x "$N" 2>/dev/null || true
  rm -rf "$HOME/Applications/$N.app"
  ditto "$TMP/$N.app" "$HOME/Applications/$N.app"
  open "$HOME/Applications/$N.app"
done
echo "설치했습니다. 메뉴 막대의 동물 아이콘에서 조작할 수 있습니다."
