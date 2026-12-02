package dev.privalo.enchants.listener;

import dev.privalo.enchants.RadiantEnchants;
import dev.privalo.enchants.effect.EffectContext;
import dev.privalo.enchants.enchant.EnchantDefinition;
import dev.privalo.enchants.enchant.Trigger;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * DURABILITY (an item is about to lose durability; only that item's enchantments count) and FISH
 * (a fish or treasure is reeled in with an enchanted rod, main hand first).
 */
public final class ToolListener implements Listener {

    private final RadiantEnchants plugin;

    public ToolListener(RadiantEnchants plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent event) {
        Player player = event.getPlayer();
        if (!plugin.engine().active(player)) {
            return;
        }
        ItemStack item = event.getItem();
        Map<EnchantDefinition, Integer> enchants = plugin.engine().collect(Trigger.DURABILITY, item);
        if (enchants.isEmpty()) {
            return;
        }
        EffectContext context = new EffectContext(player, Trigger.DURABILITY, false).sources(List.of(item));
        plugin.engine().fire(context, enchants);
        if (context.cancelled()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH || !(event.getCaught() instanceof Item caught)) {
            return;
        }
        Player player = event.getPlayer();
        if (!plugin.engine().active(player)) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        ItemStack rod = inventory.getItemInMainHand().getType() == Material.FISHING_ROD
                ? inventory.getItemInMainHand() : inventory.getItemInOffHand();
        Map<EnchantDefinition, Integer> enchants = plugin.engine().collect(Trigger.FISH, rod);
        if (enchants.isEmpty()) {
            return;
        }
        List<ItemStack> loot = new ArrayList<>(List.of(caught.getItemStack()));
        EffectContext context = new EffectContext(player, Trigger.FISH, false)
                .drops(loot).exp(event.getExpToDrop()).sources(List.of(rod));
        plugin.engine().fire(context, enchants);
        int exp = context.exp();
        if (context.telepathy() && context.telepathyExp() && exp > 0) {
            player.giveExp(exp, true);
            exp = 0;
        }
        event.setExpToDrop(exp);
        List<ItemStack> extras = new ArrayList<>();
        for (int i = 0; i < context.extraDrops(); i++) {
            extras.add(caught.getItemStack().clone());
        }
        Location at = player.getLocation();
        if (context.telepathy()) {
            Map<Integer, ItemStack> leftover = inventory.addItem(caught.getItemStack().clone());
            if (leftover.isEmpty()) {
                caught.remove();
            } else {
                caught.setItemStack(leftover.values().iterator().next());
            }
            for (ItemStack extra : extras) {
                for (ItemStack rest : inventory.addItem(extra).values()) {
                    at.getWorld().dropItem(at, rest);
                }
            }
        } else {
            for (ItemStack extra : extras) {
                at.getWorld().dropItem(at, extra);
            }
        }
    }
}
