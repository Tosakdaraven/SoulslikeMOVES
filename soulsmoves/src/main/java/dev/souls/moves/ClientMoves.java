package dev.souls.moves;

import com.mojang.blaze3d.platform.InputConstants;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

public final class ClientMoves {
    private static final ResourceLocation LAYER = new ResourceLocation(SoulsMoves.ID, "combat");
    static float stamina = 100;
    private static Move current;
    private static int age;
    private static float rollX, rollZ;

    static final KeyMapping HEAVY = key("heavy", GLFW.GLFW_KEY_R);
    static final KeyMapping ROLL = key("roll", GLFW.GLFW_KEY_LEFT_ALT);

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.soulsmoves." + name, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM, code, "key.categories.soulsmoves");
    }

    @Mod.EventBusSubscriber(modid = SoulsMoves.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void setup(FMLClientSetupEvent e) {
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 42, player -> new ModifierLayer<IAnimation>());
        }
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) { e.register(HEAVY); e.register(ROLL); }
    }

    @SuppressWarnings("unchecked")
    static void play(int entity, Move move) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(entity) instanceof AbstractClientPlayer p)) return;
        var layer = (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(p).get(LAYER);
        KeyframeAnimation anim = PlayerAnimationRegistry.getAnimation(new ResourceLocation(SoulsMoves.ID, move.id()));
        if (layer == null || anim == null) return;
        var player = new KeyframeAnimationPlayer(anim)
                .setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL)
                .setFirstPersonConfiguration(new FirstPersonConfiguration(true, true, true, true));
        if (move == Move.ROLL) player.setFirstPersonMode(FirstPersonMode.NONE);
        layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(3, Ease.INOUTSINE), player);
        if (p == mc.player) {
            current = move;
            age = 0;
            if (move == Move.ROLL) {
                LocalPlayer me = mc.player;
                float f = me.input.forwardImpulse, l = me.input.leftImpulse;
                if (f == 0 && l == 0) f = 1;
                Vec3 dir = new Vec3(l, 0, f).normalize().yRot(-me.getYRot() * ((float) Math.PI / 180F));
                rollX = (float) dir.x;
                rollZ = (float) dir.z;
                me.setYRot((float) Math.toDegrees(Math.atan2(-dir.x, dir.z))); // vira para onde rola
            }
        }
    }

    @Mod.EventBusSubscriber(modid = SoulsMoves.ID, value = Dist.CLIENT)
    public static final class Events {
        @SubscribeEvent
        public static void attack(InputEvent.InteractionKeyMappingTriggered e) {
            Minecraft mc = Minecraft.getInstance();
            if (!e.isAttack() || mc.player == null) return;
            var item = mc.player.getMainHandItem().getItem();
            if (!(item instanceof SwordItem || item instanceof AxeItem)) return;
            // olhando para um bloco: minerar normalmente
            if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK) return;
            e.setSwingHand(false);
            e.setCanceled(true);
        }

        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            Minecraft mc = Minecraft.getInstance();
            if (e.phase != TickEvent.Phase.START || mc.player == null || mc.isPaused()) return;
            var item = mc.player.getMainHandItem().getItem();
            boolean weapon = item instanceof SwordItem || item instanceof AxeItem;
            boolean block = mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
            // lê o clique antes do jogo consumir
            if (weapon && !block && mc.screen == null) {
                boolean clicked = false;
                while (mc.options.keyAttack.consumeClick()) clicked = true;
                if (clicked) SoulsMoves.NET.sendToServer(new SoulsMoves.Request(0));
            }
            while (HEAVY.consumeClick()) SoulsMoves.NET.sendToServer(new SoulsMoves.Request(1));
            while (ROLL.consumeClick()) SoulsMoves.NET.sendToServer(new SoulsMoves.Request(2));
            if (current == null) return;
            LocalPlayer p = mc.player;
            age++;
            if (current == Move.ROLL && age <= 9) {
                double speed = 0.55 - age * 0.035;
                p.setDeltaMovement(rollX * speed, p.getDeltaMovement().y, rollZ * speed);
            } else if (current != Move.ROLL && age == current.impact - 2 && p.onGround()) {
                Vec3 step = Vec3.directionFromRotation(0, p.getYRot()).scale(current == Move.SWORD_HEAVY ? 0.7 : 0.25);
                p.setDeltaMovement(p.getDeltaMovement().add(step));
            }
            if (age >= current.length) current = null;
        }

        @SubscribeEvent
        public static void slow(MovementInputUpdateEvent e) {
            if (current == null) return;
            float k = current == Move.ROLL ? 0F : 0.25F;
            e.getInput().forwardImpulse *= k;
            e.getInput().leftImpulse *= k;
            e.getInput().jumping = false;
        }

        @SubscribeEvent
        public static void hud(RenderGuiOverlayEvent.Post e) {
            if (!e.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) return;
            int x = e.getWindow().getGuiScaledWidth() / 2 - 91, y = e.getWindow().getGuiScaledHeight() - 62;
            if (stamina >= 100) return;
            e.getGuiGraphics().fill(x - 1, y - 1, x + 83, y + 5, 0xC0000000);
            e.getGuiGraphics().fill(x, y, x + (int) (82 * stamina / 100F), y + 4, 0xFF4CAF50);
        }
    }
}
