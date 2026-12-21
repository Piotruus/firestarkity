package pl.firestar.kits;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Gui {

    public static final int ITEMS_AREA = 45; // sloty 0-44 w edytorze itemow

    private final FireStarKits plugin;

    public Gui(FireStarKits plugin) {
        this.plugin = plugin;
    }

    private KitManager km() {
        return plugin.kits();
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    // ------------------------------------------------------------ dekoracje

    private ItemStack pane(Material m) {
        return Util.item(m, " ", new ArrayList<String>());
    }

    private Material mat(String name, Material def) {
        Material m = name == null ? null : Material.matchMaterial(name);
        return m == null ? def : m;
    }

    private void decorate(Inventory inv) {
        List<String> layout = cfg().getStringList("gui.layout");
        for (int row = 0; row < layout.size() && row * 9 < inv.getSize(); row++) {
            String line = layout.get(row);
            for (int col = 0; col < 9 && col < line.length(); col++) {
                char ch = line.charAt(col);
                if (ch == ' ') continue;
                Material m = mat(cfg().getString("gui.decorations." + ch), null);
                if (m != null) inv.setItem(row * 9 + col, pane(m));
            }
        }
    }

    /** Sloty zajete przez ramke (nie wolno tam stawiac zestawow). */
    public Set<Integer> decoSlots() {
        Set<Integer> set = new HashSet<>();
        List<String> layout = cfg().getStringList("gui.layout");
        for (int row = 0; row < layout.size(); row++) {
            String line = layout.get(row);
            for (int col = 0; col < 9 && col < line.length(); col++) {
                if (line.charAt(col) != ' ') set.add(row * 9 + col);
            }
        }
        return set;
    }

    private void fill(Inventory inv) {
        ItemStack f = pane(mat(cfg().getString("gui.filler"), Material.GRAY_STAINED_GLASS_PANE));
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, f);
    }

    private Inventory create(GuiHolder h, int size, String title) {
        Inventory inv = Bukkit.createInventory(h, size, Util.color(title));
        h.setInventory(inv);
        return inv;
    }

    // ------------------------------------------------------------ menu gracza

    public void openMenu(Player p) {
        GuiHolder h = new GuiHolder(GuiHolder.Type.MENU, null);
        Inventory inv = create(h, 45, cfg().getString("menu.title", "&8Zestawy"));
        decorate(inv);
        for (Kit k : km().all()) {
            if (k.slot >= 0 && k.slot < 45) inv.setItem(k.slot, kitIcon(p, k));
        }
        p.openInventory(inv);
    }

    private ItemStack kitIcon(Player p, Kit k) {
        String name = cfg().getString("menu.kit-name", "&fZESTAW [%rank%]")
                .replace("%rank%", k.rank).replace("%kit%", k.id);
        List<String> lore = new ArrayList<>();
        for (String l : cfg().getStringList("menu.lore")) {
            lore.add(l.replace("%rank%", k.rank).replace("%kit%", k.id));
        }
        long rem = km().remaining(p, k);
        if (!k.enabled) {
            lore.addAll(cfg().getStringList("menu.lore-disabled"));
        } else if (rem == -1) {
            lore.addAll(cfg().getStringList("menu.lore-once"));
        } else if (rem > 0) {
            for (String l : cfg().getStringList("menu.lore-cooldown")) lore.add(l.replace("%time%", Util.time(rem)));
        }
        return Util.item(k.material, Util.color(name), Util.color(lore));
    }

    // ------------------------------------------------------------ podglad

    public void openPreview(Player p, Kit k) {
        GuiHolder h = new GuiHolder(GuiHolder.Type.PREVIEW, k.id);
        Inventory inv = create(h, 45, cfg().getString("preview.title", "&8Podgląd zestawu"));
        decorate(inv);

        int idx = 0;
        outer:
        for (int row = 1; row <= 3; row++) {
            for (int col = 1; col <= 7; col++) {
                if (idx >= k.items.size()) break outer;
                inv.setItem(row * 9 + col, k.items.get(idx++).clone());
            }
        }

        int claimSlot = cfg().getInt("preview.claim-slot", 39);
        int backSlot = cfg().getInt("preview.back-slot", 41);
        if (km().hasAccess(p, k)) {
            inv.setItem(claimSlot, named(Material.LIME_DYE, cfg().getString("preview.claim-name", "&aOdbierz")));
        } else {
            inv.setItem(claimSlot, named(Material.RED_DYE, cfg().getString("preview.no-rank-name", "&cBrak rangi")));
        }
        inv.setItem(backSlot, named(Material.BARRIER, cfg().getString("preview.back-name", "&cPowrót")));
        p.openInventory(inv);
    }

    private ItemStack named(Material m, String name) {
        return Util.item(m, Util.color(name), new ArrayList<String>());
    }

    // ------------------------------------------------------------ panel admina

    public static final int[] ADMIN_KIT_SLOTS = buildAdminSlots();

    private static int[] buildAdminSlots() {
        int[] s = new int[28];
        int i = 0;
        for (int r = 1; r <= 4; r++) for (int c = 1; c <= 7; c++) s[i++] = r * 9 + c;
        return s;
    }

    public void openAdminMain(Player p) {
        GuiHolder h = new GuiHolder(GuiHolder.Type.ADMIN_MAIN, null);
        Inventory inv = create(h, 54, "&8Panel zestawów");
        fill(inv);

        int i = 0;
        for (Kit k : km().all()) {
            if (i >= ADMIN_KIT_SLOTS.length) break;
            inv.setItem(ADMIN_KIT_SLOTS[i++], adminKitIcon(k));
        }

        inv.setItem(46, Util.item(Material.NAME_TAG, "&a&lNowy zestaw",
                "&7Kliknij, aby utworzyć nowy zestaw."));
        boolean on = km().isEnabled();
        inv.setItem(48, Util.item(on ? Material.LIME_DYE : Material.RED_DYE,
                on ? "&aZestawy: WŁĄCZONE" : "&cZestawy: WYŁĄCZONE",
                "&7Kliknij, aby " + (on ? "wyłączyć" : "włączyć") + " odbieranie zestawów."));
        inv.setItem(50, Util.item(Material.CLOCK, "&eReset wszystkich cooldownów",
                "&7Kliknij z &fSHIFT&7, aby zresetować", "&7cooldowny wszystkim graczom."));
        inv.setItem(52, Util.item(Material.REPEATER, "&bPrzeładuj",
                "&7Przeładowuje config.yml i kits.yml."));
        p.openInventory(inv);
    }

    private ItemStack adminKitIcon(Kit k) {
        String cd = k.cooldown < 0 ? "jednorazowy" : (k.cooldown == 0 ? "brak" : Util.time(k.cooldown));
        return Util.item(k.material, "&e" + k.id + " &8[" + k.rank + "&8]",
                "&7Status: " + (k.enabled ? "&aWłączony" : "&cWyłączony"),
                "&7Slot: &f" + k.slot,
                "&7Cooldown: &f" + cd,
                "&7Permisja: &f" + (k.permission.isEmpty() ? "brak" : k.permission),
                "&7Przedmiotów: &f" + k.items.size(),
                "",
                "&eKliknij, aby edytować.");
    }

    // ------------------------------------------------------------ edytor zestawu

    public static final int E_PREVIEW = 13, E_MATERIAL = 20, E_ITEMS = 21, E_SLOT = 22, E_COOLDOWN = 23,
            E_PERMISSION = 24, E_RANK = 25, E_DELETE = 29, E_RESET = 30, E_TOGGLE = 31, E_BACK = 33;

    public void openKitEditor(Player p, Kit k) {
        GuiHolder h = new GuiHolder(GuiHolder.Type.ADMIN_KIT, k.id);
        Inventory inv = create(h, 45, "&8Edycja: " + k.id);
        decorate(inv);

        inv.setItem(E_PREVIEW, Util.item(Material.ENDER_EYE, "&fPodgląd zestawu", "&7Kliknij, aby zobaczyć podgląd."));
        inv.setItem(E_MATERIAL, Util.item(k.material, "&fMateriał ikony",
                "&e● &fAktualny: &e" + k.material.name(), "&e● &fKliknij, aby zmienić."));
        inv.setItem(E_ITEMS, Util.item(Material.CHEST, "&fZawartość zestawu",
                "&e● &fIlość przedmiotów: &e" + k.items.size(), "&e● &fKliknij, aby edytować."));
        inv.setItem(E_SLOT, Util.item(Material.MAP, "&fSlot w menu",
                "&e● &fAktualny slot: &e" + k.slot, "&e● &fKliknij, aby zmienić."));
        String cd = k.cooldown < 0 ? "jednorazowy" : (k.cooldown == 0 ? "brak" : Util.time(k.cooldown));
        inv.setItem(E_COOLDOWN, Util.item(Material.CLOCK, "&fCooldown",
                "&e● &fAktualny: &e" + cd, "&e● &fKliknij, aby zmienić (sekundy)."));
        inv.setItem(E_PERMISSION, Util.item(Material.NAME_TAG, "&fPermisja",
                "&e● &fAktualna: &e" + (k.permission.isEmpty() ? "brak" : k.permission), "&e● &fKliknij, aby zmienić."));
        inv.setItem(E_RANK, Util.item(Material.OAK_SIGN, "&fNazwa rangi",
                "&e● &fAktualna: " + k.rank, "&e● &fKliknij, aby zmienić."));
        inv.setItem(E_DELETE, Util.item(Material.TNT, "&c&lUsuń zestaw",
                "&7Kliknij z &fSHIFT&7, aby usunąć."));
        inv.setItem(E_RESET, Util.item(Material.SNOWBALL, "&eReset cooldownu",
                "&7Resetuje cooldown tego zestawu", "&7wszystkim graczom."));
        inv.setItem(E_TOGGLE, Util.item(k.enabled ? Material.LIME_DYE : Material.RED_DYE,
                k.enabled ? "&aZestaw WŁĄCZONY" : "&cZestaw WYŁĄCZONY", "&7Kliknij, aby przełączyć."));
        inv.setItem(E_BACK, Util.item(Material.BARRIER, "&cPowrót", "&7Wróć do listy zestawów."));
        p.openInventory(inv);
    }

    // ------------------------------------------------------------ edytor itemow

    public static final int I_SAVE = 48, I_CLEAR = 49, I_BACK = 50;

    public void openItemsEditor(Player p, Kit k) {
        GuiHolder h = new GuiHolder(GuiHolder.Type.ITEMS, k.id);
        Inventory inv = create(h, 54, "&8Zawartość: " + k.id);
        for (int i = 0; i < k.items.size() && i < ITEMS_AREA; i++) inv.setItem(i, k.items.get(i).clone());
        ItemStack f = pane(mat(cfg().getString("gui.filler"), Material.GRAY_STAINED_GLASS_PANE));
        for (int i = ITEMS_AREA; i < 54; i++) inv.setItem(i, f);
        inv.setItem(I_SAVE, Util.item(Material.SLIME_BALL, "&aZapisz", "&7Zapisuje przedmioty zestawu."));
        inv.setItem(I_CLEAR, Util.item(Material.BARRIER, "&cWyczyść", "&7Usuwa wszystkie przedmioty z zestawu."));
        inv.setItem(I_BACK, Util.item(Material.REDSTONE, "&cPowrót", "&7Zapisuje i wraca do edytora."));
        p.openInventory(inv);
    }

    public void saveItems(Inventory inv, Kit k) {
        List<ItemStack> list = new ArrayList<>();
        for (int i = 0; i < ITEMS_AREA; i++) {
            ItemStack it = inv.getItem(i);
            if (it != null && it.getType() != Material.AIR) list.add(it.clone());
        }
        k.items = list;
        km().saveKits();
    }

    // ------------------------------------------------------------ wybor materialu

    public static final int M_ITEM = 13, M_BACK = 11, M_SAVE = 15;

    public void openMaterialPicker(Player p, Kit k) {
        GuiHolder h = new GuiHolder(GuiHolder.Type.MATERIAL, k.id);
        Inventory inv = create(h, 27, "&8Materiał: " + k.id);
        fill(inv);
        inv.setItem(M_ITEM, null);
        inv.setItem(M_BACK, Util.item(Material.REDSTONE, "&cPowrót", "&7Kliknij, aby wrócić."));
        inv.setItem(M_SAVE, Util.item(Material.SLIME_BALL, "&aZapisz",
                "&7Połóż przedmiot na środku,", "&7a potem kliknij, aby zapisać."));
        p.openInventory(inv);
    }
}
