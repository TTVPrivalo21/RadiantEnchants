package dev.privalo.enchants.effect;

import dev.privalo.enchants.effect.impl.AutoSmeltEffect;
import dev.privalo.enchants.effect.impl.BleedEffect;
import dev.privalo.enchants.effect.impl.ChainEffect;
import dev.privalo.enchants.effect.impl.DamageBoostEffect;
import dev.privalo.enchants.effect.impl.DamageReductionEffect;
import dev.privalo.enchants.effect.impl.FlagEffect;
import dev.privalo.enchants.effect.impl.FreezeEffect;
import dev.privalo.enchants.effect.impl.HealEffect;
import dev.privalo.enchants.effect.impl.HealOnHitEffect;
import dev.privalo.enchants.effect.impl.HealOnKillEffect;
import dev.privalo.enchants.effect.impl.IgniteEffect;
import dev.privalo.enchants.effect.impl.KnockbackEffect;
import dev.privalo.enchants.effect.impl.LightningEffect;
import dev.privalo.enchants.effect.impl.MagnetEffect;
import dev.privalo.enchants.effect.impl.PhoenixEffect;
import dev.privalo.enchants.effect.impl.PotionEffectImpl;
import dev.privalo.enchants.effect.impl.ReflectEffect;
import dev.privalo.enchants.effect.impl.RepairEffect;
import dev.privalo.enchants.effect.impl.TelepathyEffect;
import dev.privalo.enchants.effect.impl.VeinminerEffect;
import dev.privalo.enchants.effect.impl.XpMultiplierEffect;
import dev.privalo.enchants.effect.impl.XpStealEffect;
import dev.privalo.enchants.enchant.Trigger;
import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

import static dev.privalo.enchants.enchant.Trigger.ATTACK;
import static dev.privalo.enchants.enchant.Trigger.BLOCK_BREAK;
import static dev.privalo.enchants.enchant.Trigger.DEFEND;
import static dev.privalo.enchants.enchant.Trigger.DURABILITY;
import static dev.privalo.enchants.enchant.Trigger.FATAL;
import static dev.privalo.enchants.enchant.Trigger.FISH;
import static dev.privalo.enchants.enchant.Trigger.HURT;
import static dev.privalo.enchants.enchant.Trigger.KILL;
import static dev.privalo.enchants.enchant.Trigger.PASSIVE;
import static dev.privalo.enchants.enchant.Trigger.PROJECTILE_HIT;

/**
 * Effect implementations available to enchants.yml → effect.type, the triggers each one supports and
 * the numeric parameters it reads (each also accepts the same name followed by -per-level).
 */
public enum EffectType {
    HEAL_ON_HIT(EnumSet.of(ATTACK, PROJECTILE_HIT), List.of("percent", "max-hearts"), HealOnHitEffect::new),
    HEAL_ON_KILL(EnumSet.of(KILL), List.of("hearts", "saturation"), HealOnKillEffect::new),
    POTION_TARGET(EnumSet.of(ATTACK, PROJECTILE_HIT, DEFEND), List.of("amplifier", "duration"),
            section -> new PotionEffectImpl(section, true)),
    POTION_SELF(EnumSet.of(ATTACK, PROJECTILE_HIT, DEFEND, KILL, BLOCK_BREAK, PASSIVE, HURT, FISH), List.of("amplifier", "duration"),
            section -> new PotionEffectImpl(section, false)),
    LIGHTNING(EnumSet.of(ATTACK, PROJECTILE_HIT, DEFEND), List.of("damage"), LightningEffect::new),
    IGNITE(EnumSet.of(ATTACK, PROJECTILE_HIT, DEFEND), List.of("seconds"), IgniteEffect::new),
    DAMAGE_BOOST(EnumSet.of(ATTACK, PROJECTILE_HIT), List.of("percent", "below-health-percent"), DamageBoostEffect::new),
    DAMAGE_REDUCTION(EnumSet.of(DEFEND, HURT), List.of("percent"), DamageReductionEffect::new),
    REFLECT(EnumSet.of(DEFEND), List.of("percent"), ReflectEffect::new),
    TELEPATHY(EnumSet.of(BLOCK_BREAK, KILL, FISH), List.of(), TelepathyEffect::new),
    AUTO_SMELT(EnumSet.of(BLOCK_BREAK), List.of(), AutoSmeltEffect::new),
    VEINMINER(EnumSet.of(BLOCK_BREAK), List.of("max-blocks"), VeinminerEffect::new),
    XP_MULTIPLIER(EnumSet.of(BLOCK_BREAK, KILL, FISH), List.of("multiplier"), XpMultiplierEffect::new),
    PHOENIX(EnumSet.of(FATAL), List.of("hearts"), PhoenixEffect::new),
    KNOCKBACK(EnumSet.of(ATTACK, PROJECTILE_HIT, DEFEND), List.of("strength", "lift"),
            section -> new KnockbackEffect(section, false)),
    PULL(EnumSet.of(ATTACK, PROJECTILE_HIT, DEFEND), List.of("strength", "lift"),
            section -> new KnockbackEffect(section, true)),
    CHAIN(EnumSet.of(ATTACK, PROJECTILE_HIT, DEFEND), List.of("damage", "radius", "targets"),
            section -> new ChainEffect(section, false)),
    SHOCKWAVE(EnumSet.of(ATTACK, PROJECTILE_HIT, DEFEND, HURT), List.of("damage", "radius"),
            section -> new ChainEffect(section, true)),
    BLEED(EnumSet.of(ATTACK, PROJECTILE_HIT, DEFEND), List.of("damage", "hits", "interval"), BleedEffect::new),
    FREEZE(EnumSet.of(ATTACK, PROJECTILE_HIT, DEFEND), List.of("seconds"), FreezeEffect::new),
    XP_STEAL(EnumSet.of(ATTACK, PROJECTILE_HIT, KILL), List.of("points", "mob-points"), XpStealEffect::new),
    HEAL(EnumSet.of(ATTACK, PROJECTILE_HIT, DEFEND, KILL, BLOCK_BREAK, PASSIVE, HURT, FISH), List.of("hearts"),
            section -> new HealEffect(section, false)),
    FEED(EnumSet.of(ATTACK, KILL, BLOCK_BREAK, PASSIVE, FISH), List.of("food", "saturation"),
            section -> new HealEffect(section, true)),
    MAGNET(EnumSet.of(PASSIVE, BLOCK_BREAK, KILL), List.of("radius"), MagnetEffect::new),
    REPAIR(EnumSet.of(PASSIVE, BLOCK_BREAK, KILL, DEFEND), List.of("durability"), RepairEffect::new),
    DURABILITY_SAVE(EnumSet.of(DURABILITY), List.of(), section -> new FlagEffect(section, FlagEffect.Kind.DURABILITY_SAVE)),
    MULTIPLY_DROPS(EnumSet.of(BLOCK_BREAK, KILL, FISH), List.of("copies"),
            section -> new FlagEffect(section, FlagEffect.Kind.MULTIPLY_DROPS)),
    REPLANT(EnumSet.of(BLOCK_BREAK), List.of(), section -> new FlagEffect(section, FlagEffect.Kind.REPLANT)),
    EXCAVATE(EnumSet.of(BLOCK_BREAK), List.of("radius"), section -> new FlagEffect(section, FlagEffect.Kind.EXCAVATE));

    private final Set<Trigger> triggers;
    private final List<String> params;
    private final Function<ConfigurationSection, EnchantEffect> factory;

    EffectType(Set<Trigger> triggers, List<String> params, Function<ConfigurationSection, EnchantEffect> factory) {
        this.triggers = triggers;
        this.params = params;
        this.factory = factory;
    }

    public Set<Trigger> triggers() {
        return triggers;
    }

    /** Numeric parameters this effect reads (used by validate-yaml.sh). */
    public List<String> params() {
        return params;
    }

    /** Builds the effect; throws IllegalArgumentException with a readable reason when the section is invalid. */
    public EnchantEffect create(ConfigurationSection section) {
        return factory.apply(section);
    }

    public static EffectType parse(String name) {
        if (name == null) {
            return null;
        }
        try {
            return valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
