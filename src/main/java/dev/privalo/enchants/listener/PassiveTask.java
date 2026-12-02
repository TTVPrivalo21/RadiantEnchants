package dev.privalo.enchants.listener;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.enchant.Category;
import dev.privalo.enchants.enchant.EnchantDefinition;
import dev.privalo.enchants.enchant.Trigger;
import dev.privalo.enchants.util.Durations;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * PASSIVE trigger: every effects.passive-interval, worn armor and the held item (only if it is not armor) apply
 * their passive enchantments. Potion effects are refreshed before they expire, so they never flicker.
 */
public final class PassiveTask {

    private final RadiantEnchants plugin;
    private BukkitTask task;

    public PassiveTask(RadiantEnchants plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        if (task != null) {
            task.cancel();
        }
        long ticks = Math.max(10, Durations.ticks(plugin.getConfig().getString("effects.passive-interval", "1s"), 20));
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, ticks, ticks);
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.isDead() || !plugin.engine().active(player)) {
                continue;
            }
            PlayerInventory inventory = player.getInventory();
            List<ItemStack> sources = new ArrayList<>(Arrays.asList(CombatListener.armor(inventory)));
            ItemStack hand = inventory.getItemInMainHand();
            Category category = Category.of(hand.getType());
            if (category == null || !category.worn()) {
                sources.add(hand);
            }
            Map<EnchantDefinition, Integer> enchants = plugin.engine().collect(Trigger.PASSIVE, sources.toArray(ItemStack[]::new));
            if (!enchants.isEmpty()) {
                plugin.engine().fire(new EffectContext(player, Trigger.PASSIVE, false).sources(sources), enchants);
            }
        }
    }
}
