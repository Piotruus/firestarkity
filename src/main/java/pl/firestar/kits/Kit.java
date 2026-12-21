package pl.firestar.kits;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class Kit {
    public final String id;
    public String rank;          // nazwa rangi pokazywana w menu (z kodami &)
    public String permission;    // pusty = brak wymagania
    public Material material = Material.PAPER;
    public int slot = 20;
    public long cooldown = 3600; // sekundy; 0 = brak, -1 = jednorazowy
    public boolean enabled = true;
    public List<ItemStack> items = new ArrayList<>();

    public Kit(String id) {
        this.id = id;
        this.rank = id.toUpperCase();
        this.permission = "";
    }
}
