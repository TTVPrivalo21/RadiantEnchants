package dev.privalo.enchants.effect.impl;

import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.effect.EnchantEffect;
import dev.privalo.enchants.util.Fx;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Prevents a lethal hit like a totem: the wearer survives with "hearts" hearts and receives the "effects"
 * ("regeneration:2:5" = Regeneration II for 5 s). Pair it with a long cooldown in enchants.yml.
 */
public final class PhoenixEffect implements EnchantEffect {

    private record Buff(String potion, int amplifier, int seconds) {
    }

    private final Scaled hearts;
    private final List<Buff> buffs = new ArrayList<>();

    public PhoenixEffect(ConfigurationSection section) {
        this.hearts = Scaled.read(section, "hearts", 3);
        for (String spec : section.getStringList("effects")) {
            String clean = spec.trim().toLowerCase(Locale.ROOT).replace("minecraft:", "");
            if (!clean.matches("[a-z_]+:\\d+:\\d+")) {
                throw new IllegalArgumentException("effects: '" + spec + "' debe ser efecto:nivel:segundos");
            }
            String[] parts = clean.split(":");
            buffs.add(new Buff(parts[0], Math.max(0, Integer.parseInt(parts[1]) - 1), Math.max(1, Integer.parseInt(parts[2]))));
        }
        if (hearts.base() <= 0) {
            throw new IllegalArgumentException("hearts debe ser > 0");
        }
    }

    @Override
    public boolean apply(EffectContext context, int level) {
        Player player = context.player();
        context.preventDeath();
        player.setHealth(Math.max(1, Math.min(hearts.at(level) * 2, HealOnHitEffect.maxHealth(player))));
        player.setFireTicks(0);
        for (Buff buff : buffs) {
            PotionEffectType type = Fx.potion(buff.potion());
            if (type != null) {
                player.addPotionEffect(new PotionEffect(type, buff.seconds() * 20, buff.amplifier(), false, true, true));
            }
        }
        Fx.burst(player.getLocation().add(0, 1, 0), Particle.TOTEM_OF_UNDYING, 60);
        Fx.sound(player.getLocation(), "item.totem.use:1:1");
        return true;
    }

    @Override
    public void placeholders(int level, Map<String, String> out) {
        out.put("hearts", hearts.text(level));
    }
}
