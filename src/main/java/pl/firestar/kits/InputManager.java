package pl.firestar.kits;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Pobieranie wartosci od admina przez czat (zamyka GUI, czeka na wiadomosc). */
public class InputManager implements Listener {

    private static class Pending {
        Consumer<String> handler;
        Runnable onCancel;
        BukkitTask timeout;
    }

    private final FireStarKits plugin;
    private final Map<UUID, Pending> pending = new HashMap<>();

    public InputManager(FireStarKits plugin) {
        this.plugin = plugin;
    }

    public void ask(Player p, String promptKey, Consumer<String> handler, Runnable onCancel) {
        clear(p.getUniqueId());
        p.closeInventory();
        String cancel = plugin.getConfig().getString("settings.cancel-word", "anuluj");
        p.sendMessage(plugin.msg(promptKey, "%cancel%", cancel));

        Pending pd = new Pending();
        pd.handler = handler;
        pd.onCancel = onCancel;
        long ticks = plugin.getConfig().getLong("settings.input-timeout-seconds", 60) * 20L;
        UUID id = p.getUniqueId();
        pd.timeout = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Pending cur = pending.remove(id);
            if (cur == null) return;
            Player pl = Bukkit.getPlayer(id);
            if (pl != null) {
                pl.sendMessage(plugin.msg("input-timeout"));
                if (cur.onCancel != null) cur.onCancel.run();
            }
        }, ticks);
        pending.put(id, pd);
    }

    private void clear(UUID id) {
        Pending old = pending.remove(id);
        if (old != null && old.timeout != null) old.timeout.cancel();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        if (!pending.containsKey(id)) return;
        e.setCancelled(true);
        String text = e.getMessage().trim();
        Bukkit.getScheduler().runTask(plugin, () -> {
            Pending pd = pending.remove(id);
            if (pd == null) return;
            if (pd.timeout != null) pd.timeout.cancel();
            Player p = Bukkit.getPlayer(id);
            if (p == null) return;
            String cancel = plugin.getConfig().getString("settings.cancel-word", "anuluj");
            if (text.equalsIgnoreCase(cancel)) {
                p.sendMessage(plugin.msg("input-cancelled"));
                if (pd.onCancel != null) pd.onCancel.run();
                return;
            }
            pd.handler.accept(text);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        clear(e.getPlayer().getUniqueId());
    }
}
