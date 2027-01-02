package dev.souls.moves;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Lanças do esboço do Jason: cabo longo, amarração e lâmina em folha.
 * Dano e durabilidade (ataques até quebrar) por material, velocidade
 * 0,3% mais rápida que a espada (espada 1.6 -> lança 1.6048).
 */
public final class Spears {
    private static final DeferredRegister<Item> ITENS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SoulsMoves.ID);

    private record Material(String nome, int dano, int durabilidade) {}

    private static final Material[] MATERIAIS = {
            new Material("wooden", 6, 100),
            new Material("stone", 7, 115),
            new Material("golden", 8, 50),
            new Material("iron", 9, 185),
            new Material("diamond", 10, 220),
            new Material("netherite", 11, 300),
    };

    public static final RegistryObject<Item>[] LANCAS = registrar();

    @SuppressWarnings("unchecked")
    private static RegistryObject<Item>[] registrar() {
        RegistryObject<Item>[] lancas = new RegistryObject[MATERIAIS.length];
        for (int i = 0; i < MATERIAIS.length; i++) {
            Material m = MATERIAIS[i];
            Tier tier = new Tier() {
                @Override public int getUses() { return m.durabilidade(); }
                @Override public float getSpeed() { return 2.0f; }
                @Override public float getAttackDamageBonus() { return m.dano() - 1f; }
                @Override public int getLevel() { return 2; }
                @Override public int getEnchantmentValue() { return 14; }
                @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
            };
            // SwordItem: dano total = 1 + bonus do tier + bonus do item (0)
            lancas[i] = ITENS.register(m.nome() + "_spear",
                    () -> new SwordItem(tier, 0, -2.3952f, new Item.Properties()));
        }
        return lancas;
    }

    public static void registrar(IEventBus bus) {
        ITENS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.COMBAT) {
                for (RegistryObject<Item> lanca : LANCAS) e.accept(lanca.get());
            }
        });
    }

    private Spears() {}
}
