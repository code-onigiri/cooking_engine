package cooking.engine;

import java.io.*;
import java.util.*;

/** Deterministic, serializable player appetite state. */
public final class Diner520 {
    private static final int MAGIC = 0x44494e35, MAGIC_V2 = 0x44494e36, MAX_SAVE = 32768, MAX_FINGERPRINTS = 64;
    private double hunger = 55, fullness, kcal, proteinG, fatG, carbsG;
    private double likingTotal, freshnessTotal, bites;
    private double fatigue;
    private long seconds;
    private String lastTaste = "", lastPairing = "";
    private final LinkedHashMap<String, Double> tasteProfile = new LinkedHashMap<>();
    private final LinkedHashMap<String, Integer> meals = new LinkedHashMap<>();

    public Diner520() {}

    /** Advances hunger, digestion/fullness and fatigue recovery by elapsed game seconds. */
    public void advance(int elapsedSeconds) {
        if (elapsedSeconds < 0) throw new IllegalArgumentException("seconds must be nonnegative");
        seconds = Math.addExact(seconds, elapsedSeconds);
        hunger = clamp(hunger + elapsedSeconds / 3600.0 * 12, 0, 100);
        fullness = clamp(fullness - elapsedSeconds / 3600.0 * 18, 0, 100);
        fatigue = clamp(fatigue - elapsedSeconds / 3600.0 * 0.12, 0, 1);
    }

    /** Applies one actual Palate53 bite; freshness is the caller's storage freshness in 0..1. */
    public void eat(String fingerprint, Palate53.Result bite, double freshness) {
        if (fingerprint == null || fingerprint.isBlank() || fingerprint.length() > 96)
            throw new IllegalArgumentException("invalid fingerprint");
        Objects.requireNonNull(bite, "bite");
        if (!Double.isFinite(freshness) || freshness < 0 || freshness > 1)
            throw new IllegalArgumentException("freshness must be in 0..1");
        double[] values = {bite.kcal(), bite.proteinG(), bite.fatG(), bite.carbsG(), bite.satiety(), bite.liking()};
        for (double v : values) if (!Double.isFinite(v) || v < 0) throw new IllegalArgumentException("invalid bite value");
        if (bite.liking() > 1 || bite.satiety() > 1) throw new IllegalArgumentException("invalid bite value");
        int prior = meals.getOrDefault(fingerprint, 0);
        if (!meals.containsKey(fingerprint) && meals.size() == MAX_FINGERPRINTS) meals.remove(meals.keySet().iterator().next());
        meals.put(fingerprint, prior + 1);
        kcal += bite.kcal(); proteinG += bite.proteinG(); fatG += bite.fatG(); carbsG += bite.carbsG();
        String taste = dominant(bite.taste());
        lastPairing = pairingWith(lastTaste, taste, bite);
        lastTaste = taste;
        if (!taste.isEmpty()) tasteProfile.merge(taste, 1.0, Double::sum);
        likingTotal += feedback(bite) * (1-(prior==0?0:fatigue*.45)); freshnessTotal += freshness; bites++;
        double size=clamp(bite.massG()/25,0,1);
        double satiety = bite.satiety() * size * (0.65 + 0.35 * freshness);
        fullness = clamp(fullness + 30 * satiety, 0, 100);
        hunger = clamp(hunger - 24 * satiety, 0, 100);
        fatigue = clamp(fatigue + size*(prior == 0 ? -.08 : .13), 0, 1);
    }

    /** hunger/fullness are 0..100; cumulative macros are grams, kcal is kcal; liking/freshness 0..1. */
    public record Status(double hunger, double fullness, double kcal, double proteinG, double fatG, double carbsG,
                         double liking, double fatigue, double variety, double freshness, long seconds, long bites) {}

    /** Pairing and fatigue-adjusted feedback for the serving UI. */
    public String pairing(Palate53.Result bite) {
        Objects.requireNonNull(bite, "bite");
        return pairingWith(lastTaste, dominant(bite.taste()), bite);
    }

    public String lastPairing() { return lastPairing; }

    public Map<String, Double> tasteProfile() { return Map.copyOf(tasteProfile); }

    public double feedback(Palate53.Result bite) {
        Objects.requireNonNull(bite, "bite");
        String taste = dominant(bite.taste());
        double match = bite.tasteMatch() < 0 ? bite.liking() : bite.tasteMatch();
        if (lastTaste.equals("酸味") && bite.fatG() > bite.proteinG()) match += .1;
        if (!taste.isEmpty() && taste.equals(lastTaste)) match -= .08;
        if (!taste.isEmpty() && tasteProfile.getOrDefault(taste, 0.0) > 1) match -= .04;
        return clamp(match * (1 - fatigue * .45), 0, 1);
    }

    private static String dominant(Map<String, Double> tastes) {
        return tastes == null ? "" : tastes.entrySet().stream().max(Map.Entry.comparingByValue())
            .filter(e -> e.getValue() > 0).map(Map.Entry::getKey).orElse("");
    }

    private static String pairingWith(String previous, String next, Palate53.Result bite) {
        if (previous.equals(next) && !next.isEmpty()) return "同じ味が続く";
        if (previous.equals("酸味") && (next.equals("脂") || bite.fatG() > bite.proteinG())) return "酸味が濃厚さを引き締める";
        if (previous.equals("脂") && next.equals("酸味")) return "酸味が濃厚さを引き締める";
        if (previous.equals("香辛料") && next.equals("甘味")) return "甘味が辛さを和らげる";
        return bite.satiety() >= .65 ? "食べ応え" : bite.fatG() > bite.proteinG() ? "濃厚" : "軽め";
    }

    public Status status() {
        int unique = meals.size();
        double variety = unique == 0 ? 0 : unique / (double) Math.max(1, meals.values().stream().mapToInt(Integer::intValue).sum());
        return new Status(hunger, fullness, kcal, proteinG, fatG, carbsG,
            bites == 0 ? .5 : likingTotal / bites, fatigue, variety,
            bites == 0 ? 1 : freshnessTotal / bites, seconds, (long) bites);
    }

    /** Compact binary state encoded as URL-safe base64. */
    public String save() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeInt(MAGIC_V2); out.writeDouble(hunger); out.writeDouble(fullness);
            out.writeDouble(kcal); out.writeDouble(proteinG); out.writeDouble(fatG); out.writeDouble(carbsG);
            out.writeDouble(likingTotal); out.writeDouble(freshnessTotal); out.writeDouble(bites); out.writeDouble(fatigue); out.writeLong(seconds);
            out.writeInt(meals.size());
            for (var e : meals.entrySet()) { out.writeUTF(e.getKey()); out.writeInt(e.getValue()); }
            out.writeUTF(lastTaste); out.writeUTF(lastPairing);
            out.writeInt(tasteProfile.size());
            for (var e : tasteProfile.entrySet()) { out.writeUTF(e.getKey()); out.writeDouble(e.getValue()); }
            out.flush();
            if (bytes.size() > MAX_SAVE) throw new IllegalStateException("saved state too large");
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
        } catch (IOException e) { throw new IllegalStateException(e); }
    }

    public static Diner520 load(String saved) {
        if (saved == null || saved.length() > MAX_SAVE) throw new IllegalArgumentException("invalid saved state size");
        try {
            byte[] data = Base64.getUrlDecoder().decode(saved);
            if (data.length > MAX_SAVE) throw new IllegalArgumentException("saved state too large");
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
            int magic = in.readInt();
            if (magic != MAGIC && magic != MAGIC_V2) throw new IllegalArgumentException("invalid diner state");
            Diner520 d = new Diner520();
            d.hunger = in.readDouble(); d.fullness = in.readDouble(); d.kcal = in.readDouble();
            d.proteinG = in.readDouble(); d.fatG = in.readDouble(); d.carbsG = in.readDouble();
            d.likingTotal = in.readDouble(); d.freshnessTotal = in.readDouble(); d.bites = in.readDouble();
            d.fatigue = in.readDouble(); d.seconds = in.readLong();
            int n = in.readInt();
            if (n < 0 || n > MAX_FINGERPRINTS) throw new IllegalArgumentException("invalid meal count");
            for (int i = 0; i < n; i++) {
                String key = in.readUTF(); int count = in.readInt();
                if (key.isBlank() || key.length()>96 || count < 1 || count>d.bites || d.meals.put(key, count) != null) throw new IllegalArgumentException("invalid meal entry");
            }
            if (magic == MAGIC_V2) {
                d.lastTaste = in.readUTF(); d.lastPairing = in.readUTF();
                int profileSize = in.readInt();
                if (profileSize < 0 || profileSize > Palate53.TASTE_KEYS.size()) throw new IllegalArgumentException("invalid taste profile");
                for (int i = 0; i < profileSize; i++) {
                    String key = in.readUTF(); double value = in.readDouble();
                    if (!Palate53.TASTE_KEYS.contains(key) || !Double.isFinite(value) || value < 0 || d.tasteProfile.put(key, value) != null)
                        throw new IllegalArgumentException("invalid taste profile");
                }
            }
            if (in.available() != 0 || d.seconds < 0 || !valid(d)) throw new IllegalArgumentException("invalid diner state");
            return d;
        } catch (IOException | IllegalArgumentException e) { throw new IllegalArgumentException("invalid diner state", e); }
    }

    private static boolean valid(Diner520 d) {
        double[] v = {d.hunger, d.fullness, d.kcal, d.proteinG, d.fatG, d.carbsG, d.likingTotal, d.freshnessTotal, d.bites, d.fatigue};
        for (double x : v) if (!Double.isFinite(x) || x < 0) return false;
        return d.seconds<=(1L<<52) && d.bites==Math.rint(d.bites) && d.bites<=100_000_000
            && (d.lastTaste.isEmpty() || Palate53.TASTE_KEYS.contains(d.lastTaste))
            && d.meals.values().stream().mapToLong(Integer::longValue).sum()<=d.bites
            && d.tasteProfile.values().stream().allMatch(value -> Double.isFinite(value) && value >= 0)
            && d.tasteProfile.values().stream().mapToDouble(Double::doubleValue).sum()<=d.bites
            && d.hunger <= 100 && d.fullness <= 100 && d.fatigue <= 1 && d.likingTotal <= d.bites && d.freshnessTotal <= d.bites;
    }
    private static double clamp(double x, double lo, double hi) { return Math.max(lo, Math.min(hi, x)); }
}
