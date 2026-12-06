package fr.lapapeterie.temps;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/** La Papeterie - Temps : durée des journées, saisons et calendrier du monde. */
@Mod(LaPapeterieTemps.MODID)
public class LaPapeterieTemps {
    public static final String MODID = "lapapeterie_temps";
    public static final Logger LOGGER = LogUtils.getLogger();

    public LaPapeterieTemps() {
        WorldCalendar.configDir = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get();
        Reseau.register();
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener((ServerStartingEvent e) -> TempsServeur.start(e.getServer()));
        bus.addListener((ServerStoppingEvent e) -> TempsServeur.stop());
        bus.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.START) TempsServeur.tick(e.getServer());
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) Reseau.send(p);
        });
        bus.addListener((RegisterCommandsEvent e) -> TempsServeur.register(e.getDispatcher()));
        bus.addListener((CommandEvent e) -> {
            var r = e.getParseResults();
            if (TempsServeur.timeSet(r.getReader().getString(), r.getContext().getSource())) e.setCanceled(true);
        });
    }
}
