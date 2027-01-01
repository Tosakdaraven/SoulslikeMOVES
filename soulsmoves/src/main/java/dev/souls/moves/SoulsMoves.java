package dev.souls.moves;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.function.Supplier;

@Mod(SoulsMoves.ID)
public class SoulsMoves {
    public static final String ID = "soulsmoves";
    public static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ID, "main"), () -> "1", "1"::equals, "1"::equals);

    /** Cliente -> servidor: 0 = leve, 1 = pesado, 2 = rolar. */
    public record Request(int type) {
        static void handle(Request m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer p = c.get().getSender();
                if (p != null) Combat.request(p, m.type);
            });
            c.get().setPacketHandled(true);
        }
    }

    /** Servidor -> clientes: tocar a animação. */
    public record Play(int entity, int move) {
        static void handle(Play m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ClientMoves.play(m.entity, Move.values()[m.move])));
            c.get().setPacketHandled(true);
        }
    }

    public record Stamina(float value) {
        static void handle(Stamina m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ClientMoves.stamina = m.value));
            c.get().setPacketHandled(true);
        }
    }

    public SoulsMoves() {
        NET.registerMessage(0, Request.class, (m, b) -> b.writeByte(m.type),
                (FriendlyByteBuf b) -> new Request(b.readByte()), Request::handle);
        NET.registerMessage(1, Play.class, (m, b) -> { b.writeInt(m.entity); b.writeByte(m.move); },
                b -> new Play(b.readInt(), b.readByte()), Play::handle);
        NET.registerMessage(2, Stamina.class, (m, b) -> b.writeFloat(m.value),
                b -> new Stamina(b.readFloat()), Stamina::handle);
        MinecraftForge.EVENT_BUS.register(Combat.class);
    }

    static void broadcast(ServerPlayer p, Move move) {
        NET.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), new Play(p.getId(), move.ordinal()));
    }
}
