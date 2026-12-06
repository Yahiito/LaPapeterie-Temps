package fr.lapapeterie.temps;

/**
 * Saisons, bornées par les solstices et les équinoxes du calendrier : le solstice d'été est réglé dans la config
 * (21 juin par défaut), l'équinoxe d'automne tombe un quart d'année plus tard, le solstice d'hiver une demi-année
 * plus tard, l'équinoxe de printemps trois quarts d'année plus tard.
 */
public enum Saison {
    PRINTEMPS("Printemps"), ETE("Été"), AUTOMNE("Automne"), HIVER("Hiver");

    public final String nom;

    Saison(String nom) {
        this.nom = nom;
    }

    /** Jours écoulés depuis le solstice d'été (0 à daysPerYear - 1) pour un numéro de jour du monde. */
    static long sinceSummer(long worldDay) {
        WorldCalendar.Config c = WorldCalendar.cfg;
        int dpy = WorldCalendar.daysPerYear();
        long doy = Math.floorMod(WorldCalendar.of(worldDay).index(), dpy);
        long summer = (long) (c.summerMonth - 1) * Math.max(1, c.daysPerMonth) + (c.summerDay - 1);
        return Math.floorMod(doy - summer, dpy);
    }

    /** Saison d'un numéro de jour du monde. */
    public static Saison ofDay(long worldDay) {
        int q = (int) (sinceSummer(worldDay) * 4 / WorldCalendar.daysPerYear());
        return new Saison[]{ETE, AUTOMNE, HIVER, PRINTEMPS}[q];
    }

    /** Saison d'un instant du monde (getDayTime). */
    public static Saison of(long dayTime) {
        return ofDay(WorldCalendar.dayOf(dayTime));
    }

    /** 1 au solstice d'été, 0 au solstice d'hiver, 0,5 aux équinoxes (variation douce). */
    public static double summerFactor(long worldDay) {
        return (1 + Math.cos(2 * Math.PI * sinceSummer(worldDay) / WorldCalendar.daysPerYear())) / 2;
    }
}
