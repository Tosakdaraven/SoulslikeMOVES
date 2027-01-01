package dev.souls.moves;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;
import java.util.*;

/** Regras no servidor: combo, stamina, janela de acerto e invencibilidade do rolamento. */
public final class Combat {
    private static final class State {
        Move move; ItemStack weapon = ItemStack.EMPTY;
        int age, combo, comboWindow, queued = -1, regenDelay;
        float stamina = 100, sent = -1;
    }
    private static final Map<UUID, State> STATES = new HashMap<>();

    static void request(ServerPlayer p, int type) {
        if (type < 0 || type > 2 || p.isSpectator() || !p.isAlive() || p.isPassenger()) return;
        State s = STATES.computeIfAbsent(p.getUUID(), k -> new State());
        if (s.move != null) {
            // guarda o comando apertado no fim do golpe (input buffer)
            if (s.move.length - s.age <= 8) s.queued = type;
            return;
        }
        start(p, s, type);
    }

    private static void start(ServerPlayer p, State s, int type) {
        ItemStack item = p.getMainHandItem();
        Move m;
        if (type == 2) {
            if (!p.onGround()) return;
            m = Move.ROLL;
        } else if (item.getItem() instanceof SwordItem) {
            Move[] combo = {Move.SWORD_1, Move.SWORD_2, Move.SWORD_3};
            if (s.comboWindow <= 0) s.combo = 0;
            m = type == 1 ? Move.SWORD_HEAVY : combo[s.combo % 3];
        } else if (item.getItem() instanceof AxeItem) {
            if (s.comboWindow <= 0) s.combo = 0;
            m = type == 1 ? Move.AXE_HEAVY : (s.combo % 2 == 0 ? Move.AXE_1 : Move.AXE_2);
        } else return;
        if (s.stamina <= 0) return; // como em souls: basta ter um pouco para agir
        s.stamina = Math.max(0, s.stamina - m.stamina);
        s.regenDelay = 20;
        s.combo = type == 0 ? s.combo + 1 : 0;
        s.move = m; s.age = 0; s.weapon = item;
        SoulsMoves.broadcast(p, m);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        State s = STATES.computeIfAbsent(p.getUUID(), k -> new State());
        if (s.move != null) {
            s.age++;
            boolean sameWeapon = s.weapon == p.getMainHandItem();
            if (s.move != Move.ROLL && s.age == s.move.impact && sameWeapon) hit(p, s.move);
            if (s.age >= s.move.length) {
                s.move = null;
                s.comboWindow = 12;
                if (s.queued >= 0) { int q = s.queued; s.queued = -1; start(p, s, q); }
            }
        } else if (s.comboWindow > 0) s.comboWindow--;
        if (s.regenDelay > 0) s.regenDelay--;
        else if (s.move == null) s.stamina = Math.min(100, s.stamina + 2F);
        if (s.sent != s.stamina) {
            s.sent = s.stamina;
            SoulsMoves.NET.send(PacketDistributor.PLAYER.with(() -> p), new SoulsMoves.Stamina(s.stamina));
        }
    }

    private static void hit(ServerPlayer p, Move m) {
        double reach = m == Move.SWORD_HEAVY ? 4.2 : 3.4;
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        double minDot = Math.cos(Math.toRadians(m.arc / 2.0));
        boolean landed = false;
        for (LivingEntity t : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(reach, 1.5, reach))) {
            if (t == p || !t.isAlive() || p.isAlliedTo(t) || !p.hasLineOfSight(t)) continue;
            if (t instanceof Player other && !p.canHarmPlayer(other)) continue;
            Vec3 to = t.position().subtract(p.position()).multiply(1, 0, 1);
            if (to.length() - t.getBbWidth() / 2 > reach) continue;
            if (m.arc < 360 && to.lengthSqr() > 0.01 && to.normalize().dot(look) < minDot) continue;
            float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * m.damage
                    + EnchantmentHelper.getDamageBonus(p.getMainHandItem(), t.getMobType());
            if (t.hurt(p.damageSources().playerAttack(p), dmg)) {
                t.knockback(m.damage * 0.35, -to.x, -to.z);
                landed = true;
            }
        }
        if (landed) p.getMainHandItem().hurtAndBreak(1, p, x -> x.broadcastBreakEvent(EquipmentSlot.MAINHAND));
    }

    @SubscribeEvent
    public static void iframes(LivingAttackEvent e) {
        State s = STATES.get(e.getEntity().getUUID());
        if (s != null && s.move == Move.ROLL && s.age >= 1 && s.age <= 9
                && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { STATES.remove(e.getEntity().getUUID()); }
}
