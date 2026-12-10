package fr.lapapeterie.temps;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.ServerLevelData;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Météo planifiée par Temps : une suite de périodes (beau temps, pluie, orage) tirées au sort selon la saison,
 * connue environ 16 jours à l'avance. Le cycle météo de Minecraft est coupé ; Temps applique la période en cours.
 * Un /weather (ou tout autre mod qui change la météo) remplace la période en cours et les prévisions sont
 * recalculées à partir de sa fin.
 */
final class MeteoServeur {
    /** Horizon des prévisions (ticks d'horloge). */
    private static final double HORIZON = 16 * 24000;
    private static final Random RND = new Random();

    private static Path file;
    private static boolean lastRain, lastThunder;
    private static boolean applied;

    private MeteoServeur() {}

    static void start(MinecraftServer s) {
        file = s.getWorldPath(LevelResource.ROOT).resolve("lapapeterie_temps_meteo.dat");
        List<Prevision> l = List.of();
        try {
            if (Files.exists(file)) l = Meteo.fromTag(NbtIo.readCompressed(file.toFile()).getList("p", Tag.TAG_COMPOUND));
        } catch (Exception e) {
            LaPapeterieTemps.LOGGER.warn("Temps : prévisions météo illisibles", e);
        }
        Meteo.previsions = l;
        applied = false;
    }

    static void stop() {
        save();
        file = null;
        Meteo.previsions = List.of();
    }

    private static void save() {
        if (file == null) return;
        try {
            CompoundTag t = new CompoundTag();
            t.put("p", Meteo.toTag(Meteo.previsions));
            NbtIo.writeCompressed(t, file.toFile());
        } catch (Exception e) {
            LaPapeterieTemps.LOGGER.warn("Temps : écriture des prévisions météo impossible", e);
        }
    }

    /** À chaque tick serveur, après l'avance de l'horloge. {@code speed} : ticks d'horloge par tick réel. */
    static void tick(MinecraftServer s, double clock, double speed) {
        if (!WorldCalendar.cfg.weatherForecast) return;
        ServerLevel lv = s.overworld();
        GameRules.BooleanValue cycle = lv.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE);
        if (cycle.get()) cycle.set(false, s); // c'est Temps qui décide de la météo
        // Drapeaux demandés (pas lv.isRaining() : le niveau de pluie monte progressivement, faux écart).
        ServerLevelData d = s.getWorldData().overworldData();

        List<Prevision> l = new ArrayList<>(Meteo.previsions);
        boolean changed = false;

        // Météo changée par quelqu'un d'autre (/weather, mod…) : elle devient la période en cours.
        int clear = d.getClearWeatherTime(), rain = d.getRainTime();
        boolean extern = clear > 0 || rain > 0
                || applied && (d.isRaining() != lastRain || d.isThundering() != lastThunder);
        if (extern) {
            Prevision.Type t = d.isThundering() ? Prevision.Type.ORAGE : d.isRaining() ? Prevision.Type.PLUIE : Prevision.Type.CLAIR;
            int ticks = t == Prevision.Type.CLAIR ? clear : rain;
            double len = ticks > 0 ? ticks * Math.max(speed, 1e-6) : duration(t, clock);
            l.clear();
            l.add(new Prevision(t, clock, clock + Math.max(len, 100)));
            changed = true;
        }

        // Périodes terminées, puis prévisions prolongées jusqu'à l'horizon.
        while (!l.isEmpty() && l.get(0).end() <= clock) {
            l.remove(0);
            changed = true;
        }
        if (l.isEmpty()) {
            Prevision.Type t = d.isThundering() ? Prevision.Type.ORAGE : d.isRaining() ? Prevision.Type.PLUIE : Prevision.Type.CLAIR;
            l.add(new Prevision(t, clock, clock + duration(t, clock)));
            changed = true;
        }
        while (l.get(l.size() - 1).end() < clock + HORIZON) {
            Prevision last = l.get(l.size() - 1);
            Prevision.Type t = next(last.type(), last.end());
            l.add(new Prevision(t, last.end(), last.end() + duration(t, last.end())));
            changed = true;
        }

        // Application de la période en cours (le compteur vanilla reste à 0 : un écart signale un /weather).
        Prevision cur = l.get(0).start() <= clock ? l.get(0) : null;
        boolean wantRain = cur != null && cur.type() != Prevision.Type.CLAIR, wantThunder = cur != null && cur.type() == Prevision.Type.ORAGE;
        if (extern || d.isRaining() != wantRain || d.isThundering() != wantThunder) {
            lv.setWeatherParameters(0, 0, wantRain, wantThunder);
        }
        lastRain = wantRain;
        lastThunder = wantThunder;
        applied = true;

        if (changed) {
            Meteo.previsions = List.copyOf(l);
            save();
            Reseau.sendAll();
        }
    }

    /** Type de la période suivante : après le beau temps vient la pluie ou l'orage, sinon le beau temps. */
    private static Prevision.Type next(Prevision.Type prev, double at) {
        if (prev != Prevision.Type.CLAIR) return Prevision.Type.CLAIR;
        return RND.nextDouble() < table(at)[4] ? Prevision.Type.ORAGE : Prevision.Type.PLUIE;
    }

    /** Durée tirée au sort (ticks d'horloge) pour une période commençant à {@code at}. */
    private static double duration(Prevision.Type t, double at) {
        double[] k = table(at);
        double h = t == Prevision.Type.CLAIR ? k[0] + RND.nextDouble() * (k[1] - k[0])
                : t == Prevision.Type.PLUIE ? k[2] + RND.nextDouble() * (k[3] - k[2])
                : 1 + RND.nextDouble() * 2; // orage : 1 à 3 h
        return h * 1000;
    }

    /** Par saison (heures de jeu) : beau temps min/max, pluie min/max, probabilité qu'une averse soit un orage. */
    private static double[] table(double at) {
        Saison s = Saison.ofDay(WorldCalendar.dayOf(Math.round(Horloge.dayTimeOf(at))));
        return switch (s) {
            case ETE -> new double[]{18, 60, 1, 4, 0.35};
            case PRINTEMPS -> new double[]{10, 36, 2, 6, 0.15};
            case AUTOMNE -> new double[]{8, 30, 3, 10, 0.10};
            case HIVER -> new double[]{10, 40, 4, 12, 0.02};
        };
    }
}
