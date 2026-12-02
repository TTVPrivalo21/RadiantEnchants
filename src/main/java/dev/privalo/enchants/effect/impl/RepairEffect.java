package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import dev.privalo.enchants.enchant.Keys;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Map;

/** Self-repair: every activation the item carrying the enchantment recovers "durability" points. */
public final class RepairEffect implements EnchantEffect {

    private final Scaled durability;

    public RepairEffect(ConfigurationSection section) {
        this.durability = Scaled.read(section, "durability", 1);
        if (durability.base() < 1) {
            throw new IllegalArgumentException("durability debe ser >= 1");
        }
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        boolean repaired = false;
        for (ItemStack item : context.sources()) {
            if (item == null || Keys.level(item, context.current()) <= 0) {
                continue;
            }
            ItemMeta meta = item.getItemMeta();
            if (meta instanceof Damageable damageable && damageable.hasDamage() && !meta.isUnbreakable()) {
                damageable.setDamage(Math.max(0, damageable.getDamage() - Math.max(1, durability.intAt(level))));
                item.setItemMeta(meta);
                repaired = true;
            }
        }
        return repaired;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("durability", durability.text(level));
    }
}
