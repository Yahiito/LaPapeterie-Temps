package fr.lapapeterie.temps;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Un seul paquet : les réglages du temps, du calendrier et les prévisions, envoyés du serveur aux clients. */
public final class Reseau {
    private static final ResourceLocation ID = new ResourceLocation(LaPapeterieTemps.MODID, "main");
    static MinecraftServer server;

    private Reseau() {}

    private static FriendlyByteBuf buf() {
        FriendlyByteBuf b = PacketByteBufs.create();
        b.writeNbt(WorldCalendar.toTag());
        return b;
    }

    public static void send(ServerPlayer p) {
        ServerPlayNetworking.send(p, ID, buf());
    }

    public static void sendAll() {
        if (server == null) return;
        for (ServerPlayer p : PlayerLookup.all(server)) send(p);
    }

    static void registerClient() {
        ClientPlayNetworking.registerGlobalReceiver(ID, (mc, h, b, sender) -> {
            var t = b.readNbt();
            mc.execute(() -> { if (t != null) WorldCalendar.fromTag(t); });
        });
    }
}
