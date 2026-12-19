
package dev.n0static.fakeplayers;

import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.entity.Player;

public final class UnstableKit {

    private UnstableKit() {}

    public static void apply(Player bot, int variant) {
        PlayerInventory inv = bot.getInventory();
        inv.clear();
        inv.setArmorContents(null);

        inv.setHelmet(enchanted(Material.NETHERITE_HELMET));
        inv.setChestplate(enchanted(Material.NETHERITE_CHESTPLATE));
        inv.setLeggings(enchanted(Material.NETHERITE_LEGGINGS));
        inv.setBoots(enchanted(Material.NETHERITE_BOOTS));

        inv.setItem(0, enchanted(Material.NETHERITE_SWORD));
        inv.setItem(1, new ItemStack(Material.END_CRYSTAL, 64));
        inv.setItem(2, new ItemStack(Material.OBSIDIAN, 64));
        inv.setItem(3, new ItemStack(Material.TOTEM_OF_UNDYING, 1));
        inv.setItem(4, new ItemStack(Material.ENDER_PEARL, 16));
        inv.setItem(5, new ItemStack(Material.GOLDEN_APPLE, 16));
        inv.setItem(6, new ItemStack(Material.EXPERIENCE_BOTTLE, 64));
        inv.setItem(7, new ItemStack(Material.END_CRYSTAL, 64));
        inv.setItem(8, enchanted(Material.NETHERITE_PICKAXE));

        if (variant % 2 == 0) {
            inv.setItem(3, new ItemStack(Material.TOTEM_OF_UNDYING, 1));
            inv.setItem(5, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 4));
        }

        inv.setItemInOffHand(new ItemStack(Material.TOTEM_OF_UNDYING));
    }

    private static ItemStack enchanted(Material material) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            if (material.name().endsWith("_SWORD")
                    || material.name().endsWith("_PICKAXE")) {
                meta.addEnchant(Enchantment.SHARPNESS, 5, true);
            } else if (material.name().endsWith("_HELMET")
                    || material.name().endsWith("_CHESTPLATE")
                    || material.name().endsWith("_LEGGINGS")
                    || material.name().endsWith("_BOOTS")) {
                meta.addEnchant(Enchantment.PROTECTION, 4, true);
            }

            item.setItemMeta(meta);
        }

        return item;
    }
}
