package dev.privalo.enchants.effect;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

/**
 * Damage dealt by effects themselves (reflect, lightning on a defender's attacker). While it runs the combat
 * listeners ignore the damage events it fires, so an effect can never start another chain of enchantments.
 * Only used on the main thread.
 */
public final class InternalDamage {

    private static boolean active;

    private InternalDamage() {
        throw new AssertionError("Clase de utilidades: no se instancia");
    }

    public static boolean active() {
        return active;
    }

    public static void deal(LivingEntity victim, double amount, Player source) {
        if (victim == null || amount <= 0 || victim.isDead() || victim.equals(source)) {
            return;
        }
        active = true;
        try {
            victim.damage(amount, source);
        } finally {
            active = false;
        }
    }
}
