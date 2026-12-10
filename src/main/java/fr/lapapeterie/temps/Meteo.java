package fr.lapapeterie.temps;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Météo commune aux mods : température qui suit l'heure ET la saison, et état du ciel. */
public final class Meteo {
    private Meteo() {}

    // ------------------------------------------------------------ prévisions (planifiées par le serveur, synchronisées aux clients)

    static volatile java.util.List<Prevision> previsions = java.util.List.of();

    /** Toutes les prévisions connues, de la période en cours à environ 16 jours plus tard, dans l'ordre. */
    public static java.util.List<Prevision> previsions() {
        return previsions;
    }

    /** Période en cours à cet instant du monde (null si inconnue). */
    public static Prevision actuelle(long dayTime) {
        double c = Horloge.clockOf(dayTime);
        for (Prevision p : previsions) if (p.start() <= c && c < p.end()) return p;
        return null;
    }

    /** Prochaine période de ce type qui commence après cet instant (null si aucune de prévue). */
    public static Prevision prochaine(long dayTime, Prevision.Type type) {
        double c = Horloge.clockOf(dayTime);
        for (Prevision p : previsions) if (p.type() == type && p.start() > c) return p;
        return null;
    }

    /** Prochaine pluie ou orage qui commence après cet instant. */
    public static Prevision prochainePluie(long dayTime) {
        double c = Horloge.clockOf(dayTime);
        for (Prevision p : previsions) if (p.type() != Prevision.Type.CLAIR && p.start() > c) return p;
        return null;
    }

    /** Météo prévue à un instant du monde (ex. dans 3 h : Horloge.dayTimeOf(Horloge.clockOf(dt) + 3000)). */
    public static Prevision.Type typeA(long dayTime) {
        double c = Horloge.clockOf(dayTime);
        for (Prevision p : previsions) if (p.start() <= c && c < p.end()) return p.type();
        return null;
    }

    static net.minecraft.nbt.ListTag toTag(java.util.List<Prevision> l) {
        net.minecraft.nbt.ListTag t = new net.minecraft.nbt.ListTag();
        for (Prevision p : l) {
            net.minecraft.nbt.CompoundTag c = new net.minecraft.nbt.CompoundTag();
            c.putByte("t", (byte) p.type().ordinal());
            c.putDouble("a", p.start());
            c.putDouble("b", p.end());
            t.add(c);
        }
        return t;
    }

    static java.util.List<Prevision> fromTag(net.minecraft.nbt.ListTag t) {
        java.util.List<Prevision> l = new java.util.ArrayList<>();
        Prevision.Type[] ty = Prevision.Type.values();
        for (int i = 0; i < t.size(); i++) {
            net.minecraft.nbt.CompoundTag c = t.getCompound(i);
            l.add(new Prevision(ty[Math.floorMod(c.getByte("t"), ty.length)], c.getDouble("a"), c.getDouble("b")));
        }
        return java.util.List.copyOf(l);
    }

    /**
     * Température (°C) pour une base de lieu (moyenne annuelle) : +/- {@code seasonAmp} entre été et hiver,
     * +/- 5 °C entre 15 h et 3 h, -3 °C sous la pluie.
     */
    public static int temperature(int base, long dayTime, boolean rain) {
        double f = Saison.summerFactor(WorldCalendar.dayOf(dayTime));
        double hour = Horloge.minuteOfDay(dayTime) / 60.0;
        double curve = Math.cos((hour - 15) / 24.0 * 2 * Math.PI); // 1 à 15 h, -1 à 3 h
        return (int) Math.round(base + (f * 2 - 1) * WorldCalendar.cfg.seasonTempAmplitude + curve * 5 - (rain ? 3 : 0));
    }

    /** Température à une position, base tirée du biome. */
    public static int temperature(Level l, BlockPos pos) {
        int base = Math.round(l.getBiome(pos).value().getBaseTemperature() * 20 - 2);
        int t = temperature(base, l.getDayTime(), l.isRaining());
        return snow(l, pos) ? Math.min(t, 1) : t;
    }

    public static boolean snow(Level l, BlockPos pos) {
        return l.isRaining() && l.getBiome(pos).value().coldEnoughToSnow(pos);
    }

    /** Jour au sens du soleil (entre lever et coucher de la saison). */
    public static boolean isDay(Level l) {
        return Math.floorMod(l.getDayTime(), 24000) < 12000;
    }

    /** « Orageux », « Neige », « Pluie », « Nuit claire » ou « Ensoleillé ». */
    public static String ciel(Level l, BlockPos pos) {
        return l.isThundering() ? "Orageux" : snow(l, pos) ? "Neige" : l.isRaining() ? "Pluie" : isDay(l) ? "Ensoleillé" : "Nuit claire";
    }
}
