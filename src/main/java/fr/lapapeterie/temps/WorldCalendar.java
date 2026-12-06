package fr.lapapeterie.temps;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Calendrier du monde, le même pour tous les joueurs et tous les mods La Papeterie.
 * Un jour du calendrier = un tour d'horloge (voir {@link Horloge}) ; le jour change à minuit.
 * Réglable dans config/lapapeterie-temps.json. Le serveur fait foi et envoie ses réglages aux clients.
 *
 * <p>Repris de MinePhone (même API) : les instants passés en paramètre sont des {@code getDayTime()} du monde.
 */
public final class WorldCalendar {
    /** Réglages (sérialisés en JSON). */
    public static final class Config {
        // ---- calendrier
        public int startYear = 2010;
        public int monthsPerYear = 12;
        public int daysPerMonth = 30;
        /** Jour de la semaine du tout premier jour du monde (0 = premier nom de la liste). */
        public int firstWeekday = 0;
        /** Décalage en jours (réglé par /temps date set) : permet de choisir la date du jour. */
        public long offsetDays = 0;
        /** Annoncer la nouvelle date dans le chat à chaque nouveau jour. */
        public boolean announce = true;
        public String[] months = {"Janvier", "Février", "Mars", "Avril", "Mai", "Juin", "Juillet", "Août",
                "Septembre", "Octobre", "Novembre", "Décembre"};
        public String[] weekdays = {"Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche"};

        // ---- durée des journées et saisons
        /** Durée réelle (minutes) d'une journée complète de 24 h dans le jeu. Minecraft de base : 20. */
        public double dayLengthMinutes = 72;
        /** Temps arrêté. */
        public boolean paused = false;
        /** Lever et coucher du soleil (heures, ex. 8.5 = 8 h 30) au jour le plus long… */
        public double summerSunrise = 6.0, summerSunset = 22.0;
        /** … et au jour le plus court. Entre les deux, la durée du jour varie doucement au fil de l'année. */
        public double winterSunrise = 8.5, winterSunset = 18.0;
        /** Date du jour le plus long (jour, mois). Le plus court est six mois plus tard. */
        public int summerDay = 21, summerMonth = 6;
        /** Écart de température (°C) entre la moyenne et le plein été / plein hiver. */
        public double seasonTempAmplitude = 8;
        /** En hiver, la pluie des biomes tempérés s'affiche en neige (sans neige ni glace au sol). */
        public boolean winterSnow = true;
        /** Météo planifiée par Temps selon la saison, avec prévisions (coupe le cycle météo de Minecraft). */
        public boolean weatherForecast = true;
    }

    public record Date(int year, int month, int day, int weekday, long index) {
        /** Mois de 1 à monthsPerYear, jour de 1 à daysPerMonth. */
        public String monthName() {
            return WorldCalendar.monthName(month);
        }

        public String weekdayName() {
            String[] w = cfg.weekdays;
            return w.length == 0 ? "" : w[Math.floorMod(weekday, w.length)];
        }

        /** « Mardi 22 Mars 2010 ». */
        public String full() {
            return weekdayName() + " " + day + " " + monthName() + " " + year;
        }

        /** « Mar. 22 Mars ». */
        public String shortText() {
            String w = weekdayName();
            return (w.length() > 3 ? w.substring(0, 3) + "." : w) + " " + day + " " + monthName();
        }

        /** « 22/03/2010 ». */
        public String numeric() {
            return String.format("%02d/%02d/%d", day, month, year);
        }
    }

    public static volatile Config cfg = new Config();

    /**
     * Chronologie heure réelle → instant du monde, relevée par le serveur : un point d'ancrage à chaque changement
     * de vitesse du temps (/time set, serveur éteint…). Sert à dater un horodatage réel sans supposer 20 ticks par
     * seconde, pour qu'une date enregistrée ne bouge plus.
     */
    public static volatile long[][] timeline = {new long[0], new long[0]};

    /** Instant du monde (getDayTime) à l'heure réelle {@code ts}, l'instant actuel étant {@code nowGt}. */
    public static long gameTimeAt(long ts, long nowGt) {
        long now = System.currentTimeMillis();
        long[][] tl = timeline;
        long[] t = tl[0], g = tl[1];
        int n = Math.min(t.length, g.length);
        if (n == 0) return Math.max(0, nowGt - Math.max(0, now - ts) / 50);
        if (ts >= t[n - 1]) { // après le dernier relevé : entre lui et maintenant
            if (now <= t[n - 1] || ts >= now) return Math.max(0, nowGt - Math.max(0, now - ts) / 50);
            return Math.max(0, g[n - 1] + Math.round((double) (ts - t[n - 1]) * (nowGt - g[n - 1]) / (now - t[n - 1])));
        }
        if (ts <= t[0]) return Math.max(0, g[0] - (t[0] - ts) / 50); // avant le premier relevé : 20 ticks/s
        int i = java.util.Arrays.binarySearch(t, 0, n, ts);
        if (i >= 0) return g[i];
        i = -i - 2; // t[i] < ts < t[i + 1]
        return g[i] + Math.round((double) (ts - t[i]) * (g[i + 1] - g[i]) / Math.max(1, t[i + 1] - t[i]));
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private WorldCalendar() {}

    public static int daysPerWeek() {
        return Math.max(1, cfg.weekdays.length);
    }

    public static int daysPerYear() {
        return Math.max(1, cfg.monthsPerYear) * Math.max(1, cfg.daysPerMonth);
    }

    public static String monthName(int month) {
        return month >= 1 && month <= cfg.months.length ? cfg.months[month - 1] : "Mois " + month;
    }

    /** Date d'un numéro de jour du monde (0 = premier jour). */
    public static Date of(long worldDay) {
        long idx = worldDay + cfg.offsetDays;
        int dpm = Math.max(1, cfg.daysPerMonth), dpy = daysPerYear();
        long y = Math.floorDiv(idx, dpy);
        int inYear = (int) Math.floorMod(idx, dpy);
        return new Date((int) (cfg.startYear + y), inYear / dpm + 1, inYear % dpm + 1,
                (int) Math.floorMod(idx + cfg.firstWeekday, daysPerWeek()), idx);
    }

    /** Le jour change à minuit et non au lever du soleil. */
    public static final long DAY_SHIFT = 6000;

    /** Numéro du jour d'un instant du monde (getDayTime) : un nouveau jour commence à minuit (horloge). */
    public static long dayOf(long dayTime) {
        return Math.floorDiv((long) Math.floor(Horloge.clockOf(dayTime)) + DAY_SHIFT, 24000);
    }

    /** Date d'un instant du monde (getDayTime). */
    public static Date ofTime(long dayTime) {
        return of(dayOf(dayTime));
    }

    public static Date today(Level l) {
        return l == null ? of(0) : ofTime(l.getDayTime());
    }

    /** Numéro de jour du monde (sans décalage) correspondant à une date. */
    public static long dayIndexOf(int day, int month, int year) {
        return (long) (year - cfg.startYear) * daysPerYear() + (long) (month - 1) * Math.max(1, cfg.daysPerMonth) + (day - 1);
    }

    // ------------------------------------------------------------ fichier & réseau

    /** Dossier config/ du jeu, donné par le loader (Forge ou Fabric) au démarrage. */
    public static Path configDir = Path.of("config");

    private static Path file() {
        return configDir.resolve("lapapeterie-temps.json");
    }

    public static void load() {
        try {
            Path f = file();
            // Première fois : on reprend le calendrier de MinePhone s'il existe (même format).
            if (!Files.exists(f)) f = configDir.resolve("minephone-calendrier.json");
            if (Files.exists(f)) {
                Config c = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Config.class);
                if (c != null) cfg = sane(c);
            }
            save();
        } catch (Exception e) {
            LaPapeterieTemps.LOGGER.warn("Temps : fichier de réglages illisible, valeurs par défaut", e);
        }
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(cfg), StandardCharsets.UTF_8);
        } catch (Exception e) {
            LaPapeterieTemps.LOGGER.warn("Temps : écriture des réglages impossible", e);
        }
    }

    private static Config sane(Config c) {
        Config d = new Config();
        c.monthsPerYear = Math.max(1, Math.min(1000, c.monthsPerYear));
        c.daysPerMonth = Math.max(1, Math.min(10000, c.daysPerMonth));
        if (c.months == null) c.months = new String[0];
        if (c.weekdays == null || c.weekdays.length == 0) c.weekdays = d.weekdays;
        if (!(c.dayLengthMinutes >= 1)) c.dayLengthMinutes = d.dayLengthMinutes; // gère aussi NaN / champ absent
        c.dayLengthMinutes = Math.min(10000, c.dayLengthMinutes);
        if (!validSun(c.summerSunrise, c.summerSunset)) { c.summerSunrise = d.summerSunrise; c.summerSunset = d.summerSunset; }
        if (!validSun(c.winterSunrise, c.winterSunset)) { c.winterSunrise = d.winterSunrise; c.winterSunset = d.winterSunset; }
        if (!(c.seasonTempAmplitude >= 0 && c.seasonTempAmplitude <= 50)) c.seasonTempAmplitude = d.seasonTempAmplitude;
        if (c.summerMonth < 1 || c.summerMonth > c.monthsPerYear) c.summerMonth = Math.min(d.summerMonth, c.monthsPerYear);
        if (c.summerDay < 1 || c.summerDay > c.daysPerMonth) c.summerDay = Math.min(d.summerDay, c.daysPerMonth);
        return c;
    }

    /** Lever entre 0 h et midi, coucher entre midi et minuit, au moins 1 h de jour et 1 h de nuit. */
    private static boolean validSun(double rise, double set) {
        return rise >= 0 && rise < 12 && set > 12 && set <= 24 && set - rise >= 1 && set - rise <= 23;
    }

    public static CompoundTag toTag() {
        Config c = cfg;
        CompoundTag t = new CompoundTag();
        t.putInt("y", c.startYear);
        t.putInt("mpy", c.monthsPerYear);
        t.putInt("dpm", c.daysPerMonth);
        t.putInt("fw", c.firstWeekday);
        t.putLong("off", c.offsetDays);
        ListTag m = new ListTag(), w = new ListTag();
        for (String s : c.months) m.add(StringTag.valueOf(s));
        for (String s : c.weekdays) w.add(StringTag.valueOf(s));
        t.put("m", m);
        t.put("w", w);
        t.putDouble("len", c.dayLengthMinutes);
        t.putBoolean("pause", c.paused);
        t.putDouble("sr", c.summerSunrise);
        t.putDouble("ss", c.summerSunset);
        t.putDouble("wr", c.winterSunrise);
        t.putDouble("ws", c.winterSunset);
        t.putInt("sd", c.summerDay);
        t.putInt("sm", c.summerMonth);
        t.putDouble("amp", c.seasonTempAmplitude);
        t.putBoolean("snow", c.winterSnow);
        t.putBoolean("fcOn", c.weatherForecast);
        long[][] tl = timeline;
        t.put("fc", Meteo.toTag(Meteo.previsions));
        t.putLongArray("tlt", tl[0]);
        t.putLongArray("tlg", tl[1]);
        return t;
    }

    /** Côté client : réglages reçus du serveur. */
    public static void fromTag(CompoundTag t) {
        Config c = new Config();
        c.startYear = t.getInt("y");
        c.monthsPerYear = t.getInt("mpy");
        c.daysPerMonth = t.getInt("dpm");
        c.firstWeekday = t.getInt("fw");
        c.offsetDays = t.getLong("off");
        ListTag m = t.getList("m", Tag.TAG_STRING), w = t.getList("w", Tag.TAG_STRING);
        c.months = new String[m.size()];
        for (int i = 0; i < m.size(); i++) c.months[i] = m.getString(i);
        c.weekdays = new String[w.size()];
        for (int i = 0; i < w.size(); i++) c.weekdays[i] = w.getString(i);
        c.dayLengthMinutes = t.getDouble("len");
        c.paused = t.getBoolean("pause");
        c.summerSunrise = t.getDouble("sr");
        c.summerSunset = t.getDouble("ss");
        c.winterSunrise = t.getDouble("wr");
        c.winterSunset = t.getDouble("ws");
        c.summerDay = t.getInt("sd");
        c.summerMonth = t.getInt("sm");
        c.seasonTempAmplitude = t.getDouble("amp");
        c.winterSnow = t.getBoolean("snow");
        c.weatherForecast = t.getBoolean("fcOn");
        cfg = sane(c);
        if (t.contains("fc")) Meteo.previsions = Meteo.fromTag(t.getList("fc", Tag.TAG_COMPOUND));
        if (t.contains("tlt")) timeline = new long[][]{t.getLongArray("tlt"), t.getLongArray("tlg")};
    }
}
