package dev.privalo.enchants.effect;

import dev.privalo.enchants.enchant.Trigger;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.Predicate;

/**
 * Mutable state of one trigger evaluation. Effects read and change it; the listener that built it writes the
 * result back to the Bukkit event (damage, drops, experience, death prevention...).
 */
public final class EffectContext {

    private final Player player;
    private final Trigger trigger;
    private final boolean simulated;
    private LivingEntity target;
    private Block block;
    private double damage;
    private int exp;
    private List<ItemStack> drops;
    private boolean telepathy;
    private boolean telepathyExp;
    private boolean smelt;
    private boolean smeltExp;
    private int veinLimit;
    private Predicate<Material> veinFilter;
    private boolean deathPrevented;
    private EntityDamageEvent.DamageCause cause;
    private List<ItemStack> sources = List.of();
    private String current;
    private boolean cancelled;
    private int extraDrops;
    private int area;
    private boolean replant;

    /** Damage cause for HURT/DEFEND/FATAL (null for other triggers). */
    public EntityDamageEvent.DamageCause cause() {
        return cause;
    }

    public EffectContext cause(EntityDamageEvent.DamageCause cause) {
        this.cause = cause;
        return this;
    }

    /** Items the enchantments were read from (armor pieces, held item, the damaged item...). */
    public List<ItemStack> sources() {
        return sources;
    }

    public EffectContext sources(List<ItemStack> sources) {
        this.sources = sources == null ? List.of() : sources;
        return this;
    }

    /** Id of the enchantment being applied right now (set by the engine before each effect). */
    public String current() {
        return current;
    }

    public void current(String id) {
        this.current = id;
    }

    /** True when an effect asked to cancel the underlying event (e.g. durability loss). */
    public boolean cancelled() {
        return cancelled;
    }

    public void cancelEvent() {
        this.cancelled = true;
    }

    /** Extra copies of every drop (MULTIPLY_DROPS). */
    public int extraDrops() {
        return extraDrops;
    }

    public void extraDrops(int copies) {
        this.extraDrops = Math.max(this.extraDrops, copies);
    }

    /** Radius of the area to excavate around the broken block (EXCAVATE); 0 = none. */
    public int area() {
        return area;
    }

    public void area(int radius) {
        this.area = Math.max(this.area, radius);
    }

    public boolean replant() {
        return replant;
    }

    public void replant(boolean replant) {
        this.replant = this.replant || replant;
    }

    public EffectContext(Player player, Trigger trigger, boolean simulated) {
        this.player = player;
        this.trigger = trigger;
        this.simulated = simulated;
    }

    public Player player() {
        return player;
    }

    public Trigger trigger() {
        return trigger;
    }

    /** True when an admin forces the effect from the admin menu (no real event behind it). */
    public boolean simulated() {
        return simulated;
    }

    /** Victim for ATTACK/PROJECTILE_HIT/KILL, attacker for DEFEND; may be null. */
    public LivingEntity target() {
        return target;
    }

    public EffectContext target(LivingEntity target) {
        this.target = target;
        return this;
    }

    public Block block() {
        return block;
    }

    public EffectContext block(Block block) {
        this.block = block;
        return this;
    }

    public double damage() {
        return damage;
    }

    public EffectContext damage(double damage) {
        this.damage = Math.max(0, damage);
        return this;
    }

    public int exp() {
        return exp;
    }

    public EffectContext exp(int exp) {
        this.exp = Math.max(0, exp);
        return this;
    }

    /** Mutable drop list (KILL) or null. */
    public List<ItemStack> drops() {
        return drops;
    }

    public EffectContext drops(List<ItemStack> drops) {
        this.drops = drops;
        return this;
    }

    public boolean telepathy() {
        return telepathy;
    }

    /** Whether the experience also goes straight to the player (only meaningful with telepathy). */
    public boolean telepathyExp() {
        return telepathyExp;
    }

    public void telepathy(boolean includeExp) {
        this.telepathy = true;
        this.telepathyExp = this.telepathyExp || includeExp;
    }

    public boolean smelt() {
        return smelt;
    }

    /** Whether the furnace experience of smelted drops is granted. */
    public boolean smeltExp() {
        return smeltExp;
    }

    public void smelt(boolean withExp) {
        this.smelt = true;
        this.smeltExp = this.smeltExp || withExp;
    }

    public int veinLimit() {
        return veinLimit;
    }

    public Predicate<Material> veinFilter() {
        return veinFilter;
    }

    /** Asks the mining listener to break up to {@code limit} connected blocks accepted by {@code filter}. */
    public void vein(int limit, Predicate<Material> filter) {
        if (limit > veinLimit) {
            veinLimit = limit;
            veinFilter = filter;
        }
    }

    public boolean deathPrevented() {
        return deathPrevented;
    }

    public void preventDeath() {
        this.deathPrevented = true;
    }
}
