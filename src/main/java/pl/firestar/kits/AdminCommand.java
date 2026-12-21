package pl.firestar.kits;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

public class AdminCommand implements CommandExecutor, TabCompleter {

    private static final Pattern NAME = Pattern.compile("^[a-z0-9_]{1,24}$");
    private static final List<String> SUB = Arrays.asList("create", "delete", "edit", "give", "resetcooldown", "reload", "on", "off");

    private final FireStarKits plugin;

    public AdminCommand(FireStarKits plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!s.hasPermission("firestarkits.admin")) {
            s.sendMessage(plugin.msg("no-permission"));
            return true;
        }
        KitManager km = plugin.kits();

        if (a.length == 0) {
            if (!(s instanceof Player)) {
                s.sendMessage(plugin.msg("usage-akit"));
                return true;
            }
            plugin.gui().openAdminMain((Player) s);
            return true;
        }

        switch (a[0].toLowerCase()) {
            case "create": {
                if (a.length < 2) {
                    s.sendMessage(plugin.msg("usage-akit"));
                    return true;
                }
                String id = a[1].toLowerCase();
                if (!NAME.matcher(id).matches()) {
                    s.sendMessage(plugin.msg("invalid-name"));
                    return true;
                }
                if (km.get(id) != null) {
                    s.sendMessage(plugin.msg("already-exists", "%kit%", id));
                    return true;
                }
                Kit k = km.create(id);
                s.sendMessage(plugin.msg("created", "%kit%", id));
                if (s instanceof Player) plugin.gui().openKitEditor((Player) s, k);
                return true;
            }
            case "delete": {
                Kit k = a.length < 2 ? null : km.get(a[1]);
                if (k == null) {
                    s.sendMessage(plugin.msg("kit-not-found", "%kit%", a.length < 2 ? "?" : a[1]));
                    return true;
                }
                km.delete(k.id);
                s.sendMessage(plugin.msg("deleted", "%kit%", k.id));
                return true;
            }
            case "edit": {
                if (!(s instanceof Player)) {
                    s.sendMessage(plugin.msg("player-only"));
                    return true;
                }
                Kit k = a.length < 2 ? null : km.get(a[1]);
                if (k == null) {
                    s.sendMessage(plugin.msg("kit-not-found", "%kit%", a.length < 2 ? "?" : a[1]));
                    return true;
                }
                plugin.gui().openKitEditor((Player) s, k);
                return true;
            }
            case "give": {
                if (a.length < 3) {
                    s.sendMessage(plugin.msg("usage-akit"));
                    return true;
                }
                Player t = Bukkit.getPlayerExact(a[1]);
                Kit k = km.get(a[2]);
                if (t == null) {
                    s.sendMessage(plugin.msg("player-not-found", "%player%", a[1]));
                    return true;
                }
                if (k == null) {
                    s.sendMessage(plugin.msg("kit-not-found", "%kit%", a[2]));
                    return true;
                }
                km.giveItems(t, k);
                s.sendMessage(plugin.msg("given", "%kit%", k.id, "%player%", t.getName()));
                return true;
            }
            case "resetcooldown": {
                if (a.length < 2) {
                    s.sendMessage(plugin.msg("usage-akit"));
                    return true;
                }
                String kitId = null;
                if (a.length >= 3) {
                    Kit k = km.get(a[2]);
                    if (k == null) {
                        s.sendMessage(plugin.msg("kit-not-found", "%kit%", a[2]));
                        return true;
                    }
                    kitId = k.id;
                }
                if (a[1].equals("*")) {
                    km.resetCooldowns(null, kitId);
                } else {
                    OfflinePlayer op = Bukkit.getOfflinePlayer(a[1]);
                    km.resetCooldowns(op.getUniqueId(), kitId);
                }
                s.sendMessage(plugin.msg("cooldown-reset"));
                return true;
            }
            case "reload":
                plugin.reload();
                s.sendMessage(plugin.msg("reloaded"));
                return true;
            case "on":
                km.setEnabled(true);
                s.sendMessage(plugin.msg("enabled-global"));
                return true;
            case "off":
                km.setEnabled(false);
                s.sendMessage(plugin.msg("disabled-global"));
                return true;
            default:
                s.sendMessage(plugin.msg("usage-akit"));
                return true;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] a) {
        List<String> out = new ArrayList<>();
        if (!s.hasPermission("firestarkits.admin")) return out;
        if (a.length == 1) {
            for (String x : SUB) if (x.startsWith(a[0].toLowerCase())) out.add(x);
        } else if (a.length == 2) {
            String sub = a[0].toLowerCase();
            if (sub.equals("delete") || sub.equals("edit")) {
                for (Kit k : plugin.kits().all()) if (k.id.startsWith(a[1].toLowerCase())) out.add(k.id);
            } else if (sub.equals("give") || sub.equals("resetcooldown")) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p.getName().toLowerCase().startsWith(a[1].toLowerCase())) out.add(p.getName());
                }
                if (sub.equals("resetcooldown")) out.add("*");
            }
        } else if (a.length == 3) {
            String sub = a[0].toLowerCase();
            if (sub.equals("give") || sub.equals("resetcooldown")) {
                for (Kit k : plugin.kits().all()) if (k.id.startsWith(a[2].toLowerCase())) out.add(k.id);
            }
        }
        return out;
    }
}
