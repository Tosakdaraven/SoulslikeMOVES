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
            new ResourceLocation(ID, "main"), () -> "3", "3"::equals, "3"::equals);

    public static final int LIGHT = 0, HEAVY = 1, DODGE = 2, DEFEND_ON = 3, DEFEND_OFF = 4;

    /** Cliente -> servidor. yaw = direção do WASD; moving = false vira recuo. */
    public record Request(int type, float yaw, boolean moving, double alvoX, double alvoY, double alvoZ) {
        static void handle(Request m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer p = c.get().getSender();
                if (p != null) Combat.request(p, m);
            });
            c.get().setPacketHandled(true);
        }
    }

    /** Servidor -> clientes: tocar a animação. */
    public record Play(int entity, int move, float yaw) {
        static void handle(Play m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ClientMoves.play(m.entity, Move.values()[m.move], m.yaw)));
            c.get().setPacketHandled(true);
        }
    }

    /** Servidor -> clientes: pausa curta no impacto. */
    public record HitStop(int entity, int ticks) {
        static void handle(HitStop m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ClientMoves.hitStop(m.entity, m.ticks)));
            c.get().setPacketHandled(true);
        }
    }

    public SoulsMoves() {
        NET.registerMessage(0, Request.class,
                (m, b) -> { b.writeByte(m.type); b.writeFloat(m.yaw); b.writeBoolean(m.moving); b.writeDouble(m.alvoX); b.writeDouble(m.alvoY); b.writeDouble(m.alvoZ); },
                (FriendlyByteBuf b) -> new Request(b.readByte(), b.readFloat(), b.readBoolean(), b.readDouble(), b.readDouble(), b.readDouble()), Request::handle);
        NET.registerMessage(1, Play.class,
                (m, b) -> { b.writeInt(m.entity); b.writeByte(m.move); b.writeFloat(m.yaw); },
                b -> new Play(b.readInt(), b.readByte(), b.readFloat()), Play::handle);
        NET.registerMessage(2, HitStop.class,
                (m, b) -> { b.writeInt(m.entity); b.writeByte(m.ticks); },
                b -> new HitStop(b.readInt(), b.readByte()), HitStop::handle);
        MinecraftForge.EVENT_BUS.register(Combat.class);
    }

    static void broadcast(ServerPlayer p, Object packet) {
        NET.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), packet);
    }
}
