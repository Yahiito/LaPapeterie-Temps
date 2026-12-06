package fr.lapapeterie.temps.client;

import fr.lapapeterie.temps.Saison;
import fr.lapapeterie.temps.WorldCalendar;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.biome.Biome;

/** En hiver, la pluie des biomes tempérés s'affiche en neige (rendu client uniquement). */
public final class NeigeHiver {
    /** Biomes plus chauds (jungle, savane…) : la pluie reste de la pluie. */
    private static final float MAX_TEMP = 0.9f;

    private NeigeHiver() {}

    public static boolean active(Biome b) {
        if (!WorldCalendar.cfg.winterSnow || b.getBaseTemperature() > MAX_TEMP) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null || !mc.isSameThread()) return false; // seulement le fil de rendu
        return Saison.of(mc.level.getDayTime()) == Saison.HIVER;
    }
}
