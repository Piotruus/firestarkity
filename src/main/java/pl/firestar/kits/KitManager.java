package pl.firestar.kits;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class KitManager {

    public enum Result { OK, DISABLED_GLOBAL, KIT_DISABLED, NO_ACCESS, COOLDOWN, ONCE, FULL }

    private final FireStarKits plugin;
    private final Map<String, Kit> kits = new LinkedHashMap<>();
    private final Map<UUID, Map<String, Long>> claims = new HashMap<>();
    private boolean enabled = true;
    private File kitsFile;
    private File dataFile;

    public KitManager(FireStarKits plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------ load / save

    public void load() {
        plugin.getDataFolder().mkdirs();
        kitsFile = new File(plugin.getDataFolder(), "kits.yml");
        dataFile = new File(plugin.getDataFolder(), "data.yml");
        kits.clear();
        claims.clear();

        if (!kitsFile.exists()) {
            createDefaults();
            saveKits();
        } else {
            YamlConfiguration c = YamlConfiguration.loadConfiguration(kitsFile);
            ConfigurationSection root = c.getConfigurationSection("kits");
            if (root != null) {
                for (String id : root.getKeys(false)) {
                    ConfigurationSection s = root.getConfigurationSection(id);
                    if (s == null) continue;
                    Kit k = new Kit(id);
                    k.rank = s.getString("rank", id.toUpperCase());
                    k.permission = s.getString("permission", "");
                    Material m = Material.matchMaterial(s.getString("material", "PAPER"));
                    k.material = m == null ? Material.PAPER : m;
                    k.slot = s.getInt("slot", 20);
                    k.cooldown = s.getLong("cooldown", 3600);
                    k.enabled = s.getBoolean("enabled", true);
                    List<?> raw = s.getList("items");
                    if (raw != null) {
                        for (Object o : raw) if (o instanceof ItemStack) k.items.add((ItemStack) o);
                    }
                    kits.put(id, k);
                }
            }
        }

        if (dataFile.exists()) {
            YamlConfiguration d = YamlConfiguration.loadConfiguration(dataFile);
            enabled = d.getBoolean("enabled", true);
            ConfigurationSection cs = d.getConfigurationSection("claims");
            if (cs != null) {
                for (String uuid : cs.getKeys(false)) {
                    ConfigurationSection us = cs.getConfigurationSection(uuid);
                    if (us == null) continue;
                    try {
                        Map<String, Long> map = new HashMap<>();
                        for (String kit : us.getKeys(false)) map.put(kit, us.getLong(kit));
                        claims.put(UUID.fromString(uuid), map);
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
        }
    }

    public void saveAll() {
        saveKits();
        saveData();
    }

    public void saveKits() {
        YamlConfiguration c = new YamlConfiguration();
        for (Kit k : kits.values()) {
            String p = "kits." + k.id + ".";
            c.set(p + "rank", k.rank);
            c.set(p + "permission", k.permission);
            c.set(p + "material", k.material.name());
            c.set(p + "slot", k.slot);
            c.set(p + "cooldown", k.cooldown);
            c.set(p + "enabled", k.enabled);
            c.set(p + "items", new ArrayList<>(k.items));
        }
        try {
            c.save(kitsFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Nie mozna zapisac kits.yml: " + e.getMessage());
        }
    }

    public void saveData() {
        YamlConfiguration d = new YamlConfiguration();
        d.set("enabled", enabled);
        for (Map.Entry<UUID, Map<String, Long>> e : claims.entrySet()) {
            for (Map.Entry<String, Long> k : e.getValue().entrySet()) {
                d.set("claims." + e.getKey() + "." + k.getKey(), k.getValue());
            }
        }
        try {
            d.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Nie mozna zapisac data.yml: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------ kits

    public Collection<Kit> all() {
        return kits.values();
    }

    public Kit get(String id) {
        if (id == null) return null;
        return kits.get(id.toLowerCase());
    }

    public Kit getBySlot(int slot) {
        for (Kit k : kits.values()) if (k.slot == slot) return k;
        return null;
    }

    public Kit create(String id) {
        Kit k = new Kit(id);
        k.permission = "firestarkits.kit." + id;
        for (int s = 20; s < 25; s++) {
            if (getBySlot(s) == null) {
                k.slot = s;
                break;
            }
        }
        kits.put(id, k);
        saveKits();
        return k;
    }

    public void delete(String id) {
        kits.remove(id);
        for (Map<String, Long> m : claims.values()) m.remove(id);
        saveAll();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean v) {
        enabled = v;
        saveData();
    }

    // ------------------------------------------------------------ access / cooldown

    public boolean hasAccess(Player p, Kit k) {
        return k.permission == null || k.permission.isEmpty()
                || p.hasPermission(k.permission)
                || p.hasPermission("firestarkits.kit.*")
                || p.hasPermission("firestarkits.admin");
    }

    /** 0 = mozna odebrac, >0 = sekundy do odbioru, -1 = jednorazowy juz odebrany. */
    public long remaining(Player p, Kit k) {
        if (p.hasPermission("firestarkits.bypass")) return 0;
        Map<String, Long> m = claims.get(p.getUniqueId());
        Long last = m == null ? null : m.get(k.id);
        if (last == null) return 0;
        if (k.cooldown < 0) return -1;
        if (k.cooldown == 0) return 0;
        long left = k.cooldown - (System.currentTimeMillis() - last) / 1000L;
        return Math.max(left, 0);
    }

    public Result claim(Player p, Kit k) {
        if (!enabled && !p.hasPermission("firestarkits.admin")) return Result.DISABLED_GLOBAL;
        if (!k.enabled) return Result.KIT_DISABLED;
        if (!hasAccess(p, k)) return Result.NO_ACCESS;
        long rem = remaining(p, k);
        if (rem == -1) return Result.ONCE;
        if (rem > 0) return Result.COOLDOWN;

        Inventory tmp = Bukkit.createInventory(null, 36);
        ItemStack[] cont = p.getInventory().getStorageContents();
        for (int i = 0; i < 36 && i < cont.length; i++) {
            tmp.setItem(i, cont[i] == null ? null : cont[i].clone());
        }
        for (ItemStack it : k.items) {
            if (!tmp.addItem(it.clone()).isEmpty()) return Result.FULL;
        }

        giveItems(p, k);
        claims.computeIfAbsent(p.getUniqueId(), x -> new HashMap<>()).put(k.id, System.currentTimeMillis());
        saveData();
        return Result.OK;
    }

    public void giveItems(Player p, Kit k) {
        for (ItemStack it : k.items) {
            Map<Integer, ItemStack> left = p.getInventory().addItem(it.clone());
            for (ItemStack l : left.values()) p.getWorld().dropItemNaturally(p.getLocation(), l);
        }
    }

    public void resetCooldowns(UUID uuid, String kitId) {
        if (uuid == null) {
            if (kitId == null) claims.clear();
            else for (Map<String, Long> m : claims.values()) m.remove(kitId);
        } else {
            Map<String, Long> m = claims.get(uuid);
            if (m != null) {
                if (kitId == null) m.clear();
                else m.remove(kitId);
            }
        }
        // przepisanie pliku od zera, zeby usunac stare wpisy
        saveData();
    }

    // ------------------------------------------------------------ defaults

    private ItemStack is(Material m, int amount) {
        return new ItemStack(m, amount);
    }

    private ItemStack ench(ItemStack it, String key, int level) {
        Enchantment e = Enchantment.getByKey(NamespacedKey.minecraft(key));
        if (e == null) return it;
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            meta.addEnchant(e, level, true);
            it.setItemMeta(meta);
        }
        return it;
    }

    private Kit def(String id, String rank, String perm, Material icon, int slot, long cd, ItemStack... items) {
        Kit k = new Kit(id);
        k.rank = rank;
        k.permission = perm;
        k.material = icon;
        k.slot = slot;
        k.cooldown = cd;
        k.items.addAll(Arrays.asList(items));
        kits.put(id, k);
        return k;
    }

    private void createDefaults() {
        def("gracz", "&7GRACZ", "", Material.WOODEN_SWORD, 20, 7200,
                is(Material.WOODEN_SWORD, 1), is(Material.COOKED_BEEF, 16),
                is(Material.LEATHER_HELMET, 1), is(Material.LEATHER_CHESTPLATE, 1),
                is(Material.LEATHER_LEGGINGS, 1), is(Material.LEATHER_BOOTS, 1));

        def("vip", "&aVIP", "firestarkits.kit.vip", Material.IRON_SWORD, 21, 14400,
                is(Material.IRON_SWORD, 1), is(Material.COOKED_BEEF, 32), is(Material.GOLDEN_APPLE, 2),
                is(Material.IRON_HELMET, 1), is(Material.IRON_CHESTPLATE, 1),
                is(Material.IRON_LEGGINGS, 1), is(Material.IRON_BOOTS, 1));

        def("svip", "&6SVIP", "firestarkits.kit.svip", Material.GOLDEN_SWORD, 22, 21600,
                ench(is(Material.GOLDEN_SWORD, 1), "sharpness", 3), is(Material.COOKED_BEEF, 48),
                is(Material.GOLDEN_APPLE, 4), is(Material.EXPERIENCE_BOTTLE, 16),
                ench(is(Material.IRON_HELMET, 1), "protection", 2), ench(is(Material.IRON_CHESTPLATE, 1), "protection", 2),
                ench(is(Material.IRON_LEGGINGS, 1), "protection", 2), ench(is(Material.IRON_BOOTS, 1), "protection", 2));

        def("fire", "&cFIRE", "firestarkits.kit.fire", Material.DIAMOND_SWORD, 23, 43200,
                ench(is(Material.DIAMOND_SWORD, 1), "sharpness", 3), is(Material.COOKED_BEEF, 64),
                is(Material.GOLDEN_APPLE, 8), is(Material.EXPERIENCE_BOTTLE, 32), is(Material.COBWEB, 16),
                ench(is(Material.DIAMOND_HELMET, 1), "protection", 2), ench(is(Material.DIAMOND_CHESTPLATE, 1), "protection", 2),
                ench(is(Material.DIAMOND_LEGGINGS, 1), "protection", 2), ench(is(Material.DIAMOND_BOOTS, 1), "protection", 2));

        def("boss", "&5BOSS", "firestarkits.kit.boss", Material.NETHERITE_SWORD, 24, 86400,
                ench(is(Material.NETHERITE_SWORD, 1), "sharpness", 4), is(Material.COOKED_BEEF, 64),
                is(Material.ENCHANTED_GOLDEN_APPLE, 2), is(Material.GOLDEN_APPLE, 16),
                is(Material.EXPERIENCE_BOTTLE, 64), is(Material.COBWEB, 32),
                ench(is(Material.NETHERITE_HELMET, 1), "protection", 3), ench(is(Material.NETHERITE_CHESTPLATE, 1), "protection", 3),
                ench(is(Material.NETHERITE_LEGGINGS, 1), "protection", 3), ench(is(Material.NETHERITE_BOOTS, 1), "protection", 3));
    }
}
