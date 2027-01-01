package cooking.engine;

import java.util.*;

/** Per-dish readings from the spatially arranged food parcels on a plate. */
public final class Recognition527 {
    public record Reading(String name, String region, List<String> tokens, List<String> reasons, List<String> advice) {
        public Reading {
            tokens = List.copyOf(tokens);
            reasons = List.copyOf(reasons);
            advice = List.copyOf(advice);
        }
    }

    private Recognition527() {}

    public static List<Reading> analyze(CookingEngine.Snapshot frame, List<CurryModel.Block> blocks,
            Map<String,String> placements, Map<String,String> forms, List<String> actions) {
        Objects.requireNonNull(frame);
        if (frame.parts().isEmpty()) return List.of();
        Map<String,String> fs = forms == null ? Map.of() : forms;
        Map<String,Bounds> bounds = new HashMap<>();
        if (blocks != null) for (var b : blocks) if (b.token() != null) {
            Bounds box = bounds.computeIfAbsent(b.token(), k -> new Bounds());
            box.add(b.x(), b.z(), b.x() + b.w(), b.z() + b.d());
        }
        var groups = new ArrayList<Set<String>>();
        if (bounds.isEmpty()) {
            groups.add(frame.parts().stream().filter(p -> p.massMg() >= 1500).map(CookingEngine.Part::token)
                    .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new)));
        } else for (var p : frame.parts()) {
            // ponytail: fixed 1.5 g droplet cutoff; lower it if tiny garnishes should become dishes.
            if (p.massMg() < 1500) continue;
            Set<String> group = new LinkedHashSet<>(); group.add(p.token());
            Bounds a = bounds.get(p.token());
            if (a != null) {
                for (int i = groups.size() - 1; i >= 0; i--) {
                    Set<String> other = groups.get(i);
                    if (other.stream().map(bounds::get).filter(Objects::nonNull).anyMatch(a::overlaps)) {
                        group.addAll(other);
                        groups.remove(i);
                    }
                }
            }
            groups.add(group);
        }
        var readings = new ArrayList<Reading>();
        for (Set<String> tokens : groups) {
            List<CookingEngine.Part> parts = frame.parts().stream().filter(p -> tokens.contains(p.token())).toList();
            List<CurryModel.Block> localBlocks = blocks == null ? List.of() : blocks.stream()
                    .filter(b -> b.token() != null && tokens.contains(b.token())).toList();
            long mass = parts.stream().mapToLong(CookingEngine.Part::massMg).sum();
            var local = new CookingEngine.Snapshot(frame.index(), frame.command(), frame.clockSeconds(), frame.vaporMg(),
                    mass, 0, 0, mass, frame.station(), parts);
            var ranked = World514.rank(local, localBlocks, placements, fs, actions);
            var evidence = Discovery519.read(local, localBlocks, placements, fs, actions,
                    new Dish53.Result("", "不明", "", "unknown", "", 0, List.of()), ranked);
            Set<String> roles = new LinkedHashSet<>();
            for (var p : parts) for (String key : p.inputs()) roles.add(CookingEngine.role(key));
            String name = ranked.stream().anyMatch(c->c.name().equals("サンドイッチ"))
                    ? dynamicName(roles, parts, actions) : "";
            var reasons = new ArrayList<>(evidence.reasons());
            String region = evidence.region();
            if (name.isBlank() && !evidence.parent().isEmpty() && evidence.name().contains("（")) name=evidence.name();
            if (!ranked.isEmpty() && name.isBlank()) name = ranked.getFirst().name();
            if (name.isBlank()) name = evidence.name();
            if (name.isBlank()) name = genericName(roles);
            if (region.equals("不明")) reasons.add("地域を特定できる材料や工程が不足しています");
            var advice = new ArrayList<String>();
            for (var p : parts) {
                boolean rawMeat = p.inputs().stream().anyMatch(k->CookingEngine.meat(k)&&!CookingEngine.hasRole(k,"ham"));
                if (rawMeat && p.centerC() < 65 && p.coreSet() < .75)
                    advice.add("「" + p.token() + "」は中心まで加熱し、温度を確認してください。");
                if (p.brown() > 65) advice.add("「" + p.token() + "」は焦げが強めです。火力か加熱時間を下げてください。");
                if (p.tempC() > 45 && p.massMg() > 0 && p.waterMg() < p.massMg() * .12)
                    advice.add("「" + p.token() + "」は乾き気味です。加熱を短くするか、ソースを加えてください。");
            }
            readings.add(new Reading(name, region, parts.stream().map(CookingEngine.Part::token).toList(), reasons, advice));
        }
        return List.copyOf(readings);
    }

    private static String dynamicName(Set<String> roles, List<CookingEngine.Part> parts, List<String> actions) {
        var grilled = new HashSet<String>();
        if(actions!=null)for(String line:actions)if(line.startsWith("pan ")){
            String[] fields=line.split("\\s+");
            if(fields.length>=3&&fields[2].equals("sear"))grilled.addAll(List.of(fields[1].split(",")));
        }
        var cookedRoles=new HashSet<String>();
        for(var p:parts)if(p.brown()>8||grilled.contains(p.token()))for(String key:p.inputs())cookedRoles.add(CookingEngine.role(key));
        if(Collections.disjoint(cookedRoles,Set.of("chicken","beef","pork")))return "";
        var components = new ArrayList<String>();
        for (String role : List.of("chicken", "beef", "pork", "ham", "sausage", "fish", "egg", "cheese")) {
            if (!roles.contains(role)) continue;
            String label = switch (role) {
                case "chicken" -> "チキン"; case "beef" -> "ビーフ"; case "pork" -> "ポーク";
                default -> Dish53.label(role);
            };
            boolean cooked = cookedRoles.contains(role);
            components.add((cooked && Set.of("chicken", "beef", "pork").contains(role) ? "グリル" : "") + label);
        }
        return components.isEmpty() ? "" : String.join("", components) + "サンド";
    }

    private static String genericName(Set<String> roles) {
        if (roles.contains("loaf")) return "パン料理";
        if (roles.contains("rice")) return "ご飯料理";
        if (roles.contains("pasta")) return "パスタ料理";
        return roles.stream().map(Dish53::label).filter(s->!s.isBlank()).distinct().limit(2)
                .reduce((a,b)->a+"と"+b).orElse("創作料理");
    }

    private static final class Bounds {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        void add(int x, int z, int right, int back) { minX = Math.min(minX,x); minZ = Math.min(minZ,z); maxX = Math.max(maxX,right); maxZ = Math.max(maxZ,back); }
        boolean overlaps(Bounds b) { return b != null && minX < b.maxX && maxX > b.minX && minZ < b.maxZ && maxZ > b.minZ; }
    }
}
