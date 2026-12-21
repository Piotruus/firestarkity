package pl.firestar.kits;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class KitCommand implements CommandExecutor, TabCompleter {

    private final FireStarKits plugin;

    public KitCommand(FireStarKits plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(plugin.msg("player-only"));
            return true;
        }
        Player p = (Player) sender;
        if (!plugin.kits().isEnabled() && !p.hasPermission("firestarkits.admin")) {
            p.sendMessage(plugin.msg("kits-disabled"));
            return true;
        }
        if (args.length == 0) {
            plugin.gui().openMenu(p);
            return true;
        }
        Kit k = plugin.kits().get(args[0]);
        if (k == null) {
            p.sendMessage(plugin.msg("kit-not-found", "%kit%", args[0]));
            return true;
        }
        plugin.claim(p, k);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (Kit k : plugin.kits().all()) {
                if (k.id.startsWith(args[0].toLowerCase())) out.add(k.id);
            }
        }
        return out;
    }
}
