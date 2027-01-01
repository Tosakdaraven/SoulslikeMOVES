package dev.souls.moves;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Mobs humanoides (zumbi, esqueleto, piglin...) segurando espada ou machado
 * atacam com pose do mod: braço bem levantado, corte diagonal com giro do
 * tronco e braço livre contra-balançando, em vez do balanço padrão do jogo.
 * Funciona trocando o modelo do renderizador por um que ajusta a pose
 * depois da animação normal, só durante o ataque com arma.
 */
@Mod.EventBusSubscriber(modid = SoulsMoves.ID, value = Dist.CLIENT)
public final class MobAnim {
    private static final Set<Object> WRAPPED = Collections.newSetFromMap(new WeakHashMap<>());

    private MobAnim() {}

    private static class SoulsModel<T extends LivingEntity> extends HumanoidModel<T> {
        SoulsModel(ModelPart root) { super(root); }

        @Override
        public void setupAnim(T entity, float limbSwing, float limbSwingAmount,
                              float ageInTicks, float netHeadYaw, float headPitch) {
            super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            if (!Weapons.isWeapon(entity.getMainHandItem())) return;
            float progress = this.attackTime; // 0..1 durante o ataque
            if (progress <= 0.01F) return;
            // curva: levanta rápido, corta forte no meio, volta suave
            float cut = (float) Math.sin(progress * Math.PI);
            float wind = progress < 0.35F ? progress / 0.35F : 1F - (progress - 0.35F) / 0.65F;
            // braço da arma: bem alto atrás da cabeça e descendo na diagonal
            rightArm.xRot = -2.6F + 2.2F * cut;
            rightArm.yRot = -0.9F + 1.5F * cut;
            rightArm.zRot = 0.5F - 0.9F * cut;
            // tronco gira junto, braço livre contra-balança, cabeça acompanha
            body.yRot = -0.55F + 1.1F * cut;
            body.xRot = 0.25F * cut;
            leftArm.xRot = 0.9F * cut;
            leftArm.zRot = -0.7F * cut;
            head.yRot += (-0.3F + 0.6F * cut);
            // pernas firmes em base de guarda durante o golpe
            rightLeg.xRot = -0.45F * wind;
            leftLeg.xRot = 0.35F * wind;
        }
    }

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void onRender(RenderLivingEvent.Pre event) {
        LivingEntityRenderer renderer = event.getRenderer();
        if (WRAPPED.contains(renderer)) return;
        WRAPPED.add(renderer);
        try {
            if (!(renderer.getModel() instanceof HumanoidModel)) return;
            HumanoidModel<?> original = (HumanoidModel<?>) renderer.getModel();
            // monta uma raiz com as MESMAS partes do modelo original
            java.util.Map<String, ModelPart> partes = new java.util.HashMap<>();
            partes.put("head", original.head);
            partes.put("hat", original.hat);
            partes.put("body", original.body);
            partes.put("right_arm", original.rightArm);
            partes.put("left_arm", original.leftArm);
            partes.put("right_leg", original.rightLeg);
            partes.put("left_leg", original.leftLeg);
            ModelPart root = new ModelPart(java.util.List.of(), partes);
            Field modelField = LivingEntityRenderer.class.getDeclaredField("model");
            modelField.setAccessible(true);
            modelField.set(renderer, new SoulsModel<>(root));
        } catch (Exception ignored) {
            // se algum mod trocar o modelo de um jeito estranho, mantém o dele
        }
    }
}
