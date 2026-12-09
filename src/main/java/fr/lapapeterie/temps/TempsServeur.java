package fr.lapapeterie.temps;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;

/** Côté serveur : avance de l'horloge, sommeil, annonce du nouveau jour, chronologie, commandes. */
public final class TempsServeur {
    /** Horloge (ticks, 0 = 6 h) et dernier dayTime écrit : un autre écart veut dire /time set, /time add… */
    private static double clock;
    private static long lastWritten = Long.MIN_VALUE;
    private static long lastDay = Long.MIN_VALUE;

    private static Path tlFile;
    private static final int TL_MAX = 4096;
    /** Écart toléré (ticks) avant de poser un nouveau point d'ancrage dans la chronologie. */
    private static final long TL_TOL = 40;

    private TempsServeur() {}

    // ------------------------------------------------------------ cycle de vie

    static void start(MinecraftServer s) {
        WorldCalendar.load();
        lastWritten = Long.MIN_VALUE;
        lastDay = Long.MIN_VALUE;
        Path root = s.getWorldPath(LevelResource.ROOT);
        tlFile = root.resolve("lapapeterie_temps_timeline.dat");
        long[][] tl = {new long[0], new long[0]};
        try {
            Path f = Files.exists(tlFile) ? tlFile : root.resolve("minephone_timeline.dat"); // reprise de MinePhone
            if (Files.exists(f)) {
                CompoundTag t = NbtIo.readCompressed(f.toFile());
                tl = new long[][]{t.getLongArray("t"), t.getLongArray("g")};
            }
        } catch (Exception e) {
            LaPapeterieTemps.LOGGER.warn("Temps : chronologie illisible", e);
        }
        WorldCalendar.timeline = tl;
        MeteoServeur.start(s);
    }

    static void stop() {
        saveTimeline();
        MeteoServeur.stop();
        tlFile = null;
    }

    private static void saveTimeline() {
        if (tlFile == null) return;
        try {
            CompoundTag t = new CompoundTag();
            long[][] tl = WorldCalendar.timeline;
            t.putLongArray("t", tl[0]);
            t.putLongArray("g", tl[1]);
            NbtIo.writeCompressed(t, tlFile.toFile());
        } catch (Exception e) {
            LaPapeterieTemps.LOGGER.warn("Temps : écriture de la chronologie impossible", e);
        }
    }

    // ------------------------------------------------------------ tick

    /** Début de tick serveur, avant celui des mondes (le réveil des joueurs se fait juste après, par Minecraft). */
    static void tick(MinecraftServer s) {
        ServerLevel lv = s.overworld();
        GameRules.BooleanValue cycle = lv.getGameRules().getRule(GameRules.RULE_DAYLIGHT);
        if (cycle.get()) cycle.set(false, s); // c'est ce mod qui fait avancer le temps

        long dt = lv.getDayTime();
        if (dt != lastWritten) clock = Horloge.clockOf(dt); // démarrage, /time set, /time add…
        WorldCalendar.Config c = WorldCalendar.cfg;
        if (enoughSleeping(lv)) clock = nextSunrise(clock);
        else if (!c.paused) clock += 24000.0 / (c.dayLengthMinutes * 1200);
        long fwd = Math.round(Horloge.dayTimeOf(clock));
        long nd = fwd < dt && dt - fwd < 200 ? dt : fwd; // pas de petit recul du soleil d'un jour à l'autre
        if (nd != dt) lv.setDayTime(nd);
        lastWritten = nd;
        MeteoServeur.tick(s, clock, c.paused ? 0 : 24000.0 / (c.dayLengthMinutes * 1200));

        if (s.getTickCount() % 20 != 0) return;
        if (s.getTickCount() % 400 == 0) sample(s);
        if (s.getTickCount() % 6000 == 0) saveTimeline();
        long day = WorldCalendar.dayOf(nd);
        if (lastDay != Long.MIN_VALUE && day != lastDay && c.announce) {
            var d = WorldCalendar.of(day);
            String extra = d.day() == 1 ? (d.month() == 1 ? " §6— Bonne année " + d.year() + " !" : " §7— Nouveau mois") : "";
            s.getPlayerList().broadcastSystemMessage(Component.literal("§b📅 " + d.full() + extra), false);
        }
        lastDay = day;
    }

    /** Même règle que Minecraft (gamerule playersSleepingPercentage), qui ne saute plus la nuit sans doDaylightCycle. */
    private static boolean enoughSleeping(ServerLevel lv) {
        int pct = lv.getGameRules().getInt(GameRules.RULE_PLAYERS_SLEEPING_PERCENTAGE);
        if (pct > 100) return false;
        int n = 0, asleep = 0;
        for (ServerPlayer p : lv.players()) {
            if (p.isSpectator()) continue;
            n++;
            if (p.isSleepingLongEnough()) asleep++;
        }
        return n > 0 && asleep > 0 && asleep >= Math.max(1, (int) Math.ceil(n * pct / 100.0));
    }

    /** Prochain lever du soleil après cet instant d'horloge. */
    static double nextSunrise(double clk) {
        long n = Math.floorDiv((long) Math.floor(clk), 24000);
        double r = n * 24000 + Horloge.sun(n)[0];
        if (r <= clk) r = (n + 1) * 24000 + Horloge.sun(n + 1)[0];
        return r;
    }

    /** Place l'horloge et le soleil à un instant d'horloge. */
    private static void setClock(MinecraftServer s, double clk) {
        clock = clk;
        long nd = Math.round(Horloge.dayTimeOf(clk));
        s.overworld().setDayTime(nd);
        lastWritten = nd;
    }

    /** Relève (heure réelle, instant du monde) ; prolonge le dernier segment tant que la vitesse du temps ne change pas. */
    private static void sample(MinecraftServer s) {
        long ts = System.currentTimeMillis(), gt = s.overworld().getDayTime();
        long[][] tl = WorldCalendar.timeline;
        long[] t = tl[0], g = tl[1];
        int n = t.length;
        if (n > 0 && ts <= t[n - 1]) return; // horloge réelle reculée : on garde l'existant
        if (n >= 2 && gt >= g[n - 1]) {
            long pred = g[n - 2] + Math.round((double) (ts - t[n - 2]) * (g[n - 1] - g[n - 2]) / Math.max(1, t[n - 1] - t[n - 2]));
            if (Math.abs(pred - gt) <= TL_TOL) { // même vitesse : on déplace le dernier point
                t = t.clone();
                g = g.clone();
                t[n - 1] = ts;
                g[n - 1] = gt;
                WorldCalendar.timeline = new long[][]{t, g};
                return;
            }
        }
        int drop = Math.max(0, n + 1 - TL_MAX);
        long[] nt = new long[n + 1 - drop], ng = new long[n + 1 - drop];
        System.arraycopy(t, drop, nt, 0, n - drop);
        System.arraycopy(g, drop, ng, 0, n - drop);
        nt[nt.length - 1] = ts;
        ng[ng.length - 1] = gt;
        WorldCalendar.timeline = new long[][]{nt, ng};
        saveTimeline();
        Reseau.sendAll();
    }

    // ------------------------------------------------------------ commandes

    /**
     * /time set ne remonte jamais le temps : il avance jusqu'au prochain moment demandé, lu sur l'horloge
     * (ex. 18 h le lundi, /time set 6000 → mardi 12 h). Le calendrier continue donc d'avancer.
     */
    public static boolean timeSet(String in, CommandSourceStack src) {
        in = in.trim();
        if (in.startsWith("/")) in = in.substring(1);
        String[] a = in.split("\\s+");
        if (a.length != 3 || !a[0].equalsIgnoreCase("time") || !a[1].equalsIgnoreCase("set")) return false;
        if (!src.hasPermission(2)) return false;
        long target;
        switch (a[2].toLowerCase()) {
            case "day" -> target = 1000;
            case "noon" -> target = 6000;
            case "night" -> target = 13000;
            case "midnight" -> target = 18000;
            default -> {
                String v = a[2].toLowerCase();
                long mul = 1;
                if (v.endsWith("d")) {
                    mul = 24000;
                    v = v.substring(0, v.length() - 1);
                } else if (v.endsWith("s")) {
                    mul = 20;
                    v = v.substring(0, v.length() - 1);
                } else if (v.endsWith("t")) v = v.substring(0, v.length() - 1);
                try {
                    target = (long) (Double.parseDouble(v) * mul);
                } catch (NumberFormatException ex) {
                    return false;
                }
            }
        }
        timeSetTo(src, target);
        return true;
    }

    /** Avance jusqu'au prochain instant « target » (ticks du jour) sans jamais reculer le calendrier. */
    static int timeSetTo(CommandSourceStack src, long target) {
        MinecraftServer s = src.getServer();
        double cur = Horloge.clockOf(s.overworld().getDayTime());
        double delta = Math.floorMod(Math.floorMod(target, 24000) - (long) Math.floor(cur), 24000);
        setClock(s, Math.floor(cur) + delta);
        long now = s.overworld().getDayTime();
        src.sendSuccess(() -> Component.literal("Heure réglée : " + WorldCalendar.ofTime(now).full() + ", " + Horloge.text(now)), true);
        return 1;
    }

    static void register(CommandDispatcher<CommandSourceStack> disp) {
        // Remplace l'exécution du /time set vanilla (Brigadier fusionne les nœuds) : couvre aussi execute, fonctions, blocs de commande.
        var set = Commands.literal("set")
                .then(Commands.literal("day").executes(c -> timeSetTo(c.getSource(), 1000)))
                .then(Commands.literal("noon").executes(c -> timeSetTo(c.getSource(), 6000)))
                .then(Commands.literal("night").executes(c -> timeSetTo(c.getSource(), 13000)))
                .then(Commands.literal("midnight").executes(c -> timeSetTo(c.getSource(), 18000)))
                .then(Commands.argument("time", net.minecraft.commands.arguments.TimeArgument.time())
                        .executes(c -> timeSetTo(c.getSource(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "time"))));
        disp.register(Commands.literal("time").requires(x -> x.hasPermission(2)).then(set));
        disp.register(Commands.literal("date").executes(c -> {
            long now = c.getSource().getServer().overworld().getDayTime();
            c.getSource().sendSuccess(() -> Component.literal("§b📅 " + WorldCalendar.ofTime(now).full() + ", " + Horloge.text(now)
                    + " §7(" + Saison.of(now).nom + ", soleil : " + Horloge.sunText(now) + ")"), false);
            return 1;
        }));
        disp.register(Commands.literal("meteo").executes(c -> {
            long now = c.getSource().getServer().overworld().getDayTime();
            StringBuilder sb = new StringBuilder("§b🌦 Prévisions météo");
            int n = 0;
            for (Prevision p : Meteo.previsions()) {
                if (p.end() <= Horloge.clockOf(now)) continue;
                sb.append("\n§7").append(p.texte());
                if (++n == 6) break;
            }
            if (n == 0) sb.append("\n§7Aucune prévision");
            c.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
            return 1;
        }));
        disp.register(Commands.literal("temps").requires(src -> src.hasPermission(2))
                .executes(TempsServeur::info)
                .then(Commands.argument("minutes", DoubleArgumentType.doubleArg(1, 10000)).executes(TempsServeur::setLength))
                .then(Commands.literal("info").executes(TempsServeur::info))
                .then(Commands.literal("duree").then(Commands.argument("minutes", DoubleArgumentType.doubleArg(1, 10000)).executes(TempsServeur::setLength)))
                .then(Commands.literal("pause").executes(c -> {
                    WorldCalendar.cfg.paused = true;
                    return changed(c, "Temps arrêté");
                }))
                .then(Commands.literal("reprendre").executes(c -> {
                    WorldCalendar.cfg.paused = false;
                    return changed(c, "Le temps reprend");
                }))
                .then(Commands.literal("reload").executes(c -> {
                    WorldCalendar.load();
                    Reseau.sendAll();
                    return info(c);
                }))
                .then(Commands.literal("date").then(Commands.literal("set")
                        .then(Commands.argument("jour", IntegerArgumentType.integer(1))
                                .then(Commands.argument("mois", IntegerArgumentType.integer(1))
                                        .then(Commands.argument("annee", IntegerArgumentType.integer()).executes(c -> {
                                            int dd = IntegerArgumentType.getInteger(c, "jour"), mm = IntegerArgumentType.getInteger(c, "mois"),
                                                    yy = IntegerArgumentType.getInteger(c, "annee");
                                            if (dd > WorldCalendar.cfg.daysPerMonth || mm > WorldCalendar.cfg.monthsPerYear) {
                                                c.getSource().sendFailure(Component.literal("Date invalide"));
                                                return 0;
                                            }
                                            MinecraftServer s = c.getSource().getServer();
                                            double clk = Horloge.clockOf(s.overworld().getDayTime());
                                            long now = WorldCalendar.dayOf(s.overworld().getDayTime());
                                            WorldCalendar.cfg.offsetDays = WorldCalendar.dayIndexOf(dd, mm, yy) - now;
                                            setClock(s, clk); // la saison change : le soleil se replace, l'heure reste
                                            return changed(c, "Nous sommes le " + WorldCalendar.of(now).full());
                                        })))))));
    }

    private static int setLength(CommandContext<CommandSourceStack> c) {
        WorldCalendar.cfg.dayLengthMinutes = DoubleArgumentType.getDouble(c, "minutes");
        return changed(c, "Une journée dure maintenant " + fmt(WorldCalendar.cfg.dayLengthMinutes) + " min réelles");
    }

    private static int info(CommandContext<CommandSourceStack> c) {
        WorldCalendar.Config k = WorldCalendar.cfg;
        long now = c.getSource().getServer().overworld().getDayTime();
        c.getSource().sendSuccess(() -> Component.literal("§b📅 " + WorldCalendar.ofTime(now).full() + ", " + Horloge.text(now)
                + "\n§7" + Saison.of(now).nom + ", soleil aujourd'hui : " + Horloge.sunText(now)
                + "\n§7Journée : " + fmt(k.dayLengthMinutes) + " min réelles" + (k.paused ? " §c(temps arrêté)" : "")
                + "\n§7Réglages : jour le plus long (" + k.summerDay + "/" + k.summerMonth + ") " + Horloge.hhmm(k.summerSunrise) + " – " + Horloge.hhmm(k.summerSunset)
                + ", jour le plus court " + Horloge.hhmm(k.winterSunrise) + " – " + Horloge.hhmm(k.winterSunset)), false);
        return 1;
    }

    private static int changed(CommandContext<CommandSourceStack> c, String msg) {
        WorldCalendar.save();
        Reseau.sendAll();
        c.getSource().sendSuccess(() -> Component.literal(msg), true);
        return 1;
    }

    private static String fmt(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
}
