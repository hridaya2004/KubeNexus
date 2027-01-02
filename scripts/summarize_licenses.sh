#!/usr/bin/env bash
# Usage: summarize_licenses.sh OUT_DIR  (after the Gradle export has written OUT_DIR/export.{txt,csv})
set -euo pipefail
out=$1
txt=$out/kubenexus-licenses.txt
mv "$out/export.txt" "$txt"
mv "$out/export.csv" "$out/kubenexus-licenses.csv"
libs=$(sed -n '/^LIBRARIES:/,/^LICENSES:/p' "$txt" | grep ';')
echo; echo "Libraries: $(echo "$libs" | wc -l)"
echo; echo "Licenses in use:"; echo "$libs" | cut -d';' -f3 | tr ',' '\n' | sed 's/^ *//' | sort -u | sed 's/^/  /'
echo; echo "Native components:"; echo "$libs" | grep 'dev.hridaya.kubenexus' | cut -d';' -f1,3 | sed 's/^/  /'
for section in "ARTIFACTS WITHOUT LICENSE" "UNKNOWN LICENSES"; do
  grep -qx "$section:" "$txt" || { echo "No \"$section\" section in $txt" >&2; exit 1; }
  entries=$(awk -v want="$section:" '$0 == want {on=1; next} on && /^[A-Z][A-Z /-]*:$/ {exit} on && NF' "$txt")
  echo; if [ -z "$entries" ]; then echo "$section: none"; else echo "$section, review these:"; echo "$entries" | sed 's/^/  /'; fi
done
echo; echo "Report: $txt"
