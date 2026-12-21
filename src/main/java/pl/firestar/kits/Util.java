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
    // <g:#RRGGBB:#RRGGBB>tekst</g>  lub z pogrubieniem: <g:#RRGGBB:#RRGGBB:b>tekst</g>
    private static final Pattern GRAD =
            Pattern.compile("<g:#([A-Fa-f0-9]{6}):#([A-Fa-f0-9]{6})(:b)?>(.*?)</g>");

    private Util() {
    }

    public static String color(String s) {
        if (s == null) return "";
        s = gradients(s);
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

    private static String gradients(String s) {
        Matcher g = GRAD.matcher(s);
        StringBuffer out = new StringBuffer();
        while (g.find()) {
            int c1 = Integer.parseInt(g.group(1), 16);
            int c2 = Integer.parseInt(g.group(2), 16);
            boolean bold = g.group(3) != null;
            String text = g.group(4);
            int n = text.length();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < n; i++) {
                double t = n <= 1 ? 0 : (double) i / (n - 1);
                int r = (int) Math.round(((c1 >> 16) & 255) + ((((c2 >> 16) & 255) - ((c1 >> 16) & 255)) * t));
                int gr = (int) Math.round(((c1 >> 8) & 255) + ((((c2 >> 8) & 255) - ((c1 >> 8) & 255)) * t));
                int b = (int) Math.round((c1 & 255) + (((c2 & 255) - (c1 & 255)) * t));
                sb.append(String.format("&#%02X%02X%02X", r, gr, b));
                if (bold) sb.append("&l");
                sb.append(text.charAt(i));
            }
            g.appendReplacement(out, Matcher.quoteReplacement(sb.toString()));
        }
        g.appendTail(out);
        return out.toString();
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

    private static final String SC_FROM = "abcdefghijklmnopqrstuvwxyz";
    private static final String SC_TO = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ";

    /** Male litery (small caps) - pomija kody kolorow (&a, &#RRGGBB, %placeholder%). */
    public static String sc(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        int n = s.length();
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            if (c == '&' && i + 1 < n) {
                if (s.charAt(i + 1) == '#' && i + 7 < n + 0 && i + 7 <= n - 1 + 1) {
                    int end = Math.min(n, i + 8);
                    sb.append(s, i, end);
                    i = end - 1;
                    continue;
                }
                sb.append(c).append(s.charAt(i + 1));
                i++;
                continue;
            }
            if (c == '%') {
                int e = s.indexOf('%', i + 1);
                if (e > 0) {
                    sb.append(s, i, e + 1);
                    i = e;
                    continue;
                }
            }
            int idx = SC_FROM.indexOf(Character.toLowerCase(c));
            sb.append(idx >= 0 ? SC_TO.charAt(idx) : c);
        }
        return sb.toString();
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
