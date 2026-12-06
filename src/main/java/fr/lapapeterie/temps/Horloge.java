package fr.lapapeterie.temps;

import net.minecraft.world.level.Level;

/**
 * Horloge du monde et saisons.
 *
 * <p>L'<b>horloge</b> compte en ticks comme Minecraft (1000 = 1 h, 0 = 6 h 00), mais le soleil ne suit plus
 * l'horloge à vitesse fixe : le lever (horloge) est placé à l'instant Minecraft 0 et le coucher à 12000.
 * L'été le jour s'étire (soleil couché à 22 h), l'hiver il se raccourcit (18 h). Le {@code dayTime} du monde est
 * donc une version « déformée » de l'horloge, et chaque côté (serveur ou client) retrouve l'heure par
 * {@link #clockOf(long)}. Les autres mods doivent lire l'heure ici, jamais directement dans {@code getDayTime()}.
 */
public final class Horloge {
    private Horloge() {}

    /** Lever et coucher (en ticks d'horloge depuis 6 h, au jour {@code n}) : {xr, xs}. */
    static double[] sun(long n) {
        WorldCalendar.Config c = WorldCalendar.cfg;
        double f = Saison.summerFactor(n); // 1 au jour le plus long, 0 au plus court
        double rise = c.winterSunrise + (c.summerSunrise - c.winterSunrise) * f;
        double set = c.winterSunset + (c.summerSunset - c.winterSunset) * f;
        return new double[]{(rise - 6) * 1000, (set - 6) * 1000};
    }

    /** Instant du monde (dayTime, position du soleil) pour un instant d'horloge. */
    public static double dayTimeOf(double clock) {
        long n = Math.floorDiv((long) Math.floor(clock), 24000);
        if (clock < n * 24000 + sun(n)[0]) n--; // avant le lever : encore la nuit du jour précédent
        else if (clock >= (n + 1) * 24000 + sun(n + 1)[0]) n++; // après le lever du lendemain (lever avant 6 h)
        double[] s = sun(n);
        double u = clock - n * 24000 - s[0], d = s[1] - s[0], end = nightEnd(n, s);
        double y = u < d ? u / d * 12000 : 12000 + (u - d) / (end - d) * 12000;
        return n * 24000 + y;
    }

    /** Instant d'horloge correspondant à un instant du monde (inverse de {@link #dayTimeOf}). */
    public static double clockOf(double dayTime) {
        long n = Math.floorDiv((long) Math.floor(dayTime), 24000);
        double y = dayTime - n * 24000;
        double[] s = sun(n);
        double d = s[1] - s[0];
        double u = y < 12000 ? y / 12000 * d : d + (y - 12000) / 12000 * (nightEnd(n, s) - d);
        return n * 24000 + s[0] + u;
    }

    /** Fin de la nuit qui suit le jour {@code n} (lever du lendemain), comptée depuis le lever du jour {@code n}. */
    private static double nightEnd(long n, double[] s) {
        return 24000 + sun(n + 1)[0] - s[0];
    }

    /** Heure du jour (0–23) d'un instant du monde. */
    public static int hour(long dayTime) {
        return (int) (minuteOfDay(dayTime) / 60);
    }

    /** Minute de la journée (0–1439, 0 = minuit) d'un instant du monde. */
    public static int minuteOfDay(long dayTime) {
        double x = clockOf(dayTime) + 6000;
        return (int) Math.floorMod((long) Math.floor(x * 60 / 1000), 1440);
    }

    /** « 14:05 ». */
    public static String text(long dayTime) {
        int m = minuteOfDay(dayTime);
        return String.format("%02d:%02d", m / 60, m % 60);
    }

    public static String text(Level l) {
        return text(l.getDayTime());
    }

    /** « 6h30 » pour une heure décimale. */
    static String hhmm(double h) {
        int m = (int) Math.round(h * 60);
        return String.format("%dh%02d", m / 60 % 24, m % 60);
    }

    /** Heure du lever du soleil (minute de la journée, 0 = minuit) du jour contenant cet instant. */
    public static int sunriseMinute(long dayTime) {
        return (int) Math.round((sun(sunDay(dayTime))[0] / 1000 + 6) * 60);
    }

    /** Heure du coucher du soleil (minute de la journée, 0 = minuit) du jour contenant cet instant. */
    public static int sunsetMinute(long dayTime) {
        return (int) Math.round((sun(sunDay(dayTime))[1] / 1000 + 6) * 60) % 1440;
    }

    /** « 06:00 ». */
    public static String sunriseText(long dayTime) {
        int m = sunriseMinute(dayTime);
        return String.format("%02d:%02d", m / 60, m % 60);
    }

    /** « 22:00 ». */
    public static String sunsetText(long dayTime) {
        int m = sunsetMinute(dayTime);
        return String.format("%02d:%02d", m / 60, m % 60);
    }

    private static long sunDay(long dayTime) {
        return Math.floorDiv((long) Math.floor(clockOf(dayTime)), 24000);
    }

    /** Lever et coucher du jour contenant cet instant : « 6h00 – 22h00 ». */
    public static String sunText(long dayTime) {
        long n = Math.floorDiv((long) Math.floor(clockOf(dayTime)), 24000);
        double[] s = sun(n);
        return hhmm(s[0] / 1000 + 6) + " – " + hhmm(s[1] / 1000 + 6);
    }
}
