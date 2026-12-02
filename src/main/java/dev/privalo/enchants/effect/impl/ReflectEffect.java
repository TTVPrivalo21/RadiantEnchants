package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import dev.privalo.enchants.effect.InternalDamage;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.LivingEntity;

import java.util.Map;

/** Returns a percentage of the received damage to the attacker. */
public final class ReflectEffect implements EnchantEffect {

    private final Scaled percent;

    public ReflectEffect(ConfigurationSection section) {
        this.percent = Scaled.read(section, "percent", 15);
        if (percent.base() <= 0) {
            throw new IllegalArgumentException("percent debe ser > 0");
        }
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        LivingEntity attacker = context.target();
        double damage = context.simulated() && context.damage() <= 0 ? 10 : context.damage();
        double amount = damage * percent.at(level) / 100.0;
        if (attacker == null || attacker.isDead() || amount <= 0) {
            return false;
        }
        InternalDamage.deal(attacker, amount, context.player());
        return true;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("percent", percent.text(level));
    }
}
