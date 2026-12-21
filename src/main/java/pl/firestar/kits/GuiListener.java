package pl.firestar.kits;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.regex.Pattern;

public class GuiListener implements Listener {

    private static final Pattern NAME = Pattern.compile("^[a-z0-9_]{1,24}$");

    private final FireStarKits plugin;

    public GuiListener(FireStarKits plugin) {
        this.plugin = plugin;
    }

    private Gui gui() {
        return plugin.gui();
    }

    private KitManager km() {
        return plugin.kits();
    }

    private void later(Runnable r) {
        Bukkit.getScheduler().runTask(plugin, r);
    }

    private void click(Player p) {
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.2f);
    }

    // ------------------------------------------------------------ klikniecia

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof GuiHolder)) return;
        if (!(e.getWhoClicked() instanceof Player)) return;
        GuiHolder h = (GuiHolder) top.getHolder();
        Player p = (Player) e.getWhoClicked();
        int raw = e.getRawSlot();
        boolean inTop = raw >= 0 && raw < top.getSize();

        switch (h.getType()) {
            case ITEMS:
                if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
                    e.setCancelled(true);
                    return;
                }
                if (inTop && raw >= Gui.ITEMS_AREA) {
                    e.setCancelled(true);
                    handleItems(p, h, top, raw);
                }
                return;
            case MATERIAL:
                if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
                    e.setCancelled(true);
                    return;
                }
                if (inTop && raw != Gui.M_ITEM) {
                    e.setCancelled(true);
                    handleMaterial(p, h, top, raw);
                }
                return;
            default:
                e.setCancelled(true);
                if (!inTop) return;
                break;
        }

        switch (h.getType()) {
            case MENU:
                handleMenu(p, raw);
                break;
            case PREVIEW:
                handlePreview(p, h, raw);
                break;
            case ADMIN_MAIN:
                handleAdminMain(p, e, raw);
                break;
            case ADMIN_KIT:
                handleAdminKit(p, h, e, raw);
                break;
            default:
                break;
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof GuiHolder)) return;
        GuiHolder h = (GuiHolder) top.getHolder();
        for (int raw : e.getRawSlots()) {
            if (raw >= top.getSize()) continue;
            switch (h.getType()) {
                case ITEMS:
                    if (raw >= Gui.ITEMS_AREA) {
                        e.setCancelled(true);
                        return;
                    }
                    break;
                case MATERIAL:
                    if (raw != Gui.M_ITEM) {
                        e.setCancelled(true);
                        return;
                    }
                    break;
                default:
                    e.setCancelled(true);
                    return;
            }
        }
    }

    // ------------------------------------------------------------ zamkniecie

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        Inventory inv = e.getInventory();
        if (!(inv.getHolder() instanceof GuiHolder)) return;
        GuiHolder h = (GuiHolder) inv.getHolder();
        if (h.getType() == GuiHolder.Type.ITEMS) {
            Kit k = km().get(h.getKitId());
            if (k != null) gui().saveItems(inv, k); // auto-zapis, zeby nie zgubic itemow
        } else if (h.getType() == GuiHolder.Type.MATERIAL) {
            ItemStack it = inv.getItem(Gui.M_ITEM);
            if (it != null && it.getType() != Material.AIR) {
                Player p = (Player) e.getPlayer();
                Map<Integer, ItemStack> left = p.getInventory().addItem(it);
                for (ItemStack l : left.values()) p.getWorld().dropItemNaturally(p.getLocation(), l);
                inv.setItem(Gui.M_ITEM, null);
            }
        }
    }

    // ------------------------------------------------------------ menu gracza

    private void handleMenu(Player p, int slot) {
        Kit k = km().getBySlot(slot);
        if (k == null) return;
        click(p);
        later(() -> gui().openPreview(p, k));
    }

    private void handlePreview(Player p, GuiHolder h, int slot) {
        Kit k = km().get(h.getKitId());
        if (k == null) {
            p.closeInventory();
            return;
        }
        int claim = plugin.getConfig().getInt("preview.claim-slot", 39);
        int back = plugin.getConfig().getInt("preview.back-slot", 41);
        if (slot == back) {
            click(p);
            later(() -> gui().openMenu(p));
        } else if (slot == claim) {
            later(() -> {
                boolean ok = plugin.claim(p, k);
                if (ok) p.closeInventory();
            });
        }
    }

    // ------------------------------------------------------------ admin: lista

    private void handleAdminMain(Player p, InventoryClickEvent e, int slot) {
        if (!p.hasPermission("firestarkits.admin")) return;

        for (int i = 0; i < Gui.ADMIN_KIT_SLOTS.length; i++) {
            if (Gui.ADMIN_KIT_SLOTS[i] == slot) {
                int idx = 0;
                for (Kit k : km().all()) {
                    if (idx++ == i) {
                        click(p);
                        later(() -> gui().openKitEditor(p, k));
                        return;
                    }
                }
                return;
            }
        }

        switch (slot) {
            case 46:
                click(p);
                later(() -> plugin.input().ask(p, "prompt-create", text -> {
                    String id = text.toLowerCase();
                    if (!NAME.matcher(id).matches()) {
                        p.sendMessage(plugin.msg("invalid-name"));
                        gui().openAdminMain(p);
                        return;
                    }
                    if (km().get(id) != null) {
                        p.sendMessage(plugin.msg("already-exists", "%kit%", id));
                        gui().openAdminMain(p);
                        return;
                    }
                    Kit k = km().create(id);
                    p.sendMessage(plugin.msg("created", "%kit%", id));
                    gui().openKitEditor(p, k);
                }, () -> gui().openAdminMain(p)));
                break;
            case 48:
                click(p);
                km().setEnabled(!km().isEnabled());
                later(() -> gui().openAdminMain(p));
                break;
            case 50:
                if (e.isShiftClick()) {
                    km().resetCooldowns(null, null);
                    p.sendMessage(plugin.msg("cooldown-reset"));
                    click(p);
                }
                break;
            case 52:
                click(p);
                plugin.reload();
                p.sendMessage(plugin.msg("reloaded"));
                later(() -> gui().openAdminMain(p));
                break;
            default:
                break;
        }
    }

    // ------------------------------------------------------------ admin: edytor zestawu

    private void handleAdminKit(Player p, GuiHolder h, InventoryClickEvent e, int slot) {
        if (!p.hasPermission("firestarkits.admin")) return;
        Kit k = km().get(h.getKitId());
        if (k == null) {
            p.closeInventory();
            return;
        }

        switch (slot) {
            case Gui.E_PREVIEW:
                click(p);
                later(() -> gui().openPreview(p, k));
                break;
            case Gui.E_MATERIAL:
                click(p);
                later(() -> gui().openMaterialPicker(p, k));
                break;
            case Gui.E_ITEMS:
                click(p);
                later(() -> gui().openItemsEditor(p, k));
                break;
            case Gui.E_SLOT:
                click(p);
                later(() -> plugin.input().ask(p, "prompt-slot", text -> {
                    int s;
                    try {
                        s = Integer.parseInt(text.trim());
                    } catch (NumberFormatException ex) {
                        p.sendMessage(plugin.msg("invalid-number"));
                        gui().openKitEditor(p, k);
                        return;
                    }
                    if (s < 0 || s > 44) {
                        p.sendMessage(plugin.msg("slot-invalid"));
                    } else if (gui().decoSlots().contains(s)) {
                        p.sendMessage(plugin.msg("slot-decoration", "%slot%", String.valueOf(s)));
                    } else {
                        Kit other = km().getBySlot(s);
                        if (other != null && other != k) {
                            p.sendMessage(plugin.msg("slot-taken", "%slot%", String.valueOf(s), "%kit%", other.id));
                        } else {
                            k.slot = s;
                            km().saveKits();
                            p.sendMessage(plugin.msg("saved"));
                        }
                    }
                    gui().openKitEditor(p, k);
                }, () -> gui().openKitEditor(p, k)));
                break;
            case Gui.E_COOLDOWN:
                click(p);
                later(() -> plugin.input().ask(p, "prompt-cooldown", text -> {
                    try {
                        long v = Long.parseLong(text.trim());
                        k.cooldown = v < 0 ? -1 : v;
                        km().saveKits();
                        p.sendMessage(plugin.msg("saved"));
                    } catch (NumberFormatException ex) {
                        p.sendMessage(plugin.msg("invalid-number"));
                    }
                    gui().openKitEditor(p, k);
                }, () -> gui().openKitEditor(p, k)));
                break;
            case Gui.E_PERMISSION:
                click(p);
                later(() -> plugin.input().ask(p, "prompt-permission", text -> {
                    String t = text.trim();
                    if (t.equalsIgnoreCase("brak") || t.equalsIgnoreCase("none") || t.equals("-")) t = "";
                    k.permission = t;
                    km().saveKits();
                    p.sendMessage(plugin.msg("saved"));
                    gui().openKitEditor(p, k);
                }, () -> gui().openKitEditor(p, k)));
                break;
            case Gui.E_RANK:
                click(p);
                later(() -> plugin.input().ask(p, "prompt-rank", text -> {
                    k.rank = text.trim();
                    km().saveKits();
                    p.sendMessage(plugin.msg("saved"));
                    gui().openKitEditor(p, k);
                }, () -> gui().openKitEditor(p, k)));
                break;
            case Gui.E_DELETE:
                if (!e.isShiftClick()) {
                    p.sendMessage(plugin.msg("shift-to-delete"));
                    break;
                }
                km().delete(k.id);
                p.sendMessage(plugin.msg("deleted", "%kit%", k.id));
                later(() -> gui().openAdminMain(p));
                break;
            case Gui.E_RESET:
                km().resetCooldowns(null, k.id);
                p.sendMessage(plugin.msg("cooldown-reset"));
                click(p);
                break;
            case Gui.E_TOGGLE:
                click(p);
                k.enabled = !k.enabled;
                km().saveKits();
                later(() -> gui().openKitEditor(p, k));
                break;
            case Gui.E_BACK:
                click(p);
                later(() -> gui().openAdminMain(p));
                break;
            default:
                break;
        }
    }

    // ------------------------------------------------------------ admin: itemy

    private void handleItems(Player p, GuiHolder h, Inventory top, int slot) {
        Kit k = km().get(h.getKitId());
        if (k == null) {
            p.closeInventory();
            return;
        }
        switch (slot) {
            case Gui.I_SAVE:
                gui().saveItems(top, k);
                p.sendMessage(plugin.msg("saved"));
                click(p);
                later(() -> gui().openKitEditor(p, k));
                break;
            case Gui.I_CLEAR:
                for (int i = 0; i < Gui.ITEMS_AREA; i++) top.setItem(i, null);
                click(p);
                break;
            case Gui.I_BACK:
                click(p);
                later(() -> gui().openKitEditor(p, k)); // zapis robi InventoryCloseEvent
                break;
            default:
                break;
        }
    }

    // ------------------------------------------------------------ admin: material

    private void handleMaterial(Player p, GuiHolder h, Inventory top, int slot) {
        Kit k = km().get(h.getKitId());
        if (k == null) {
            p.closeInventory();
            return;
        }
        if (slot == Gui.M_SAVE) {
            ItemStack it = top.getItem(Gui.M_ITEM);
            if (it != null && it.getType() != Material.AIR) {
                k.material = it.getType();
                km().saveKits();
                p.sendMessage(plugin.msg("saved"));
            }
            click(p);
            later(() -> gui().openKitEditor(p, k)); // item wraca do gracza w InventoryCloseEvent
        } else if (slot == Gui.M_BACK) {
            click(p);
            later(() -> gui().openKitEditor(p, k));
        }
    }
}
