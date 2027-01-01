package cooking.engine;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Local serving conditions for one bite, derived from the plated blocks and tasted meal. */
public record Bite527(double tempC, String texture, String taste, String pairing, double liking, double satiety) {
    public static Bite527 sample(CookingEngine.Snapshot before, List<CurryModel.Block> blocks,
                                 Map<String, Double> fractions, Palate53.Result tasted, String action) {
        Objects.requireNonNull(before, "before");
        Objects.requireNonNull(blocks, "blocks");
        Objects.requireNonNull(fractions, "fractions");
        Objects.requireNonNull(tasted, "tasted");
        Objects.requireNonNull(action, "action");
        double[] bite = coordinates(action);
        double selectedMass = 0, weightedTemp = 0;
        for (CookingEngine.Part part : before.parts()) {
            if (part.token() == null) continue;
            double f = fractions.getOrDefault(part.token(), 0.0);
            if (f <= 0 || !Double.isFinite(f)) continue;
            double mass = part.massMg() * f;
            selectedMass += mass;
            weightedTemp += part.tempC() * mass;
        }
        double temp = selectedMass == 0 ? tasted.tempC() : weightedTemp / selectedMass;
        double sauce = 0, crust = 0;
        for (CurryModel.Block block : blocks) {
            if (block.token() == null || (bite != null && !intersects(block, bite))) continue;
            double f = fractions.getOrDefault(block.token(), 0.0);
            if (f <= 0 || !Double.isFinite(f)) continue;
            String n = (block.name() + " " + block.token()).toLowerCase(Locale.ROOT);
            double contribution = (double) block.w() * block.h() * block.d() * f;
            if (n.contains("sauce") || n.contains("gravy") || n.contains("broth") || n.contains("curry") || block.tile() == 3 || block.tile() == 15) sauce += contribution;
            if (n.contains("crust") || n.contains("crisp") || n.contains("browned") || block.tile() == 5 || block.tile() == 6) crust += contribution;
        }
        double crispness = tasted.texture().getOrDefault("サクサク", 0.0);
        String texture = sauce > crust ? "とろみ" : crust > sauce || crispness >= .5 ? "サクサク" : best(tasted.texture(), "やわらか");
        String taste = best(tasted.taste(), "バランス");
        String pairing = tasted.satiety() >= .65 ? "食べ応え" : tasted.fatG() > tasted.proteinG() ? "濃厚" : "軽め";
        double size = clamp(tasted.massG() / 25, 0, 1);
        double heat = 1 - Math.min(1, Math.abs(temp - 60) / 100);
        double liking = clamp(tasted.liking() * (.8 + .2 * heat) + (sauce > 0 && crust > 0 ? .08 : 0), 0, 1);
        return new Bite527(temp, texture, taste, pairing, liking, clamp(tasted.satiety() * size, 0, 1));
    }

    private static double[] coordinates(String action) {
        String[] fields = action.trim().split("\\s+");
        if (fields.length < 4 || fields.length > 6 || !List.of("bite","gnaw","spoon","pierce","pluck").contains(fields[0].toLowerCase(Locale.ROOT))) return null;
        try { return new double[]{Double.parseDouble(fields[1]), Double.parseDouble(fields[2]), Math.max(0, Double.parseDouble(fields[3]))}; }
        catch (NumberFormatException e) { return null; }
    }

    private static boolean intersects(CurryModel.Block b, double[] p) {
        double x = p[0], z = p[1], r = p[2];
        double dx = Math.max(Math.max(b.x() - x, 0), x - (b.x() + b.w() - 1));
        double dz = Math.max(Math.max(b.z() - z, 0), z - (b.z() + b.d() - 1));
        return dx * dx + dz * dz <= r * r;
    }

    private static String best(Map<String, Double> values, String fallback) {
        return values.entrySet().stream().max(Map.Entry.comparingByValue())
            .filter(e -> e.getValue() > 0).map(Map.Entry::getKey).orElse(fallback);
    }
    private static double clamp(double n, double min, double max) { return Math.max(min, Math.min(max, n)); }
}
