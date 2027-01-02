package dev.souls.moves;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import java.util.*;

/** Regras no servidor: combos, cancelamentos, janelas de acerto e invencibilidade da esquiva. */
public final class Combat {
    private static final Move[] SWORD = {Move.SWORD_1, Move.SWORD_2, Move.SWORD_3, Move.SWORD_4, Move.SWORD_5};
    private static final Move[] AXE = {Move.AXE_1, Move.AXE_2, Move.AXE_3, Move.AXE_4};
    private static final Move[] DUAL_SWORD = {Move.DUAL_SWORD_1, Move.DUAL_SWORD_2,
            Move.DUAL_SWORD_3, Move.DUAL_SWORD_4, Move.DUAL_SWORD_5};
    private static final Move[] DUAL_AXE = {Move.DUAL_AXE_1, Move.DUAL_AXE_2,
            Move.DUAL_AXE_3, Move.DUAL_AXE_4};
    private static final Move[] SPEAR = {Move.SPEAR_1, Move.SPEAR_2, Move.SPEAR_3, Move.SPEAR_4};
    private static final Move[] LONGSWORD = {Move.LONGSWORD_1, Move.LONGSWORD_2,
            Move.LONGSWORD_3, Move.LONGSWORD_4};
    private static final Move[] KATANA = {Move.KATANA_1, Move.KATANA_2, Move.KATANA_3, Move.KATANA_4};
    private static final int COMBO_WINDOW = 14;

    private static final class State {
        Move move; ItemStack weapon = ItemStack.EMPTY;
        int age, combo, comboWindow, afterDodge, afterHeavy, hitStop;
        long defendStart = -1;
        final Set<Integer> jaAcertou = new HashSet<>();
        SoulsMoves.Request queued;
        net.minecraft.world.phys.Vec3 mira;
    }
    private static final Map<UUID, State> STATES = new HashMap<>();

    static void request(ServerPlayer p, SoulsMoves.Request r) {
        if (r.type() == SoulsMoves.DEFEND_ON || r.type() == SoulsMoves.DEFEND_OFF) {
            State st = STATES.computeIfAbsent(p.getUUID(), k -> new State());
            st.defendStart = r.type() == SoulsMoves.DEFEND_ON
                    ? p.level().getGameTime() : -1;
            if (r.type() == SoulsMoves.DEFEND_ON) {
                p.displayClientMessage(Component.literal("§bDefendendo"), true);
            }
            return;
        }
        if (r.type() < 0 || r.type() > 2 || !Float.isFinite(r.yaw())
                || p.isSpectator() || !p.isAlive() || p.isPassenger()) return;
        State s = STATES.computeIfAbsent(p.getUUID(), k -> new State());
        if (s.move == null) { start(p, s, r); return; }
        if (s.move.isAir()) return;
        s.queued = r; // o último comando apertado fica guardado (input buffer)
        tryQueued(p, s);
    }

    private static void tryQueued(ServerPlayer p, State s) {
        if (s.queued == null || s.move == null) return;
        int from = s.queued.type() == SoulsMoves.DODGE ? s.move.cancel : s.move.chain;
        if (s.age < from) return;
        SoulsMoves.Request r = s.queued;
        finish(s);
        start(p, s, r);
    }

    private static void finish(State s) {
        if (s.move == null) return;
        if (s.move.isDodge()) s.afterDodge = 8;
        if (s.move == Move.SWORD_HEAVY) s.afterHeavy = COMBO_WINDOW;
        s.comboWindow = COMBO_WINDOW;
        s.move = null; s.queued = null; s.hitStop = 0;
    }

    private static void start(ServerPlayer p, State s, SoulsMoves.Request r) {
        ItemStack item = p.getMainHandItem();
        Move m;
        if (r.type() == SoulsMoves.DODGE) {
            if (!p.onGround()) return;
            m = r.moving() ? Move.ROLL : Move.BACKSTEP;
        } else {
            boolean spear = Weapons.isSpear(item);
            boolean longa = Weapons.isLongsword(item);
            boolean sword = Weapons.isSword(item);
            boolean katana = Weapons.isKatana(item);
            if (Weapons.isBow(item)) {
                if (r.type() != SoulsMoves.HEAVY) return;
                m = Move.BOW_HEAVY;
                s.mira = new Vec3(r.alvoX(), r.alvoY(), r.alvoZ());
                s.afterDodge = 0; s.afterHeavy = 0; s.combo = 0;
                s.move = m; s.age = 0; s.weapon = item; s.jaAcertou.clear();
                SoulsMoves.broadcast(p, new SoulsMoves.Play(p.getId(), m.ordinal(), r.yaw()));
                return;
            }
            if (!sword && !spear && !longa && !katana && !Weapons.isAxe(item)) return;
            boolean airborne = !p.onGround() && !p.getAbilities().flying && !p.isFallFlying()
                    && !p.isInWater() && !p.onClimbable();
            if (s.comboWindow <= 0) s.combo = 0;
            if (airborne) {
                m = katana ? Move.KATANA_1 : longa ? Move.LONGSWORD_3 : spear ? Move.SPEAR_3 : sword ? Move.SWORD_AIR : Move.AXE_AIR;
            } else if (s.afterDodge > 0) {
                m = katana ? Move.KATANA_2 : longa ? Move.LONGSWORD_1 : spear ? Move.SPEAR_1 : sword ? Move.SWORD_ROLL : Move.AXE_ROLL;
            } else if (r.type() == SoulsMoves.HEAVY) {
                m = katana ? Move.KATANA_HEAVY : longa ? Move.LONGSWORD_HEAVY : spear ? Move.SPEAR_HEAVY : !sword ? Move.AXE_HEAVY : s.afterHeavy > 0 ? Move.SWORD_LAUNCH : Move.SWORD_HEAVY;
            } else if (p.isSprinting() && s.combo == 0) {
                m = katana ? Move.KATANA_3 : longa ? Move.LONGSWORD_2 : spear ? Move.SPEAR_1 : sword ? Move.SWORD_RUN : Move.AXE_RUN;
            } else {
                boolean dual = sword ? Weapons.isSword(p.getOffhandItem())
                        : Weapons.isAxe(p.getOffhandItem());
                Move[] combo = katana ? KATANA : longa ? LONGSWORD : spear ? SPEAR : dual ? (sword ? DUAL_SWORD : DUAL_AXE)
                        : (sword ? SWORD : AXE);
                m = combo[s.combo % combo.length];
                s.combo++;
            }
            if (r.type() == SoulsMoves.HEAVY) s.combo = 0;
        }
        s.afterDodge = 0; s.afterHeavy = 0;
        s.move = m; s.age = 0; s.weapon = item; s.jaAcertou.clear();
        SoulsMoves.broadcast(p, new SoulsMoves.Play(p.getId(), m.ordinal(), r.yaw()));
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        State s = STATES.computeIfAbsent(p.getUUID(), k -> new State());
        if (s.afterDodge > 0) s.afterDodge--;
        if (s.afterHeavy > 0) s.afterHeavy--;
        if (s.move == null) {
            if (s.comboWindow > 0) s.comboWindow--;
            return;
        }
        if (!p.isAlive()) { s.move = null; s.queued = null; return; }
        if (s.hitStop > 0) { s.hitStop--; return; }
        s.age++;
        Move m = s.move;
        boolean sameWeapon = s.weapon == p.getMainHandItem();

        if (m.isAir()) { // mergulha até tocar o chão e então esmaga
            p.fallDistance = 0;
            if (p.onGround() && s.age >= 2 && sameWeapon) {
                s.move = m == Move.SWORD_AIR ? Move.SWORD_LAND : Move.AXE_LAND;
                s.age = 0;
                SoulsMoves.broadcast(p, new SoulsMoves.Play(p.getId(), s.move.ordinal(), p.getYRot()));
                slam(p);
            } else if (s.age >= m.length || p.isInWater() || !sameWeapon) finish(s);
            return;
        }

        if (!m.isDodge() && sameWeapon) {
            if (s.age == m.trailStart + 1) {
                boolean axe = Weapons.isAxe(s.weapon);
                sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F, (axe ? 0.65F : 1.05F) + p.getRandom().nextFloat() * 0.2F);
            }
            for (int h : m.hits) if (s.age == h) {
                if (m == Move.BOW_HEAVY) chuvaDeFlechas(p, s);
                else if (hit(p, m, s)) {
                    s.hitStop = m.damage >= 1.4F ? 3 : 2;
                    SoulsMoves.broadcast(p, new SoulsMoves.HitStop(p.getId(), s.hitStop));
                }
                if (m == Move.AXE_4 || m == Move.SWORD_5 || m == Move.AXE_RUN) slam(p);
            }
        }
        if (s.age >= m.length) {
            SoulsMoves.Request r = s.queued;
            finish(s);
            if (r != null) start(p, s, r);
        } else tryQueued(p, s);
    }

    /** Pesado do arco: 3 flechas caem no ponto exato da mira do player. */
    private static void chuvaDeFlechas(ServerPlayer p, State s) {
        if (!(p.level() instanceof ServerLevel mundo)) return;
        Vec3 centro = s.mira != null ? s.mira
                : p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(12));
        // se tem inimigo pertinho do ponto mirado, crava nele
        LivingEntity perto = null;
        double menor = 9.0;
        for (LivingEntity t : mundo.getEntitiesOfClass(LivingEntity.class,
                new net.minecraft.world.phys.AABB(centro, centro).inflate(3))) {
            if (t == p || !t.isAlive() || p.isAlliedTo(t)) continue;
            if (t instanceof Player outro && !p.canHarmPlayer(outro)) continue;
            double d = t.position().distanceToSqr(centro);
            if (d < menor) { menor = d; perto = t; }
        }
        if (perto != null) centro = perto.position();
        sound(p, SoundEvents.ARROW_SHOOT, 1.0F, 0.8F);
        for (int i = -1; i <= 1; i++) {
            net.minecraft.world.entity.projectile.Arrow flecha =
                    new net.minecraft.world.entity.projectile.Arrow(mundo, p);
            flecha.setPos(centro.x + i * 0.7, centro.y + 14, centro.z + (i % 2) * 0.7);
            flecha.setDeltaMovement(0, -1.6, 0);
            flecha.setBaseDamage(6.0);
            flecha.setCritArrow(true);
            flecha.pickup = net.minecraft.world.entity.projectile.AbstractArrow.Pickup.CREATIVE_ONLY;
            mundo.addFreshEntity(flecha);
        }
        mundo.sendParticles(ParticleTypes.CRIT, centro.x, centro.y + 13, centro.z,
                18, 0.8, 0.3, 0.8, 0.05);
    }

    private static boolean hit(ServerPlayer p, Move m, State s) {
        double reach = m.reach;
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        double minDot = Math.cos(Math.toRadians(m.arc / 2.0));
        boolean landed = false;
        for (LivingEntity t : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(reach, 1.5, reach))) {
            if (t == p || !t.isAlive() || p.isAlliedTo(t) || !p.hasLineOfSight(t)
                    || s.jaAcertou.contains(t.getId())) continue;
            if (t instanceof Player other && !p.canHarmPlayer(other)) continue;
            Vec3 to = t.position().subtract(p.position()).multiply(1, 0, 1);
            if (to.length() - t.getBbWidth() / 2 > reach) continue;
            if (m.arc < 360 && to.lengthSqr() > 0.01 && to.normalize().dot(look) < minDot) continue;
            float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * m.damage
                    + EnchantmentHelper.getDamageBonus(p.getMainHandItem(), t.getMobType());
            // sem isso, os golpes rápidos do combo seriam ignorados pela invulnerabilidade
            t.invulnerableTime = 0;
            if (t.hurt(p.damageSources().playerAttack(p), dmg)) {
                s.jaAcertou.add(t.getId());
                int fire = EnchantmentHelper.getFireAspect(p);
                if (fire > 0) t.setSecondsOnFire(fire * 4);
                t.knockback(m.knockback, -to.x, -to.z);
                if (m.lift > 0) {
                    Vec3 v = t.getDeltaMovement();
                    t.setDeltaMovement(v.x, m.lift, v.z);
                }
                t.hurtMarked = true;
                ((ServerLevel) p.level()).sendParticles(ParticleTypes.CRIT,
                        t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ(), 14, 0.2, 0.25, 0.2, 0.45);
                landed = true;
            }
        }
        if (landed) {
            sound(p, m.damage >= 1.4F ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.PLAYER_ATTACK_STRONG, 0.9F, 0.85F);
            p.getMainHandItem().hurtAndBreak(1, p, x -> x.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        }
        return landed;
    }

    /** Poeira e estrondo no chão (não quebra blocos). */
    private static void slam(ServerPlayer p) {
        BlockState ground = p.level().getBlockState(p.blockPosition().below());
        if (ground.isAir()) return;
        Vec3 c = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(1.2));
        ((ServerLevel) p.level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
                c.x, p.getY() + 0.1, c.z, 40, 0.8, 0.05, 0.8, 0.15);
        sound(p, SoundEvents.ANVIL_LAND, 0.25F, 0.6F);
    }

    private static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, volume, pitch);
    }

    @SubscribeEvent
    public static void iframes(LivingAttackEvent e) {
        State s = STATES.get(e.getEntity().getUUID());
        if (s == null || s.move == null || !s.move.isDodge() || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        int last = s.move == Move.ROLL ? 10 : 7;
        if (s.age >= 1 && s.age <= last) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { STATES.remove(e.getEntity().getUUID()); }

    /** Mobs segurando espada ou machado (de qualquer mod) balançam a arma ao atacar. */
    @SubscribeEvent
    public static void mobSwing(LivingAttackEvent e) {
        if (e.getSource().getEntity() instanceof LivingEntity mob
                && !(mob instanceof Player)
                && Weapons.isWeapon(mob.getMainHandItem())) {
            mob.swing(InteractionHand.MAIN_HAND, true);
        }
    }

    /** Defesa com botão direito segurando espada/machado: metade do dano.
     *  Se o golpe chegar nos primeiros instantes da defesa, é parry:
     *  dano zerado e o atacante fica atordoado por 1 segundo. */
    @SubscribeEvent
    public static void defense(LivingHurtEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        State s = STATES.get(p.getUUID());
        if (s == null || s.defendStart < 0) return;
        if (!Weapons.isWeapon(p.getMainHandItem())
                || Weapons.isShield(p.getMainHandItem())
                || Weapons.isShield(p.getOffhandItem())) return;
        if (!(e.getSource().getEntity() instanceof LivingEntity attacker)) return;
        // precisa estar de frente para quem atacou
        net.minecraft.world.phys.Vec3 dir = attacker.position().subtract(p.position()).normalize();
        if (p.getLookAngle().multiply(1,0,1).normalize().dot(dir.multiply(1,0,1).normalize()) < -0.2) return;
        long agora = p.level().getGameTime();
        if (agora - s.defendStart <= 10) {
            e.setCanceled(true);
            attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 10, false, true));
            attacker.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20, 10, false, true));
            attacker.setDeltaMovement(0, attacker.getDeltaMovement().y, 0);
            if (attacker instanceof net.minecraft.world.entity.Mob mob) mob.setTarget(null);
            p.displayClientMessage(Component.literal("§ePARRY!"), true);
            if (p.level() instanceof ServerLevel mundo) {
                net.minecraft.world.phys.Vec3 meio = p.position().add(
                        p.getLookAngle().multiply(1, 0, 1).normalize().scale(0.8)).add(0, 1.2, 0);
                mundo.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,
                        meio.x, meio.y, meio.z, 24, 0.35, 0.35, 0.35, 0.25);
                mundo.sendParticles(net.minecraft.core.particles.ParticleTypes.FLASH,
                        meio.x, meio.y, meio.z, 1, 0, 0, 0, 0);
                mundo.sendParticles(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK,
                        meio.x, meio.y, meio.z, 2, 0.2, 0.2, 0.2, 0);
            }
            attacker.knockback(0.7, p.getX() - attacker.getX(), p.getZ() - attacker.getZ());
            SoulsMoves.broadcast(p, new SoulsMoves.HitStop(p.getId(), 3));
            p.level().playSound(null, p.blockPosition(),
                    net.minecraft.sounds.SoundEvents.ANVIL_LAND,
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 1.8F);
            s.defendStart = agora; // não encadeia parry segurando o botão
        } else {
            e.setAmount(e.getAmount() * 0.5F);
        }
    }
}
