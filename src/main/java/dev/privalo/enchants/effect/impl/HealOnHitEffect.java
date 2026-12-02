package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.Map;

/** Heals the attacker a percentage of the damage dealt (capped at max-hearts per hit). */
public final class HealOnHitEffect implements EnchantEffect {

    private final Scaled percent;
    private final Scaled maxHearts;

    public HealOnHitEffect(ConfigurationSection section) {
        this.percent = Scaled.read(section, "percent", 10);
        this.maxHearts = Scaled.read(section, "max-hearts", 3);
        if (percent.base() <= 0) {
            throw new IllegalArgumentException("percent debe ser > 0");
        }
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        double damage = context.simulated() && context.damage() <= 0 ? 10 : context.damage();
        double amount = Math.min(damage * percent.at(level) / 100.0, maxHearts.at(level) * 2);
        return heal(context.player(), amount);
    }

    /** Heals without exceeding max health; false when nothing was healed. */
    static boolean heal(Player player, double amount) {
        double limit = maxHealth(player);
        double before = player.getHealth();
        if (amount <= 0 || before >= limit || player.isDead()) {
            return false;
        }
        player.setHealth(Math.min(limit, before + amount));
        return true;
    }

    static double maxHealth(Player player) {
        AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
        return max == null ? 20 : max.getValue();
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("percent", percent.text(level));
        out.put("max_hearts", maxHearts.text(level));
    }
}
