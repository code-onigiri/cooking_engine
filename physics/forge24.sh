#!/bin/sh
set -eu
cd "$(dirname "$0")"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
{ cat Forge24.java
  sed '/^import /d' Station435.java Device435.java Process435.java Transport436.java Craft43.java Extract43.java Mill50.java Structure50.java Pieces52.java Boil51.java
  for f in Pores425.java Cluster422.java Coupling421.java Dispersion420.java Phase420.java Phase419.java Vessel416.java Fry415.java Extract414.java Tissue413.java Reaction412.java Matter411.java Thermal30.java PanLayers31.java Material32.java Water36.java Flow37.java legacy/Dairy17.java Kitchen20.java legacy/Emulsion16.java Mechanics19.java Bubble18.java; do sed '/^import /d;s/^public class/class/' "$f"; done
} > "$tmp/Forge24.java"
if [ "${1-}" = --source ]; then
  cat "$tmp/Forge24.java"
  exit
fi
java -XX:-UsePerfData -Xlog:all=warning:stderr -Dlab.fracture="${LAB_FRACTURE:-0.5}" -Dlab.detail="${LAB_DETAIL:-false}" -Xms128m -Xmx128m -XX:ActiveProcessorCount=1 "$tmp/Forge24.java" "$@"
