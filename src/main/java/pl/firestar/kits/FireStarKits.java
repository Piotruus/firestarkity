package pl.firestar.kits;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class FireStarKits extends JavaPlugin {

    private KitManager kitManager;
    private Gui gui;
    private InputManager input;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        kitManager = new KitManager(this);
        kitManager.load();
        gui = new Gui(this);
        input = new InputManager(this);

        getServer().getPluginManager().registerEvents(new GuiListener(this), this);
        getServer().getPluginManager().registerEvents(input, this);

        KitCommand kc = new KitCommand(this);
        PluginCommand kit = getCommand("kit");
        if (kit != null) {
            kit.setExecutor(kc);
            kit.setTabCompleter(kc);
        }
        AdminCommand ac = new AdminCommand(this);
        PluginCommand akit = getCommand("akit");
        if (akit != null) {
            akit.setExecutor(ac);
            akit.setTabCompleter(ac);
        }
        getLogger().info("FireStarKits wlaczony. Zaladowano zestawow: " + kitManager.all().size());
    }

    @Override
    public void onDisable() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof GuiHolder) p.closeInventory();
        }
        if (kitManager != null) kitManager.saveAll();
    }

    public void reload() {
        reloadConfig();
        kitManager.load();
    }

    public KitManager kits() {
        return kitManager;
    }

    public Gui gui() {
        return gui;
    }

    public InputManager input() {
        return input;
    }

    public String msg(String key, String... kv) {
        String s = getConfig().getString("messages." + key, "&cBrak wiadomosci: " + key);
        for (int i = 0; i + 1 < kv.length; i += 2) s = s.replace(kv[i], kv[i + 1]);
        return Util.color(s);
    }

    /** Proba odebrania zestawu + komunikat. Zwraca true gdy odebrano. */
    public boolean claim(Player p, Kit k) {
        KitManager.Result r = kitManager.claim(p, k);
        switch (r) {
            case OK:
                p.sendMessage(msg("claimed", "%kit%", k.id));
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.0f);
                return true;
            case DISABLED_GLOBAL:
                p.sendMessage(msg("kits-disabled"));
                break;
            case KIT_DISABLED:
                p.sendMessage(msg("kit-disabled"));
                break;
            case NO_ACCESS:
                p.sendMessage(msg("no-rank"));
                break;
            case COOLDOWN:
                p.sendMessage(msg("cooldown", "%time%", Util.time(kitManager.remaining(p, k))));
                break;
            case ONCE:
                p.sendMessage(msg("once-used"));
                break;
            case FULL:
                p.sendMessage(msg("inventory-full"));
                break;
            default:
                break;
        }
        p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
        return false;
    }
}
