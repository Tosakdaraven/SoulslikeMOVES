package dev.souls.moves;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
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

    private LockOn() {}

    public static LivingEntity target() { return target; }

    public static void toggle() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (target != null) {
            target = null;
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
            target = null;
            return;
        }
        if (!p.hasLineOfSight(target)) {
            if (++semVisao > 60) { target = null; return; }
        } else semVisao = 0;

        Vec3 alvo = target.getEyePosition().add(0, -0.2, 0);
        Vec3 dir = alvo.subtract(p.getEyePosition());
        float yawAlvo = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
        float pitchAlvo = (float) -Math.toDegrees(Math.atan2(dir.y,
                Math.sqrt(dir.x * dir.x + dir.z * dir.z)));
        // câmera acompanha suave, sem tranco
        p.setYRot(p.getYRot() + Mth.wrapDegrees(yawAlvo - p.getYRot()) * 0.45F);
        p.setXRot(p.getXRot() + (Mth.clamp(pitchAlvo, -60, 60) - p.getXRot()) * 0.45F);
        p.yBodyRot = p.getYRot();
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
        VertexConsumer vc = mc.renderBuffers().bufferSource().getBuffer(RenderType.lines());
        double s = 0.16;
        // losango vermelho sobre a cabeça do alvo
        LevelRenderer.renderLineBox(pose, vc, new AABB(-s, -s, -s, s, s, s),
                1F, 0.15F, 0.15F, 1F);
        pose.popPose();
        mc.renderBuffers().bufferSource().endBatch(RenderType.lines());
    }
}
