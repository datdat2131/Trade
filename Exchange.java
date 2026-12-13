package vn.astraxtrade;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static vn.astraxtrade.Util.DIV;
import static vn.astraxtrade.Util.fmt;
import static vn.astraxtrade.Util.item;

/**
 * Đổi vật phẩm đào được lấy Avast. Admin tự quyết định vật phẩm nào được thu mua và giá bao nhiêu.
 * Chỉ nhận vật phẩm "nguyên bản" (không tên, không phù phép) để tránh đổi nhầm đồ xịn.
 */
final class Exchange implements Listener {
    final AstraxTrade pl;
    final Store s;
    final Trading t;

    Exchange(AstraxTrade pl) { this.pl = pl; this.s = pl.store; this.t = pl.trading; }

    long price(Material m) {
        Long v = s.exchange.get(m.name());
        return v == null ? 0 : v;
    }

    /** Số vật phẩm nguyên bản loại m trong túi đồ (36 ô chính). */
    int count(Player p, Material m) {
        ItemStack plain = new ItemStack(m);
        int c = 0;
        for (ItemStack i : p.getInventory().getStorageContents()) if (i != null && i.isSimilar(plain)) c += i.getAmount();
        return c;
    }

    /** Đổi tối đa qty vật phẩm. Trả về {số lượng đã đổi, Avast nhận được}. */
    long[] trade(Player p, Material m, int qty, boolean quiet) {
        long[] none = {0, 0};
        long unit = price(m);
        if (unit <= 0) { if (!quiet) pl.msg(p, "§cServer không thu mua vật phẩm này."); return none; }
        int n = Math.min(qty, count(p, m));
        if (n <= 0) { if (!quiet) pl.msg(p, "§cBạn không có vật phẩm này trong túi đồ."); return none; }
        UUID u = p.getUniqueId();
        EarnData d = pl.earn.data(u);
        long per = pl.earn.scale("EXCHANGE", unit);
        long cap = pl.getConfig().getLong("exchange.daily-cap", 0);
        if (cap > 0) {
            long room = cap - d.exchangeEarned;
            if (room < per) { if (!quiet) pl.msg(p, "§cBạn đã đạt giới hạn kiếm Avast từ đổi vật phẩm hôm nay (" + fmt(cap) + ")."); return none; }
            n = (int) Math.min(n, room / per);
        }
        Map<Integer, ItemStack> left = p.getInventory().removeItem(new ItemStack(m, n));
        int notRemoved = 0;
        for (ItemStack i : left.values()) notRemoved += i.getAmount();
        int removed = n - notRemoved;
        if (removed <= 0) return none;
        long gross = per * removed;
        t.add(u, gross);
        d.exchangeEarned += gross;
        s.hist(u, "Đổi " + removed + "x " + Util.pretty(m) + ": §a+" + fmt(gross) + " " + t.cur());
        s.log("EXCHANGE " + p.getName() + " " + m.name() + " x" + removed + " +" + gross);
        s.save();
        if (!quiet) {
            pl.msg(p, "§a✔ Đã đổi §f" + removed + "x " + Util.pretty(m) + " §8» " + t.money(Cur.AVAST, gross) + pl.earn.tag("EXCHANGE"));
            t.sound(p);
        }
        return new long[]{removed, gross};
    }

    void sellAll(Player p) {
        long items = 0, gold = 0;
        for (String k : new ArrayList<>(s.exchange.keySet())) {
            Material m = Material.matchMaterial(k);
            if (m == null) continue;
            long[] r = trade(p, m, Integer.MAX_VALUE, true);
            items += r[0];
            gold += r[1];
        }
        if (items == 0) pl.msg(p, "§7Không có vật phẩm nào để đổi (hoặc bạn đã đạt giới hạn hôm nay).");
        else {
            pl.msg(p, "§a✔ Đã đổi §f" + fmt(items) + " §avật phẩm §8» " + t.money(Cur.AVAST, gold) + pl.earn.tag("EXCHANGE"));
            t.sound(p);
        }
    }

    // ------------------------------------------------------------------ GUI
    ItemStack icon(Player p, Material m, boolean admin) {
        ItemStack i = new ItemStack(m);
        ItemMeta mm = i.getItemMeta();
        long unit = price(m);
        List<String> lore = new ArrayList<>();
        lore.add(DIV);
        lore.add("§7Giá thu mua  " + t.money(Cur.AVAST, pl.earn.scale("EXCHANGE", unit)) + " §7/ cái" + pl.earn.tag("EXCHANGE"));
        if (admin) {
            lore.add("§7Giá gốc  §f" + fmt(unit));
            lore.add(DIV);
            lore.add("§aTrái §7+1  §8•  §cPhải §7-1");
            lore.add("§aShift+Trái §7+10  §8•  §cShift+Phải §7-10");
            lore.add("§cQ (thả đồ) §7để xóa khỏi danh sách");
        } else {
            lore.add("§7Bạn đang có  §f" + count(p, m));
            lore.add(DIV);
            lore.add("§a▸ Trái: đổi 1 stack");
            lore.add("§a▸ Phải: đổi 1 cái");
            lore.add("§a▸ Shift+Trái: đổi tất cả");
        }
        mm.setLore(lore);
        i.setItemMeta(mm);
        return i;
    }

    void open(Player p, int page, boolean admin) {
        List<Material> list = s.exchange.keySet().stream().map(k -> Material.matchMaterial(k))
                .filter(m -> m != null).collect(Collectors.toList());
        int pages = Math.max(1, (list.size() + 44) / 45);
        page = Math.max(0, Math.min(page, pages - 1));
        Gui.TradeHolder h = new Gui.TradeHolder(admin ? "exchange-admin" : "exchange");
        h.page = page;
        h.admin = admin;
        Inventory inv = pl.gui.make(h, 54, (admin ? "§c[Admin] " : "") + Gui.title("Đổi vật phẩm", page + 1, pages));
        for (int i = 0; i < 45; i++) {
            int idx = page * 45 + i;
            if (idx >= list.size()) break;
            inv.setItem(i, icon(p, list.get(idx), admin));
            h.keys[i] = list.get(idx).name();
        }
        if (list.isEmpty()) inv.setItem(22, item(Material.GRAY_DYE, "§7Chưa có vật phẩm nào được thu mua",
                admin ? "§7Cầm vật phẩm trên con trỏ rồi click nút §a+" : "§7Admin chưa thêm vật phẩm nào."));
        if (page > 0) inv.setItem(45, pl.gui.prev(page, pages));
        if (admin) {
            inv.setItem(47, item(Material.LIME_DYE, "§a§l+ Thêm vật phẩm", "§7Cầm vật phẩm trên con trỏ chuột", "§7rồi click vào đây.",
                    "§7Giá mặc định: §f" + fmt(pl.getConfig().getLong("exchange.default-price", 10)), "§8(vật phẩm không bị mất)"));
        } else {
            inv.setItem(47, item(Material.HOPPER, "§6§lĐổi tất cả", "§7Đổi mọi vật phẩm được thu mua", "§7có trong túi đồ của bạn.", "", "§a▸ Click để đổi"));
        }
        long cap = pl.getConfig().getLong("exchange.daily-cap", 0);
        EarnData d = pl.earn.data(p.getUniqueId());
        inv.setItem(48, item(Material.KNOWLEDGE_BOOK, "§eHướng dẫn", "§7Mang vật phẩm đào được tới đây", "§7để đổi lấy Avast.",
                "§8Chỉ nhận vật phẩm nguyên bản.", cap > 0 ? "§7Hôm nay  §f" + fmt(d.exchangeEarned) + "/" + fmt(cap) : "§7Không giới hạn mỗi ngày"));
        pl.gui.back(inv);
        if (page < pages - 1) inv.setItem(53, pl.gui.next(page + 1, pages));
        Util.bar(inv, 45, 54, Material.GRAY_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof Gui.TradeHolder h)) return;
        if (!h.type.equals("exchange") && !h.type.equals("exchange-admin")) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != top) return;
        int slot = e.getRawSlot();
        if (slot < 0 || slot >= 54) return;
        boolean admin = h.admin && p.hasPermission("astraxtrade.admin");

        if (slot < 45 && h.keys[slot] != null) {
            Material m = Material.matchMaterial(h.keys[slot]);
            if (m == null) return;
            if (admin) {
                if (e.getClick().name().endsWith("DROP")) {
                    s.exchange.remove(m.name());
                    s.log("EXCHANGE-REMOVE " + m.name() + " by " + p.getName());
                    s.save();
                    pl.msg(p, "§aĐã xóa §f" + Util.pretty(m) + " §akhỏi danh sách thu mua.");
                } else if (e.isLeftClick() || e.isRightClick()) {
                    long step = e.isShiftClick() ? 10 : 1;
                    long v = Math.max(1, price(m) + (e.isLeftClick() ? step : -step));
                    s.exchange.put(m.name(), v);
                    s.log("EXCHANGE-SET " + m.name() + " " + v + " by " + p.getName());
                    s.save();
                } else return;
                open(p, h.page, true);
            } else {
                int qty = e.isShiftClick() ? Integer.MAX_VALUE : e.isLeftClick() ? new ItemStack(m).getMaxStackSize() : 1;
                trade(p, m, qty, false);
                open(p, h.page, false);
            }
        } else if (slot == 45 && h.page > 0) open(p, h.page - 1, admin);
        else if (slot == 53) open(p, h.page + 1, admin);
        else if (slot == 47) {
            if (admin) {
                ItemStack held = e.getCursor();
                if (held == null || held.getType().isAir()) { pl.msg(p, "§cHãy cầm vật phẩm trên con trỏ rồi click vào nút này."); return; }
                if (!s.exchange.containsKey(held.getType().name())) {
                    s.exchange.put(held.getType().name(), pl.getConfig().getLong("exchange.default-price", 10));
                    s.log("EXCHANGE-ADD " + held.getType().name() + " by " + p.getName());
                    s.save();
                }
                open(p, h.page, true);
            } else { sellAll(p); open(p, h.page, false); }
        }
        else if (slot == 49) { if (admin) pl.adminGui.panel(p); else pl.gui.earn(p); }
    }
}
