package vn.astraxtrade;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Locale;

final class Util {
    private Util() { }

    /** Đường kẻ phân cách dùng chung trong lore. */
    static final String DIV = "§8§m                              ";

    /** Viền khung (hàng đầu, hàng cuối, cột trái/phải) bằng kính màu. */
    static void border(Inventory inv, Material m) {
        int size = inv.getSize();
        ItemStack pane = item(m, " ");
        for (int i = 0; i < size; i++) {
            int r = i / 9, c = i % 9;
            if ((r == 0 || r == size / 9 - 1 || c == 0 || c == 8) && inv.getItem(i) == null) inv.setItem(i, pane.clone());
        }
    }

    /** Lấp các ô trống trong khoảng [from, to) bằng kính. */
    static void bar(Inventory inv, int from, int to, Material m) {
        ItemStack pane = item(m, " ");
        for (int i = from; i < to; i++) if (inv.getItem(i) == null) inv.setItem(i, pane.clone());
    }

    /** Thanh tiến độ 10 ô. */
    static String progress(long cur, long max) {
        int n = max <= 0 ? 0 : (int) Math.min(10, cur * 10 / max);
        return "§a" + "■".repeat(n) + "§8" + "■".repeat(10 - n);
    }

    static String fmt(long n) { return String.format(Locale.US, "%,d", n); }

    static Long parse(String s) {
        try { return Long.parseLong(s.replace(",", "").replace("_", "")); } catch (Exception e) { return null; }
    }

    static ItemStack item(Material m, String name, String... lore) {
        return item(m, name, new ArrayList<>(Arrays.asList(lore)));
    }

    static ItemStack item(Material m, String name, List<String> lore) {
        ItemStack i = new ItemStack(m);
        ItemMeta mm = i.getItemMeta();
        mm.setDisplayName(name);
        if (!lore.isEmpty()) mm.setLore(lore);
        i.setItemMeta(mm);
        return i;
    }

    static void fill(Inventory inv, Material m) {
        ItemStack pane = item(m, " ");
        for (int i = 0; i < inv.getSize(); i++) if (inv.getItem(i) == null) inv.setItem(i, pane.clone());
    }

    static boolean canFit(Inventory inv, ItemStack it) {
        int need = it.getAmount();
        for (ItemStack s : inv.getStorageContents()) {
            if (s == null || s.getType().isAir()) need -= it.getMaxStackSize();
            else if (s.isSimilar(it)) need -= Math.max(0, s.getMaxStackSize() - s.getAmount());
            if (need <= 0) return true;
        }
        return false;
    }

    static String pretty(Material m) { return m.name().toLowerCase().replace('_', ' '); }

    static String itemName(ItemStack i) {
        ItemMeta m = i.getItemMeta();
        String n = (m != null && m.hasDisplayName()) ? ChatColor.stripColor(m.getDisplayName()) : pretty(i.getType());
        return n + " x" + i.getAmount();
    }

    static List<String> loreOf(ItemStack i) {
        ItemMeta m = i.getItemMeta();
        List<String> l = m == null ? null : m.getLore();
        return l == null ? new ArrayList<>() : new ArrayList<>(l);
    }

    /** Giá trên mỗi đơn vị vật phẩm. */
    static long unit(ItemStack i, long price) { return Math.max(1, price / Math.max(1, i.getAmount())); }

    static String left(long ts) {
        long m = Math.max(0, (ts - System.currentTimeMillis()) / 60000L);
        return (m / 60) + "h " + (m % 60) + "m";
    }

    static String stamp() { return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()); }

    static String shortStamp() { return new SimpleDateFormat("dd/MM HH:mm").format(new Date()); }

    static String enc(ItemStack i) { return Base64.getEncoder().encodeToString(i.serializeAsBytes()); }

    static ItemStack dec(String s) { return ItemStack.deserializeBytes(Base64.getDecoder().decode(s)); }
}
