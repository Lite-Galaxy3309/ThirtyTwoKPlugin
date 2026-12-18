package com.example.thirtytwok;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.ShulkerBox;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;

/**
 * Grants a shulker box full of top-tier netherite tools/armour plus bow, crossbow,
 * trident, shield and elytra, all enchanted to the same high level.
 *
 * <p>The enchantment level is intentionally capped at {@value #ENCHANT_LEVEL} rather than the
 * classic 32767 so an over-stacked item cannot lag or crash a server. Only vanilla-legal
 * combinations are applied, so mutually exclusive enchantments (Sharpness/Smite/Bane,
 * Protection variants, Fortune/Silk Touch, Depth Strider/Frost Walker, Multishot/Piercing,
 * Riptide/Loyalty, Infinity/Mending, ...) are never mixed on the same item.</p>
 */
public final class ThirtyTwoKPlugin extends JavaPlugin implements CommandExecutor, TabCompleter {

    /** Enchantment level applied to every item in the gift box. */
    private static final int ENCHANT_LEVEL = 100;

    private static final String PERMISSION = "32k.get";

    private static final LegacyComponentSerializer LEGACY =
            LegacyComponentSerializer.legacyAmpersand();

    @Override
    public void onEnable() {
        PluginCommand command = getCommand("32k");
        if (command == null) {
            getLogger().severe("Command '32k' is missing from plugin.yml - disabling.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        command.setExecutor(this);
        command.setTabCompleter(this);

        // Self-check: build one box right now, so a bad enchantment key or material fails
        // loudly in the console at startup instead of silently handing out plain gear later.
        try {
            createGiftBox();
        } catch (RuntimeException ex) {
            getLogger().log(Level.SEVERE,
                    "Self-check failed - the gift box could not be built. Disabling.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        getLogger().info("ThirtyTwoKPlugin enabled. Use /32k get (enchant level: " + ENCHANT_LEVEL + ").");
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(LEGACY.deserialize("&c该命令只能由玩家执行。"));
            return true;
        }
        if (!player.isOp() && !player.hasPermission(PERMISSION)) {
            player.sendMessage(LEGACY.deserialize("&c你没有权限使用该命令!"));
            return true;
        }
        if (args.length == 0 || !args[0].equalsIgnoreCase("get")) {
            player.sendMessage(LEGACY.deserialize("&c用法: &f/32k get"));
            return true;
        }

        ItemStack box;
        try {
            box = createGiftBox();
        } catch (RuntimeException ex) {
            getLogger().log(Level.SEVERE, "Could not build the gift box.", ex);
            player.sendMessage(LEGACY.deserialize("&c礼包生成失败,请把控制台报错发给作者。"));
            return true;
        }

        if (player.getInventory().firstEmpty() == -1) {
            player.getWorld().dropItemNaturally(player.getLocation(), box);
            player.sendMessage(LEGACY.deserialize("&a背包已满,附魔大礼包已丢到你脚下!"));
        } else {
            player.getInventory().addItem(box);
            player.sendMessage(LEGACY.deserialize("&a已获得 &c&l附魔大礼包&a!"));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && "get".startsWith(args[0].toLowerCase(Locale.ROOT))) {
            return Collections.singletonList("get");
        }
        return Collections.emptyList();
    }

    /**
     * Builds the shulker box and fills it with every gift item.
     *
     * <p>Enchantment keys are the vanilla {@code NamespacedKey} names. Each list is kept
     * conflict-free: at most one of each mutually exclusive family is present.</p>
     */
    private ItemStack createGiftBox() {
        ItemStack box = new ItemStack(Material.SHULKER_BOX);
        BlockStateMeta bsm = (BlockStateMeta) box.getItemMeta();
        ShulkerBox shulker = (ShulkerBox) bsm.getBlockState();

        shulker.getInventory().addItem(
                // Netherite sword. Sweeping Edge is "sweeping" on 1.20.1 ("sweeping_edge" is the 1.21 id).
                buildItem(Material.NETHERITE_SWORD, "sharpness", "knockback", "fire_aspect", "looting", "sweeping", "unbreaking", "mending"),
                // Netherite tools (Fortune chosen over Silk Touch).
                buildItem(Material.NETHERITE_PICKAXE, "efficiency", "fortune", "unbreaking", "mending"),
                buildItem(Material.NETHERITE_AXE, "efficiency", "sharpness", "fortune", "unbreaking", "mending"),
                buildItem(Material.NETHERITE_SHOVEL, "efficiency", "fortune", "unbreaking", "mending"),
                buildItem(Material.NETHERITE_HOE, "efficiency", "fortune", "unbreaking", "mending"),
                // Netherite armour (Protection chosen over the other variants; Depth Strider over Frost Walker).
                buildItem(Material.NETHERITE_HELMET, "protection", "respiration", "aqua_affinity", "thorns", "unbreaking", "mending"),
                buildItem(Material.NETHERITE_CHESTPLATE, "protection", "thorns", "unbreaking", "mending"),
                buildItem(Material.NETHERITE_LEGGINGS, "protection", "thorns", "unbreaking", "mending"),
                buildItem(Material.NETHERITE_BOOTS, "protection", "feather_falling", "depth_strider", "soul_speed", "thorns", "unbreaking", "mending"),
                // Bow keeps Infinity, so Mending is omitted (they conflict in vanilla).
                buildItem(Material.BOW, "power", "punch", "flame", "infinity", "unbreaking"),
                // Crossbow keeps Multishot, so Piercing is omitted.
                buildItem(Material.CROSSBOW, "quick_charge", "multishot", "unbreaking", "mending"),
                // Trident keeps Loyalty + Channeling, so Riptide is omitted.
                buildItem(Material.TRIDENT, "impaling", "loyalty", "channeling", "unbreaking", "mending"),
                // Shield and elytra only accept Unbreaking + Mending in vanilla.
                buildItem(Material.SHIELD, "unbreaking", "mending"),
                buildItem(Material.ELYTRA, "unbreaking", "mending")
        );

        shulker.update();
        bsm.setBlockState(shulker);
        box.setItemMeta(bsm);
        return box;
    }

    /**
     * Creates one fully-enchanted item.
     *
     * <p>No display name is set, so the client renders the plain vanilla item name.</p>
     *
     * @param material    the item type
     * @param enchantKeys vanilla enchantment keys to apply at {@link #ENCHANT_LEVEL}
     */
    private ItemStack buildItem(Material material, String... enchantKeys) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        for (String key : enchantKeys) {
            meta.addEnchant(resolveEnchantment(key), ENCHANT_LEVEL, true);
        }
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Resolves an enchantment from its vanilla key (for example {@code "sharpness"}).
     *
     * <p>This deliberately does <em>not</em> use {@link Enchantment#getByName(String)}. On
     * 1.20.1 that map is keyed by the legacy constant name - Efficiency is registered as
     * {@code "DIG_SPEED"} and Sharpness as {@code "DAMAGE_ALL"} - so a modern key such as
     * {@code "efficiency"} resolves to {@code null} and the enchantment is silently dropped.
     * The key map is built from the real {@link NamespacedKey} (SPIGOT-7808), so
     * {@link Enchantment#getByKey(NamespacedKey)} is the dependable lookup.</p>
     *
     * @throws IllegalStateException when the key does not resolve, so the failure is loud
     */
    private Enchantment resolveEnchantment(String key) {
        NamespacedKey namespacedKey = NamespacedKey.minecraft(key);

        Enchantment enchantment = Enchantment.getByKey(namespacedKey);
        if (enchantment == null) {
            // Safety net for builds that expose the registry differently.
            enchantment = Registry.ENCHANTMENT.get(namespacedKey);
        }
        if (enchantment == null) {
            throw new IllegalStateException("Unknown enchantment key: " + key);
        }
        return enchantment;
    }
}
