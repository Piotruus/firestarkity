package pl.firestar.kits;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Util {

    private static final Pattern HEX = Pattern.compile("&#([A-Fa-f0-9]{6})");

    private Util() {
    }

    public static String color(String s) {
        if (s == null) return "";
        Matcher m = HEX.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            StringBuilder r = new StringBuilder("\u00a7x");
            for (char c : m.group(1).toCharArray()) r.append('\u00a7').append(c);
            m.appendReplacement(sb, Matcher.quoteReplacement(r.toString()));
        }
        m.appendTail(sb);
        return ChatColor.translateAlternateColorCodes('&', sb.toString());
    }

    public static List<String> color(List<String> list) {
        List<String> out = new ArrayList<>();
        for (String s : list) out.add(color(s));
        return out;
    }

    public static ItemStack item(Material mat, String name, List<String> lore) {
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            if (name != null) meta.setDisplayName(name);
            if (lore != null && !lore.isEmpty()) meta.setLore(lore);
            it.setItemMeta(meta);
        }
        return it;
    }

    public static ItemStack item(Material mat, String name, String... lore) {
        List<String> l = new ArrayList<>();
        for (String s : lore) l.add(color(s));
        return item(mat, color(name), l);
    }

    public static String time(long sec) {
        if (sec <= 0) return "0s";
        long d = sec / 86400, h = (sec % 86400) / 3600, m = (sec % 3600) / 60, s = sec % 60;
        List<String> parts = new ArrayList<>();
        if (d > 0) parts.add(d + "d");
        if (h > 0) parts.add(h + "h");
        if (m > 0) parts.add(m + "m");
        if (s > 0) parts.add(s + "s");
        if (parts.size() > 2) parts = parts.subList(0, 2);
        return String.join(" ", parts);
    }
}
