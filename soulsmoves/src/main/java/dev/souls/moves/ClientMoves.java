package dev.souls.moves;

import com.mojang.blaze3d.platform.InputConstants;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.api.layered.modifier.SpeedModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public final class ClientMoves {
    private static final ResourceLocation LAYER = new ResourceLocation(SoulsMoves.ID, "combat");
    // Espada longa: camadas próprias, acima das poses de outros mods (o mod "armas" usa 1000 e 1500)
    private static final ResourceLocation LONG_LAYER = new ResourceLocation(SoulsMoves.ID, "longsword");
    private static final ResourceLocation STANCE_LAYER = new ResourceLocation(SoulsMoves.ID, "longsword_stance");
    private static final Map<ModifierLayer<IAnimation>, String> STANCES = new WeakHashMap<>();

    /** Golpe em andamento de um jogador (o próprio ou outro). */
    static final class Active {
        Move move; float yaw; int age, hitStop, swing;
        SpeedModifier speed;
    }
    static final Map<Integer, Active> ACTIVE = new HashMap<>();
    private static final Map<ModifierLayer<IAnimation>, SpeedModifier> SPEEDS = new WeakHashMap<>();
    private static int swingCounter;
    private static boolean defendendoAntes;
    private static boolean puxandoArcoAntes;

    static final KeyMapping HEAVY = key("heavy", GLFW.GLFW_KEY_R);
    static final KeyMapping ROLL = key("roll", GLFW.GLFW_KEY_LEFT_ALT);

    private static Boolean dashPresente;
    private static java.lang.reflect.Method dashAtivoMetodo;

    private static boolean dashAtivo() {
        try {
            if (dashPresente == null) {
                try {
                    dashAtivoMetodo = Class.forName("com.jason.dash.client.Cliente")
                            .getMethod("dashAtivo");
                    dashPresente = true;
                } catch (ClassNotFoundException e) {
                    dashPresente = false;
                }
            }
            return dashPresente && Boolean.TRUE.equals(dashAtivoMetodo.invoke(null));
        } catch (Exception e) {
            return false;
        }
    }
    static final KeyMapping LOCK = key("lock", GLFW.GLFW_KEY_H);

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.soulsmoves." + name, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM, code, "key.categories.soulsmoves");
    }

    @Mod.EventBusSubscriber(modid = SoulsMoves.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void setup(FMLClientSetupEvent e) {
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 42, player -> new ModifierLayer<IAnimation>());
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LONG_LAYER, 1600, player -> new ModifierLayer<IAnimation>());
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(STANCE_LAYER, 1100, player -> new ModifierLayer<IAnimation>());
        }
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) { e.register(HEAVY); e.register(ROLL); e.register(LOCK); }
        @SubscribeEvent
        public static void layers(EntityRenderersEvent.AddLayers e) { Trail.addLayers(e); }
    }

    @SuppressWarnings("unchecked")
    private static ModifierLayer<IAnimation> layer(AbstractClientPlayer p, ResourceLocation id) {
        return (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(p).get(id);
    }

    private static boolean longsword(AbstractClientPlayer p) { return Weapons.isLongsword(p.getMainHandItem()); }

    private static boolean spear(AbstractClientPlayer p) { return Weapons.isSpear(p.getMainHandItem()); }

    private static boolean katana(AbstractClientPlayer p) { return Weapons.isKatana(p.getMainHandItem()); }

    /** A katana do mod "armas" usa o botão direito para os cortes no ar, então não entra em defesa. */
    private static boolean armasKatana(ItemStack stack) {
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null && id.toString().equals("armas:katana");
    }

    /** Nome da postura/moveset próprio da arma na mão, ou null se ela não tiver um. */
    private static String family(AbstractClientPlayer p) {
        return katana(p) ? "katana" : longsword(p) ? "longsword" : spear(p) ? "spear" : null;
    }

    /** Com escudo na outra mão, espada longa e lança usam o moveset de uma mão. */
    private static String variant(AbstractClientPlayer p) {
        if (katana(p)) return "";      // a katana é sempre de duas mãos
        return Weapons.isShield(p.getOffhandItem()) ? "_shield" : "";
    }

    private static KeyframeAnimationPlayer animation(String name) {
        KeyframeAnimation anim = PlayerAnimationRegistry.getAnimation(new ResourceLocation(SoulsMoves.ID, name));
        return anim == null ? null : (KeyframeAnimationPlayer) new KeyframeAnimationPlayer(anim);
    }

    /** Postura parada da espada longa: só braços e espada, as pernas continuam andando. */
    private static void stance(AbstractClientPlayer p, boolean defending) {
        var layer = layer(p, STANCE_LAYER);
        if (layer == null) return;
        String family = family(p);
        // o mod "armas" marca quem está descansando a espada no ombro ou na bainha
        boolean show = family != null && !p.getPersistentData().getBoolean("armas_descanso") && !defending && !ACTIVE.containsKey(p.getId()) && !p.isUsingItem()
                && !p.swinging && !p.isSwimming() && !p.isFallFlying() && !p.isSleeping() && !p.isPassenger();
        String name = show ? family + "_idle" + variant(p) : null;
        if (Objects.equals(name, STANCES.get(layer))) return;
        STANCES.put(layer, name);
        var anim = name == null ? null : animation(name);
        if (anim != null) anim.setFirstPersonMode(FirstPersonMode.NONE);
        layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(4, Ease.INOUTSINE), anim);
    }

    @SuppressWarnings("unchecked")
    static void play(int entity, Move move, float yaw) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(entity) instanceof AbstractClientPlayer p)) return;
        boolean longa = family(p) != null;
        var layer = layer(p, longa ? LONG_LAYER : LAYER);
        var other = layer(p, longa ? LAYER : LONG_LAYER);
        if (other != null) other.setAnimation(null);
        String name = move.name().startsWith("LONGSWORD") || move.name().startsWith("SPEAR") ? move.id() + variant(p) : move.id();
        KeyframeAnimation anim = PlayerAnimationRegistry.getAnimation(new ResourceLocation(SoulsMoves.ID, name));
        if (layer == null || anim == null) return;

        // modificador de velocidade (usado no hit-stop), um por camada
        SpeedModifier speed = SPEEDS.get(layer);
        if (speed == null) {
            speed = new SpeedModifier(1F);
            layer.addModifierBefore(speed);
            SPEEDS.put(layer, speed);
        }
        speed.speed = 1F;

        // FirstPersonMode.NONE: a primeira pessoa continua igual à do jogo
        var anim3rd = new KeyframeAnimationPlayer(anim).setFirstPersonMode(FirstPersonMode.NONE);
        Active before = ACTIVE.get(entity);
        if (before != null && before.move.spin) layer.setAnimation(anim3rd); // misturar após um giro "desgiraria"
        else layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(2, Ease.INOUTSINE), anim3rd);

        Active a = new Active();
        a.move = move; a.yaw = yaw; a.speed = speed; a.swing = ++swingCounter;
        ACTIVE.put(entity, a);
    }

    static void hitStop(int entity, int ticks) {
        Active a = ACTIVE.get(entity);
        if (a == null) return;
        a.hitStop = ticks;
        a.speed.speed = 0.08F;
    }

    private static boolean weapon(ItemStack stack) { return Weapons.isWeapon(stack); }

    private static void send(LocalPlayer p, int type) {
        // a entrada pode estar reduzida durante o golpe: ler as teclas direto
        Minecraft mc = Minecraft.getInstance();
        float f = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
        float l = (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);
        boolean moving = f != 0 || l != 0;
        float yaw = moving ? p.getYRot() - (float) Math.toDegrees(Math.atan2(l, f)) : p.getYRot();
        // ponto exato onde a mira (crosshair) está apontando
        net.minecraft.world.phys.Vec3 mira = mc.hitResult != null
                ? mc.hitResult.getLocation()
                : p.getEyePosition().add(p.getLookAngle().scale(24));
        SoulsMoves.NET.sendToServer(new SoulsMoves.Request(type, yaw, moving,
                mira.x, mira.y, mira.z));
    }

    @Mod.EventBusSubscriber(modid = SoulsMoves.ID, value = Dist.CLIENT)
    public static final class Events {
        /** No chão e olhando para um bloco (sem estar lutando), o clique minera. */
        private static boolean mining(Minecraft mc) {
            return mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK
                    && mc.player.onGround() && !ACTIVE.containsKey(mc.player.getId()) && !mc.player.isSprinting();
        }

        @SubscribeEvent
        public static void attack(InputEvent.InteractionKeyMappingTriggered e) {
            Minecraft mc = Minecraft.getInstance();
            if (!e.isAttack() || mc.player == null || !weapon(mc.player.getMainHandItem()) || mining(mc)) return;
            e.setSwingHand(false);
            e.setCanceled(true);
        }

        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) { ACTIVE.clear(); SPEEDS.clear(); STANCES.clear(); Trail.clear(); return; }
            if (e.phase != TickEvent.Phase.START || mc.isPaused()) return;
            LocalPlayer p = mc.player;
            // lê o clique antes do jogo consumir
            if (mc.screen == null && weapon(p.getMainHandItem()) && !mining(mc)) {
                boolean clicked = false;
                while (mc.options.keyAttack.consumeClick()) clicked = true;
                if (clicked) send(p, SoulsMoves.LIGHT);
            }
            while (HEAVY.consumeClick()) send(p, SoulsMoves.HEAVY);
            while (ROLL.consumeClick()) {
                // Adicional Dash (tecla N): se o Alt estiver em modo Dash,
                // quem age e o mod Dash, nao o rolamento daqui.
                if (!dashAtivo()) send(p, SoulsMoves.DODGE);
            }
            while (LOCK.consumeClick()) LockOn.toggle();
            // defesa/parry só com arma: escudo tem a defesa própria dele
            boolean defendendo = mc.screen == null && mc.options.keyUse.isDown()
                    && weapon(p.getMainHandItem())
                    && !armasKatana(p.getMainHandItem())
                    && !Weapons.isShield(p.getMainHandItem())
                    && !Weapons.isShield(p.getOffhandItem());
            if (defendendo != defendendoAntes) {
                defendendoAntes = defendendo;
                if (defendendo) {
                    boolean longa = longsword(p) || katana(p);
                    var layer = layer(p, longa ? LONG_LAYER : LAYER);
                    var anim = animation(katana(p) ? "katana_guard" : longa ? "longsword_guard" : "guard");
                    if (layer != null && anim != null) {
                        anim.setFirstPersonMode(FirstPersonMode.NONE);
                        layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(2, Ease.INOUTSINE), anim);
                    }
                } else {
                    var layer = layer(p, LAYER);
                    if (layer != null) layer.setAnimation(null);
                    var longLayer = layer(p, LONG_LAYER);
                    if (longLayer != null) longLayer.setAnimation(null);
                }
                SoulsMoves.NET.sendToServer(new SoulsMoves.Request(
                        defendendo ? SoulsMoves.DEFEND_ON : SoulsMoves.DEFEND_OFF,
                        p.getYRot(), false, 0, 0, 0));
            }

            // Arco normal animado: enquanto puxa a corda, pose soulslike.
            boolean puxandoArco = p.isUsingItem() && Weapons.isBow(p.getUseItem());
            if (puxandoArco != puxandoArcoAntes && !ACTIVE.containsKey(p.getId())) {
                puxandoArcoAntes = puxandoArco;
                var layer = (ModifierLayer<IAnimation>) PlayerAnimationAccess
                        .getPlayerAssociatedData(p).get(LAYER);
                if (layer != null) {
                    if (puxandoArco) {
                        var anim = PlayerAnimationRegistry.getAnimation(
                                new ResourceLocation(SoulsMoves.ID, "bow_draw"));
                        if (anim != null) layer.replaceAnimationWithFade(
                                AbstractFadeModifier.standardFadeIn(2, Ease.INOUTSINE),
                                new KeyframeAnimationPlayer(anim)
                                        .setFirstPersonMode(FirstPersonMode.NONE));
                    } else {
                        layer.setAnimation(null);
                    }
                }
            }

            for (Iterator<Map.Entry<Integer, Active>> it = ACTIVE.entrySet().iterator(); it.hasNext(); ) {
                var entry = it.next();
                Active a = entry.getValue();
                if (a.hitStop > 0) {
                    if (--a.hitStop == 0) a.speed.speed = 1F;
                    continue;
                }
                a.age++;
                if (entry.getKey() == p.getId()) local(mc, p, a);
                if (a.age >= a.move.length) it.remove();
            }

            for (AbstractClientPlayer other : mc.level.players()) stance(other, other == p && defendendo);
        }

        /** Movimento do próprio jogador: rolamento, avanço dos golpes e mergulho. */
        private static void local(Minecraft mc, LocalPlayer p, Active a) {
            Move m = a.move;
            Vec3 dir = Vec3.directionFromRotation(0, a.yaw);
            double vy = p.getDeltaMovement().y;
            if (m == Move.ROLL && a.age <= 11) {
                double s = 0.58 - a.age * 0.033;
                p.setDeltaMovement(dir.x * s, vy, dir.z * s);
            } else if (m == Move.BACKSTEP && a.age <= 6) {
                double s = -(0.55 - a.age * 0.06);
                Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
                p.setDeltaMovement(look.x * s, vy, look.z * s);
            } else if (m.isAir()) {
                p.setDeltaMovement(p.getDeltaMovement().x * 0.8, a.age < 4 ? 0.12 : -1.1, p.getDeltaMovement().z * 0.8);
            } else if (a.age == m.lungeAt && m.lunge > 0 && p.onGround()) {
                Vec3 step = Vec3.directionFromRotation(0, p.getYRot()).scale(m.lunge);
                p.setDeltaMovement(p.getDeltaMovement().add(step));
            }
            // em primeira pessoa, só o balanço normal da mão, no momento do golpe
            if (mc.options.getCameraType().isFirstPerson()) {
                for (int h : m.hits) if (a.age == Math.max(1, h - 2)) p.swing(InteractionHand.MAIN_HAND);
            }
        }

        @SubscribeEvent
        public static void slow(MovementInputUpdateEvent e) {
            Active a = ACTIVE.get(e.getEntity().getId());
            if (a == null) return;
            float k = a.move.isDodge() || a.move.isAir() ? 0F : a.age >= a.move.chain ? 0.7F : 0.2F;
            e.getInput().forwardImpulse *= k;
            e.getInput().leftImpulse *= k;
            if (a.age < a.move.cancel) e.getInput().jumping = false;
        }

        /** Vira o corpo (não a câmera) para a direção do golpe ou da esquiva. */
        @SubscribeEvent
        public static void face(RenderPlayerEvent.Pre e) {
            Active a = ACTIVE.get(e.getEntity().getId());
            if (a == null) return;
            var p = e.getEntity();
            float yaw = a.move == Move.ROLL ? a.yaw : p.getViewYRot(e.getPartialTick());
            p.yBodyRot = yaw;
            p.yBodyRotO = yaw;
            Trail.beforePlayer(p, e.getPoseStack());
        }

        @SubscribeEvent
        public static void world(RenderLevelStageEvent e) { Trail.render(e); }
    }
}
