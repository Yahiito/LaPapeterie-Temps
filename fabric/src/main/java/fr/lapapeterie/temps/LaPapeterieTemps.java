package fr.lapapeterie.temps;

import com.mojang.logging.LogUtils;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;

/** La Papeterie - Temps (Fabric) : durée des journées, saisons, météo et calendrier du monde. */
public class LaPapeterieTemps implements ModInitializer {
    public static final String MODID = "lapapeterie_temps";
    public static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        WorldCalendar.configDir = FabricLoader.getInstance().getConfigDir();
        ServerLifecycleEvents.SERVER_STARTING.register(s -> {
            Reseau.server = s;
            TempsServeur.start(s);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            TempsServeur.stop();
            Reseau.server = null;
        });
        ServerTickEvents.START_SERVER_TICK.register(TempsServeur::tick);
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> Reseau.send(h.player));
        CommandRegistrationCallback.EVENT.register((d, ctx, env) -> TempsServeur.register(d));
    }

    /** Entrée client (fabric.mod.json : « ::client »). */
    public static final ClientModInitializer client = Reseau::registerClient;
}
