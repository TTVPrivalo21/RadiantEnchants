package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import dev.privalo.enchants.effect.InternalDamage;
import dev.privalo.enchants.enchant.Trigger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.LivingEntity;

import java.util.Map;

/**
 * Calls a cosmetic lightning bolt on the target (no fire, no block damage) and adds extra damage:
 * on hits it is added to the blow itself; when defending, the attacker receives it separately.
 */
public final class LightningEffect implements EnchantEffect {

    private final Scaled damage;

    public LightningEffect(ConfigurationSection section) {
        this.damage = Scaled.read(section, "damage", 4);
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        LivingEntity target = context.target();
        if (target == null || target.isDead() || target.equals(context.player())) {
            return false;
        }
        target.getWorld().strikeLightningEffect(target.getLocation());
        double extra = damage.at(level);
        if (context.trigger() == Trigger.DEFEND || context.simulated()) {
            InternalDamage.deal(target, extra, context.player());
        } else {
            context.damage(context.damage() + extra);
        }
        return true;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("damage", damage.text(level));
    }
}
