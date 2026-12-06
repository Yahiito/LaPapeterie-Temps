package fr.lapapeterie.temps;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

/** Un seul paquet : les réglages du temps et du calendrier, envoyés du serveur aux clients. */
public final class Reseau {
    private static final String VERSION = "1";
    // Accepte les clients sans le mod : ils verront simplement le soleil, sans le calendrier.
    private static final SimpleChannel CANAL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(LaPapeterieTemps.MODID, "main"), () -> VERSION,
            v -> true, v -> true);

    private Reseau() {}

    static void register() {
        CANAL.registerMessage(0, CompoundTag.class, (t, buf) -> buf.writeNbt(t), buf -> buf.readNbt(),
                (t, ctx) -> {
                    ctx.get().enqueueWork(() -> { if (t != null) WorldCalendar.fromTag(t); });
                    ctx.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void send(ServerPlayer p) {
        CANAL.send(PacketDistributor.PLAYER.with(() -> p), WorldCalendar.toTag());
    }

    public static void sendAll() {
        CANAL.send(PacketDistributor.ALL.noArg(), WorldCalendar.toTag());
    }
}
