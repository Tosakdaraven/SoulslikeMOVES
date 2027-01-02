package dev.souls.moves;

import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Mobs humanoides (zumbi, esqueleto, piglin...) segurando espada ou machado
 * atacam com a MESMA animação do player: o combo inteiro do Souls Moves
 * (sword_1 a sword_5 / axe_1 a axe_4), um golpe por ataque, na ordem.
 * As poses vêm dos mesmos arquivos de animação que o player usa, aplicadas
 * nas partes do modelo do mob.
 */
@Mod.EventBusSubscriber(modid = SoulsMoves.ID, value = Dist.CLIENT)
public final class MobAnim {
    private static final Set<Object> WRAPPED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final String[] SWORD = {"sword_1", "sword_2", "sword_3", "sword_4", "sword_5"};
    private static final String[] AXE = {"axe_1", "axe_2", "axe_3", "axe_4"};
    private static final String[] SPEAR = {"spear_1", "spear_2", "spear_3", "spear_4"};
    private static final String[] LONGSWORD = {"longsword_1", "longsword_2", "longsword_3", "longsword_4"};
    private static final String[] KATANA = {"katana_1", "katana_2", "katana_3", "katana_4"};

    private MobAnim() {}

    private static class SoulsModel<T extends LivingEntity> extends HumanoidModel<T> {
        private static class Estado {
            KeyframeAnimationPlayer anim;
            int combo;
            int ultimoSwing = -100;
            int ultimoTick = -100;
        }
        private final Map<Integer, Estado> estados = new HashMap<>();

        SoulsModel(ModelPart root) { super(root); }

        @Override
        public void setupAnim(T entity, float limbSwing, float limbSwingAmount,
                              float ageInTicks, float netHeadYaw, float headPitch) {
            super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            boolean espada = Weapons.isSword(entity.getMainHandItem());
            if (!espada && !Weapons.isAxe(entity.getMainHandItem())
                    && !Weapons.isSpear(entity.getMainHandItem())
                    && !Weapons.isLongsword(entity.getMainHandItem())
                    && !Weapons.isKatana(entity.getMainHandItem())) return;

            Estado e = estados.computeIfAbsent(entity.getId(), k -> new Estado());
            // ataque novo: próximo golpe do combo, mesma animação do player
            if (entity.swingTime > 0 && entity.tickCount - e.ultimoSwing > 10) {
                String[] combo = Weapons.isKatana(entity.getMainHandItem()) ? KATANA : Weapons.isLongsword(entity.getMainHandItem()) ? LONGSWORD : Weapons.isSpear(entity.getMainHandItem()) ? SPEAR : espada ? SWORD : AXE;
                KeyframeAnimation dados = PlayerAnimationRegistry.getAnimation(
                        new ResourceLocation(SoulsMoves.ID, combo[e.combo % combo.length]));
                e.combo++;
                if (dados != null) e.anim = new KeyframeAnimationPlayer(dados);
            }
            if (entity.swingTime > 0) e.ultimoSwing = entity.tickCount;
            if (e.anim == null || !e.anim.isActive()) return;
            if (entity.tickCount != e.ultimoTick) {
                e.ultimoTick = entity.tickCount;
                e.anim.tick();
            }
            e.anim.setupAnim(0F);
            atual = e.anim;
            aplicar("body", body);
            aplicar("head", head);
            aplicar("rightArm", rightArm);
            aplicar("leftArm", leftArm);
            aplicar("rightLeg", rightLeg);
            aplicar("leftLeg", leftLeg);
            hat.copyFrom(head);
        }

        private void aplicar(String parte, ModelPart modelo) {
            // a animação do player já vem em radianos, igual ao modelo do mob
            Vec3f rot = estadosAnim().get3DTransform(parte, TransformType.ROTATION, 0F, Vec3f.ZERO);
            modelo.xRot = rot.getX();
            modelo.yRot = rot.getY();
            modelo.zRot = rot.getZ();
        }

        private KeyframeAnimationPlayer estadosAnim() {
            // preenchido em setupAnim antes de aplicar; guarda simples por thread de render
            return atual;
        }
        private KeyframeAnimationPlayer atual;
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
            Map<String, ModelPart> partes = new HashMap<>();
            partes.put("head", original.head);
            partes.put("hat", original.hat);
            partes.put("body", original.body);
            partes.put("right_arm", original.rightArm);
            partes.put("left_arm", original.leftArm);
            partes.put("right_leg", original.rightLeg);
            partes.put("left_leg", original.leftLeg);
            ModelPart root = new ModelPart(List.of(), partes);
            Field modelField = LivingEntityRenderer.class.getDeclaredField("model");
            modelField.setAccessible(true);
            modelField.set(renderer, new SoulsModel<>(root));
        } catch (Exception ignored) {
            // se algum mod trocar o modelo de um jeito estranho, mantém o dele
        }
    }
}
