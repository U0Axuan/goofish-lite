#!/usr/bin/env bash
set -euo pipefail
root=app/src/main/java/io/github/u0axuan/goofishlite/ui/screens
for f in "$root/HomeScreen.kt" "$root/MessagesScreen.kt"; do
  test -f "$f"
  sed -i 's/^import androidx\.compose\.material3\.PullToRefreshBox$/import androidx.compose.material3.pulltorefresh.PullToRefreshBox/' "$f"
  grep -Fxq 'import androidx.compose.material3.pulltorefresh.PullToRefreshBox' "$f"
done
echo "Material 3 pull-to-refresh imports verified"
