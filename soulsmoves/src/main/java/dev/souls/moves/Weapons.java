package dev.souls.moves;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraftforge.registries.ForgeRegistries;

/** Reconhece espadas e machados de qualquer mod: classe, tags do Forge e nome no registro. */
public final class Weapons {
    private static final TagKey<Item> SWORDS = TagKey.create(Registries.ITEM,
            new ResourceLocation("forge", "tools/swords"));
    private static final TagKey<Item> AXES = TagKey.create(Registries.ITEM,
            new ResourceLocation("forge", "tools/axes"));

    private Weapons() {}

    public static boolean isSpear(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return nameHas(stack.getItem(), "spear", "lanca", "lança", "pike", "halberd", "trident");
    }

    public static boolean isLongsword(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return nameHas(stack.getItem(), "longsword", "long_sword", "espada_longa",
                "espadalonga", "greatsword", "espada_grande", "claymore", "zweihander");
    }

    public static boolean isKatana(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return nameHas(stack.getItem(), "katana");
    }

    public static boolean isSword(ItemStack stack) {
        if (stack.isEmpty() || isSpear(stack) || isLongsword(stack) || isKatana(stack)) return false;
        Item item = stack.getItem();
        if (item instanceof SwordItem || stack.is(SWORDS)) return true;
        return isWeaponLike(stack) && nameHas(item, "sword", "blade", "katana", "rapier",
                "saber", "sabre", "longsword", "greatsword", "dagger", "espada", "lamina");
    }

    public static boolean isAxe(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (item instanceof AxeItem || stack.is(AXES)) return true;
        return isWeaponLike(stack) && nameHas(item, "axe", "hatchet", "machado");
    }

    public static boolean isBow(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (item instanceof net.minecraft.world.item.BowItem) return true;
        return nameHas(item, "bow", "arco");
    }

    public static boolean isShield(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.getItem() instanceof net.minecraft.world.item.ShieldItem) return true;
        return nameHas(stack.getItem(), "shield", "escudo");
    }

    public static boolean isWeapon(ItemStack stack) {
        return isSword(stack) || isAxe(stack) || isSpear(stack) || isLongsword(stack) || isKatana(stack);
    }

    private static boolean isWeaponLike(ItemStack stack) {
        if (stack.getItem() instanceof TieredItem) return true;
        return stack.getAttributeModifiers(EquipmentSlot.MAINHAND)
                .containsKey(Attributes.ATTACK_DAMAGE);
    }

    private static boolean nameHas(Item item, String... words) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
        String name = (id == null ? "" : id.getPath()) + " " + item.getClass().getSimpleName().toLowerCase();
        for (String w : words) if (name.contains(w)) return true;
        return false;
    }
}
