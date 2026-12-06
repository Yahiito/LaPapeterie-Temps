package fr.lapapeterie.temps;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Météo commune aux mods : température qui suit l'heure ET la saison, et état du ciel. */
public final class Meteo {
    private Meteo() {}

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
