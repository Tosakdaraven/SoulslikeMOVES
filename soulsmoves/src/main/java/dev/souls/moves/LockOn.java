package dev.souls.moves;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Mira fixa (lock-on) no H, estilo soulslike: trava no inimigo mais próximo
 * na frente, a câmera acompanha ele, andar vira strafe ao redor e os golpes
 * saem na direção dele. É do lado do cliente, então funciona em multiplayer
 * sem precisar de nada do servidor; o alvo aparece marcado com um losango.
 */
@Mod.EventBusSubscriber(modid = SoulsMoves.ID, value = Dist.CLIENT)
public final class LockOn {
    private static LivingEntity target;
    private static int semVisao;
    private static Double sensibilidadeAntiga;

    private static void travarMouse(boolean travar) {
        Minecraft mc = Minecraft.getInstance();
        if (travar && sensibilidadeAntiga == null) {
            sensibilidadeAntiga = mc.options.sensitivity().get();
            mc.options.sensitivity().set(0.0);
        } else if (!travar && sensibilidadeAntiga != null) {
            mc.options.sensitivity().set(sensibilidadeAntiga);
            sensibilidadeAntiga = null;
        }
    }

    private static boolean acoplouCamera;

    /** Shoulder Surfing (opcional, por reflexão): ao travar a mira, acopla a
     *  câmera ao personagem para a mira ficar firme igual à primeira pessoa. */
    private static void shoulderSurfing(boolean travar) {
        try {
            Class<?> cls = Class.forName(
                    "com.github.exopandora.shouldersurfing.api.client.IShoulderSurfing");
            Object instancia = cls.getMethod("getInstance").invoke(null);
            boolean desacoplada = (boolean) cls.getMethod("isCameraDecoupled").invoke(instancia);
            if (travar && desacoplada) {
                cls.getMethod("toggleCameraCoupling").invoke(instancia);
                acoplouCamera = true;
            } else if (!travar && acoplouCamera) {
                cls.getMethod("toggleCameraCoupling").invoke(instancia);
                acoplouCamera = false;
            }
        } catch (Exception ignored) {
            // sem o mod, segue normal
        }
    }

    private static void soltar() {
        target = null;
        travarMouse(false);
        shoulderSurfing(false);
    }

    private LockOn() {}

    public static LivingEntity target() { return target; }

    public static void toggle() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (target != null) {
            soltar();
            mc.player.displayClientMessage(Component.literal("§7Mira solta."), true);
            return;
        }
        LocalPlayer p = mc.player;
        Vec3 olho = p.getEyePosition();
        Vec3 olhar = p.getLookAngle();
        LivingEntity melhor = null;
        double melhorNota = Double.MAX_VALUE;
        for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().inflate(24))) {
            if (e == p || !e.isAlive() || e.isSpectator()) continue;
            if (!(e instanceof Enemy) && !e.isAttackable()) continue;
            Vec3 dir = e.getEyePosition().subtract(olho);
            double dist = dir.length();
            if (dist > 24) continue;
            double frente = dir.normalize().dot(olhar);
            if (frente < 0.25) continue;
            if (!p.hasLineOfSight(e)) continue;
            double nota = dist - frente * 8;
            if (nota < melhorNota) { melhorNota = nota; melhor = e; }
        }
        target = melhor;
        semVisao = 0;
        travarMouse(melhor != null);
        shoulderSurfing(melhor != null);
        mc.player.displayClientMessage(Component.literal(melhor != null
                ? "§cMira fixa em " + melhor.getName().getString() + " (H solta)"
                : "§7Nenhum inimigo na mira."), true);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || target == null) return;
        LocalPlayer p = mc.player;
        if (!target.isAlive() || target.level() != p.level()
                || p.distanceTo(target) > 32) {
            soltar();
            return;
        }
        if (!p.hasLineOfSight(target)) {
            if (++semVisao > 60) { soltar(); return; }
        } else semVisao = 0;

    }

    /** Acompanhamento por frame (não por tick): a câmera fica colada no alvo
     *  interpolado, sem tremedeira quando ele anda e sem o mouse brigar. */
    @SubscribeEvent
    public static void frame(net.minecraftforge.event.TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.END || target == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !target.isAlive()) return;
        LocalPlayer p = mc.player;
        float pt = e.renderTickTime;
        Vec3 alvo = new Vec3(
                Mth.lerp(pt, target.xo, target.getX()),
                Mth.lerp(pt, target.yo, target.getY()) + target.getEyeHeight() - 0.2,
                Mth.lerp(pt, target.zo, target.getZ()));
        Vec3 olho = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 dir = alvo.subtract(olho);
        float yawAlvo = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
        float pitchAlvo = (float) -Math.toDegrees(Math.atan2(dir.y,
                Math.sqrt(dir.x * dir.x + dir.z * dir.z)));
        p.setYRot(yawAlvo);
        p.setXRot(Mth.clamp(pitchAlvo, -60, 60));
        // Shoulder Surfing: a câmera dele tem rotação própria, força nela também
        try {
            Class<?> cls = Class.forName(
                    "com.github.exopandora.shouldersurfing.api.client.IShoulderSurfing");
            Object instancia = cls.getMethod("getInstance").invoke(null);
            Object camera = cls.getMethod("getCamera").invoke(instancia);
            camera.getClass().getMethod("setYRot", float.class).invoke(camera, yawAlvo);
            camera.getClass().getMethod("setXRot", float.class)
                    .invoke(camera, Mth.clamp(pitchAlvo, -60, 60));
        } catch (Exception ignored) {}
        p.yBodyRot = yawAlvo;
        p.yHeadRot = yawAlvo;
    }

    @SubscribeEvent
    public static void marker(RenderLevelStageEvent e) {
        if (target == null || e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cam = e.getCamera().getPosition();
        Vec3 pos = target.getEyePosition().add(0, 0.55, 0).subtract(cam);
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(pos.x, pos.y, pos.z);
        // seta vermelha 50% transparente apontando para a cabeça do alvo,
        // virada para a câmera
        pose.mulPose(e.getCamera().rotation());
        VertexConsumer vc = mc.renderBuffers().bufferSource()
                .getBuffer(RenderType.debugQuads());
        var m = pose.last().pose();
        float w = 0.22F, topo = 0.34F, meio = 0.10F, ponta = -0.18F;
        int r = 255, g = 30, b = 30, a = 128;
        // haste da seta
        vc.vertex(m, -0.07F, topo, 0).color(r, g, b, a).endVertex();
        vc.vertex(m, 0.07F, topo, 0).color(r, g, b, a).endVertex();
        vc.vertex(m, 0.07F, meio, 0).color(r, g, b, a).endVertex();
        vc.vertex(m, -0.07F, meio, 0).color(r, g, b, a).endVertex();
        // ponta da seta (triângulo como quad degenerado)
        vc.vertex(m, -w, meio, 0).color(r, g, b, a).endVertex();
        vc.vertex(m, w, meio, 0).color(r, g, b, a).endVertex();
        vc.vertex(m, 0, ponta, 0).color(r, g, b, a).endVertex();
        vc.vertex(m, 0, ponta, 0).color(r, g, b, a).endVertex();
        pose.popPose();
        mc.renderBuffers().bufferSource().endBatch(RenderType.debugQuads());
    }
}
