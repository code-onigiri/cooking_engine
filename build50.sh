#!/bin/sh
set -eu
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
mkdir -p "$out/classes/cooking" dist
sh physics/forge24.sh --source > "$out/engine"
{ echo 'package cooking.engine;'; cat "$out/engine"; } > "$out/Forge24.java"
javac --release 21 -encoding UTF-8 -d "$out/classes" "$out/Forge24.java" \
  java/CookingEngine.java java/SharedKitchen.java java/SessionNbt.java java/Menu53.java \
  java/Dish53.java java/Palate53.java java/Kitchen53.java java/CurryModel.java \
  java/Burger54.java java/Ramen54.java java/Menu54.java java/SharedTable.java java/ServingGrid.java java/ServingDemo.java java/Plating.java java/PlateOps.java java/Craft59.java java/Material58.java java/Identity59.java \
  java/Knife510.java java/Liquids511.java java/Strands511.java java/Contact511.java java/Plate512.java java/Surface512.java java/World514.java java/Studio515.java \
  java/Deform516.java java/Powder5214.java java/Flow517.java java/Discovery519.java java/Diner520.java \
  java/Texture521.java java/Kitchen522.java java/Display523.java java/Registry524.java \
  java/Body525.java java/Form526.java java/Ware526.java java/Recognition527.java java/Bite527.java java/World528.java \
  java/Noodles529.java java/Drape529.java java/Utensil533.java java/Contact538.java java/Tools539.java \
  java/Matter554.java java/Fracture554.java java/Bond556.java java/Hydrate558.java java/Stress559.java java/Quality560.java \
  java/Membrane561.java java/Free564.java java/Heat565.java \
  java/Fiber569.java java/Stream570.java java/Grip571.java java/Land573.java java/Bath576.java java/Stack579.java \
  java/Protein5225.java java/Curd5227.java java/Egg5229.java java/Smoke5272.java \
  java/Lot582.java java/Prep583.java java/Vessel584.java java/Dough585.java java/Phase586.java java/Age587.java java/Audit588.java \
  java/Anatomy589.java java/Process590.java java/Season592.java java/Supply594.java \
  java/Nature595.java java/Cut596.java java/Cook597.java java/Serve598.java java/Accuracy599.java java/Layout5101.java java/Work5115.java java/Topping5120.java java/Load5124.java java/Section5128.java \
  java/Moisture5132.java java/Boil5136.java java/PanOps.java \
  java/Balance540.java java/Stir545.java java/Arc546.java java/Slot546.java java/Fold546.java java/Mould546.java java/Fluid547.java java/Coat549.java java/Grain550.java java/Audit553.java
cp studio515.html viewport515.js kitchen522.html kitchen522.js java/world514.tsv java/world591.tsv java/presets588.tsv minecraft/survival.tsv "$out/classes/cooking/"
for f in wheat19.csv rice24.csv tastants24.csv liking24.csv coeff24.txt materials24.csv mext27.csv; do
  cp "physics/$f" "$out/classes/cooking/"
done
cp java/foods.tsv java/names.tsv *432.csv *433.csv *42.csv *46.csv "$out/classes/cooking/"
cp art/serving/serving.png art/serving/ramen.txt art/serving/burger.txt "$out/classes/cooking/"
cp art/curry/comparison/beef.txt "$out/classes/cooking/curry.txt"
version=5.362.0
pack="$PWD/examples/pack524"
jarname="cooking-engine-$version.jar"
jar --create --file "$out/$jarname" --main-class cooking.engine.Kitchen53 --date=2026-01-01T00:00:00Z -C "$out/classes" .
if [ "${1:-}" = --engine-only ]; then
  mv "$out/$jarname" dist/
  exit 0
fi
javac --release 21 -encoding UTF-8 -cp "$out/$jarname" -d "$out/test" java/Smoke50.java java/Test*.java
for test in java/Smoke50.java java/Test*.java; do
  test=${test#java/}
  (cd "$out" && java -ea -Xmx512m -Dpack524="$pack" -cp "$jarname:test" "cooking.engine.${test%.java}")
done
mv "$out/$jarname" dist/
