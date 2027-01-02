package dev.souls.moves;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.impl.IAnimatedPlayer;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import java.util.*;

/** Rastro da lâmina: grava onde a arma realmente está a cada quadro e desenha uma fita de luz. */
final class Trail {
    private static final double LIFE = 4.0; // ticks
    private record Sample(Vec3 base, Vec3 tip, double time, int swing, int color) {}
    private static final Map<Integer, Deque<Sample>> TRAILS = new HashMap<>();

    // matriz do jogador antes do modelo, para converter a posição da arma em coordenadas do mundo
    private static final Matrix4f INVERSE = new Matrix4f();
    private static int preparedFor = -1;

    static void clear() { TRAILS.clear(); }

    static void addLayers(EntityRenderersEvent.AddLayers e) {
        for (String skin : e.getSkins()) {
            PlayerRenderer r = e.getSkin(skin);
            if (r != null) r.addLayer(new Layer(r));
        }
    }

    static void beforePlayer(Player p, PoseStack pose) {
        pose.last().pose().invert(INVERSE);
        preparedFor = p.getId();
    }

    private static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p,
                           float limbSwing, float limbAmount, float partial, float age, float headYaw, float headPitch) {
            ClientMoves.Active a = ClientMoves.ACTIVE.get(p.getId());
            Minecraft mc = Minecraft.getInstance();
            if (a == null || preparedFor != p.getId() || mc.screen != null || p.isInvisible() || a.move.isDodge()) return;
            float t = a.age + (a.hitStop > 0 ? 0 : partial);
            if (t < a.move.trailStart || t > a.move.trailEnd) return;
            ItemStack stack = p.getMainHandItem();
            if (stack.isEmpty()) return;

            HumanoidArm arm = p.getMainArm();
            boolean left = arm == HumanoidArm.LEFT;
            String side = left ? "left" : "right";
            var anim = ((IAnimatedPlayer) p).playerAnimator_getAnimation();

            // mesma sequência que o jogo (e o Player Animator) usa para desenhar o item na mão
            pose.pushPose();
            getParentModel().translateToHand(arm, pose);
            if (ModList.get().isLoaded("bendylib")) {
                Vec3f bend = anim.get3DTransform(side + "Arm", TransformType.BEND, new Vec3f(0, 0, 0));
                float axis = -bend.getX();
                pose.translate(0, 0.25F, 0);
                pose.mulPose(new Quaternionf().rotateAxis(bend.getY(), new Vector3f((float) Math.cos(axis), 0, (float) Math.sin(axis))));
                pose.translate(0, -0.25F, 0);
            }
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.translate((left ? -1 : 1) / 16F, 0.125F, -0.625F);
            Vec3f pos = anim.get3DTransform(side + "Item", TransformType.POSITION, Vec3f.ZERO);
            Vec3f rot = anim.get3DTransform(side + "Item", TransformType.ROTATION, Vec3f.ZERO);
            pose.translate(pos.getX() / 16F, pos.getY() / 16F, pos.getZ() / 16F);
            pose.mulPose(Axis.ZP.rotation(rot.getZ()));
            pose.mulPose(Axis.YP.rotation(rot.getY()));
            pose.mulPose(Axis.XP.rotation(rot.getX()));
            BakedModel model = mc.getItemRenderer().getModel(stack, p.level(), p, p.getId());
            model.applyTransform(left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, pose, left);
            pose.translate(-0.5F, -0.5F, -0.5F);

            boolean axe = Weapons.isAxe(stack);
            Matrix4f local = new Matrix4f(INVERSE).mul(pose.last().pose());
            Vec3 origin = p.getPosition(partial);
            // a espada longa do mod "armas" é um modelo em pé; as outras armas são desenhadas na diagonal
            var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
            boolean upright = id != null && id.toString().equals("armas:espada_longa");
            boolean armasKatana = id != null && id.toString().equals("armas:katana");
            // lanças do mod "armas": o rastro sai só da ponta
            boolean lance = id != null && id.getNamespace().equals("armas") && id.getPath().startsWith("lanca_");
            Vec3 base = armasKatana ? toWorld(local, origin, 0.5F, 0.2F) : lance ? toWorld(local, origin, 0.5F, 1.15F) : upright ? toWorld(local, origin, 0.5F, 0.15F)
                    : toWorld(local, origin, axe ? 0.5F : 0.3F, axe ? 0.5F : 0.3F);
            Vec3 tip = armasKatana ? toWorld(local, origin, 0.58F, 1.93F) : lance ? toWorld(local, origin, 0.5F, 2.0F) : upright ? toWorld(local, origin, 0.5F, 1.95F) : toWorld(local, origin, 1.08F, 1.08F);
            pose.popPose();

            double time = p.level().getGameTime() + partial;
            int color = stack.hasFoil() ? 0xB060FF : axe ? 0xFF8A30 : 0x9FD8FF;
            Deque<Sample> list = TRAILS.computeIfAbsent(p.getId(), k -> new ArrayDeque<>());
            if (list.isEmpty() || time > list.peekLast().time()) list.add(new Sample(base, tip, time, a.swing, color));
        }

        private static Vec3 toWorld(Matrix4f m, Vec3 origin, float u, float v) {
            Vector4f r = new Vector4f(u, v, 0.5F, 1).mul(m);
            return origin.add(r.x(), r.y(), r.z());
        }
    }

    static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || TRAILS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        double now = mc.level.getGameTime() + e.getPartialTick();
        PoseStack pose = e.getPoseStack();
        Vec3 cam = e.getCamera().getPosition();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f mat = pose.last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(RenderType.lightning());

        for (Iterator<Deque<Sample>> it = TRAILS.values().iterator(); it.hasNext(); ) {
            Deque<Sample> list = it.next();
            while (!list.isEmpty() && (now - list.peekFirst().time() > LIFE || list.peekFirst().time() > now + 1)) list.pollFirst();
            if (list.isEmpty()) { it.remove(); continue; }
            Sample[] s = list.toArray(new Sample[0]);
            for (int i = 0; i + 1 < s.length; i++) {
                if (s[i].swing() != s[i + 1].swing()) continue;
                Sample p0 = i > 0 && s[i - 1].swing() == s[i].swing() ? s[i - 1] : s[i];
                Sample p3 = i + 2 < s.length && s[i + 2].swing() == s[i].swing() ? s[i + 2] : s[i + 1];
                Vec3 base = s[i].base(), tip = s[i].tip();
                double time = s[i].time();
                int steps = 6; // subdivide em curva para o arco ficar redondo
                for (int k = 1; k <= steps; k++) {
                    double t = k / (double) steps;
                    Vec3 nb = spline(p0.base(), s[i].base(), s[i + 1].base(), p3.base(), t);
                    Vec3 nt = spline(p0.tip(), s[i].tip(), s[i + 1].tip(), p3.tip(), t);
                    double ntime = s[i].time() + (s[i + 1].time() - s[i].time()) * t;
                    float a0 = fade(now, time), a1 = fade(now, ntime);
                    int c = s[i].color();
                    // véu colorido: transparente na base, forte na ponta
                    quad(vc, mat, base, tip, nt, nb, c, 0, a0 * 0.55F, a1 * 0.55F, 0);
                    // fio brilhante na borda
                    quad(vc, mat, base.lerp(tip, 0.86), tip, nt, nb.lerp(nt, 0.86), 0xFFFFFF, a0 * 0.3F, a0 * 0.9F, a1 * 0.9F, a1 * 0.3F);
                    base = nb; tip = nt; time = ntime;
                }
            }
        }
        buffers.endBatch(RenderType.lightning());
        pose.popPose();
    }

    private static float fade(double now, double time) {
        double k = Math.max(0, 1 - (now - time) / LIFE);
        return (float) (k * Math.sqrt(k));
    }

    private static Vec3 spline(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double t) {
        double t2 = t * t, t3 = t2 * t;
        return b.scale(2).add(c.subtract(a).scale(t))
                .add(a.scale(2).subtract(b.scale(5)).add(c.scale(4)).subtract(d).scale(t2))
                .add(b.scale(3).subtract(a).subtract(c.scale(3)).add(d).scale(t3)).scale(0.5);
    }

    /** Desenha os dois lados. */
    private static void quad(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                             int rgb, float aa, float ab, float ac, float ad) {
        vertex(vc, m, a, rgb, aa); vertex(vc, m, b, rgb, ab); vertex(vc, m, c, rgb, ac); vertex(vc, m, d, rgb, ad);
        vertex(vc, m, d, rgb, ad); vertex(vc, m, c, rgb, ac); vertex(vc, m, b, rgb, ab); vertex(vc, m, a, rgb, aa);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Vec3 p, int rgb, float a) {
        vc.vertex(m, (float) p.x, (float) p.y, (float) p.z)
                .color((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, a).endVertex();
    }
}
