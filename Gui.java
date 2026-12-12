package vn.astraxtrade;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static vn.astraxtrade.Util.fmt;
import static vn.astraxtrade.Util.item;

/** Mọi giao diện Inventory GUI của AstraxTrade + xử lý click. */
final class Gui implements Listener {

    static final class TradeHolder implements InventoryHolder {
        final String type;
        int page, ref;
        boolean prem, admin;
        final int[] ids = new int[54];
        Inventory inv;
        TradeHolder(String t) { type = t; }
        @Override public Inventory getInventory() { return inv; }
    }

    final AstraxTrade pl;
    final Store s;
    final Trading t;

    Gui(AstraxTrade pl) { this.pl = pl; this.s = pl.store; this.t = pl.trading; }

    String cur() { return t.cur(); }

    // ================================================================== MENU CHÍNH
    void main(Player p) {
        TradeHolder h = new TradeHolder("main");
        Inventory inv = Bukkit.createInventory(h, 36, "§9§l✦ ASTRAX TRADE ✦");
        h.inv = inv;
        inv.setItem(4, item(Material.NETHER_STAR, "§b§lTHE ULTIMATE MARKETPLACE",
                "§7Số dư: §e" + fmt(t.bal(p.getUniqueId())) + " " + cur(), "§7Phí giao dịch: §f" + pl.getConfig().getDouble("fee-percent", 5) + "%"));
        inv.setItem(10, item(Material.EMERALD, "§a§lPLAYER MARKET", "§7Chợ người chơi", "", "§eClick để mở"));
        inv.setItem(12, item(Material.DIAMOND, "§6§lPREMIUM SHOP", "§7Cửa hàng Admin", "", "§eClick để mở"));
        inv.setItem(14, item(Material.CLOCK, "§d§lAUCTION", "§7Đấu giá", "", "§eClick để mở"));
        inv.setItem(16, item(Material.CHEST, "§b§lMY LISTINGS", "§7Tin đang đăng bán", "", "§eClick để mở"));
        inv.setItem(20, item(Material.GOLD_INGOT, "§e§lMY WALLET", "§7Ví Avast", "", "§eClick để mở"));
        inv.setItem(24, item(Material.BOOK, "§b§lMARKET STATISTICS", "§7Thống kê thị trường", "", "§eClick để mở"));
        inv.setItem(31, item(Material.GLOWSTONE_DUST, "§8ASTRAXBOXMINE • ECONOMY SYSTEM"));
        Util.fill(inv, Material.BLUE_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    // ================================================================== PLAYER MARKET
    boolean matches(Listing l, Session se) {
        if (l.price < se.min || l.price > se.max) return false;
        if (se.text.isEmpty()) return true;
        String mat = Util.pretty(l.item.getType());
        ItemMeta m = l.item.getItemMeta();
        String dn = (m != null && m.hasDisplayName()) ? org.bukkit.ChatColor.stripColor(m.getDisplayName()).toLowerCase() : "";
        return mat.contains(se.text) || dn.contains(se.text);
    }

    ItemStack listingIcon(Listing l, boolean mine) {
        ItemStack i = l.item.clone();
        ItemMeta m = i.getItemMeta();
        List<String> lore = Util.loreOf(i);
        lore.add("");
        lore.add("§8──────────────");
        lore.add("§7Giá: §e" + fmt(l.price) + " " + cur() + " §8(" + fmt(Util.unit(l.item, l.price)) + "/đv)");
        lore.add("§7Người bán: §f" + l.sellerName);
        lore.add("§7Hết hạn sau: §f" + Util.left(l.expires));
        lore.add("§8ID #" + l.id);
        lore.add("");
        lore.add(mine ? "§cClick để thu hồi §7(đổi giá: /trade setprice " + l.id + " <giá>)" : "§aClick để mua");
        m.setLore(lore);
        i.setItemMeta(m);
        return i;
    }

    void market(Player p, int page, boolean admin) {
        Session se = pl.ses(p);
        List<Listing> list = s.listings.values().stream().filter(l -> matches(l, se))
                .sorted(Comparator.comparingLong((Listing l) -> l.price).thenComparingInt(l -> l.id))
                .collect(Collectors.toList());
        if (!se.asc) Collections.reverse(list);
        int pages = Math.max(1, (list.size() + 44) / 45);
        page = Math.max(0, Math.min(page, pages - 1));
        TradeHolder h = new TradeHolder("market");
        h.page = page;
        h.admin = admin;
        Inventory inv = Bukkit.createInventory(h, 54, (admin ? "§c[Admin] " : "") + "§9Player Market §8(" + (page + 1) + "/" + pages + ")");
        h.inv = inv;
        for (int i = 0; i < 45; i++) {
            int idx = page * 45 + i;
            if (idx >= list.size()) break;
            Listing l = list.get(idx);
            ItemStack ic = listingIcon(l, false);
            if (admin) {
                ItemMeta m = ic.getItemMeta();
                List<String> lore = Util.loreOf(ic);
                lore.add("§cShift+Click: gỡ tin (hoàn trả người bán)");
                m.setLore(lore);
                ic.setItemMeta(m);
            }
            inv.setItem(i, ic);
            h.ids[i] = l.id;
        }
        if (page > 0) inv.setItem(45, item(Material.ARROW, "§e« Trang trước"));
        inv.setItem(47, item(Material.HOPPER, "§6Sắp xếp giá: §f" + (se.asc ? "Thấp → Cao" : "Cao → Thấp"), "§7Click để đổi"));
        inv.setItem(49, item(Material.BARRIER, "§cVề menu chính"));
        boolean filtered = !se.text.isEmpty() || se.min > 0 || se.max != Long.MAX_VALUE;
        inv.setItem(51, item(Material.COMPASS, "§bTìm kiếm / Lọc",
                "§7Tên: §f" + (se.text.isEmpty() ? "-" : se.text),
                "§7Giá: §f" + fmt(se.min) + " - " + (se.max == Long.MAX_VALUE ? "∞" : fmt(se.max)),
                "§7/trade search <tên>", "§7/trade price <min> <max>",
                filtered ? "§eClick để xóa bộ lọc" : "§8(chưa lọc)"));
        if (page < pages - 1) inv.setItem(53, item(Material.ARROW, "§eTrang sau »"));
        Util.fill(inv, Material.GRAY_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    void mine(Player p) {
        UUID u = p.getUniqueId();
        List<Listing> mine = s.listings.values().stream().filter(l -> l.seller.equals(u)).collect(Collectors.toList());
        TradeHolder h = new TradeHolder("mine");
        Inventory inv = Bukkit.createInventory(h, 54, "§bMy Listings §8(" + mine.size() + ")");
        h.inv = inv;
        for (int i = 0; i < 45 && i < mine.size(); i++) {
            inv.setItem(i, listingIcon(mine.get(i), true));
            h.ids[i] = mine.get(i).id;
        }
        List<ItemStack> r = s.pending.get(u);
        inv.setItem(45, item(Material.ENDER_CHEST, "§dVật phẩm chờ nhận: §f" + (r == null ? 0 : r.size()),
                "§7Vật phẩm hoàn trả / mua khi đầy túi.", "§eClick để nhận"));
        inv.setItem(49, item(Material.BARRIER, "§cVề menu chính"));
        Util.fill(inv, Material.GRAY_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    // ================================================================== PREMIUM
    ItemStack premiumIcon(Premium pr, boolean admin) {
        ItemStack i = pr.item.clone();
        ItemMeta m = i.getItemMeta();
        List<String> lore = Util.loreOf(i);
        lore.add("");
        lore.add("§8──────────────");
        lore.add("§7Độ hiếm: " + pr.rarity.color + "§l" + pr.rarity.label);
        lore.add("§7Danh mục: §f" + pr.cat.label);
        if (t.discActive(pr))
            lore.add("§7Giá: §m" + fmt(pr.price) + "§r §e" + fmt(t.eff(pr)) + " " + cur() + " §c(-" + pr.discount + "%)");
        else lore.add("§7Giá: §e" + fmt(pr.price) + " " + cur());
        lore.add("§7Tồn kho: " + (pr.stock < 0 ? "§fKhông giới hạn" : pr.stock == 0 ? "§cHết hàng" : "§f" + pr.stock));
        if (pr.limit > 0) lore.add("§7Giới hạn mua: §f" + pr.limit + " §7/người");
        if (pr.event) lore.add("§dChỉ bán trong sự kiện" + (s.event ? " §a(đang diễn ra)" : " §c(đang tắt)"));
        if (pr.start > System.currentTimeMillis()) lore.add("§7Mở bán sau: §f" + Util.left(pr.start));
        if (admin) lore.add("§8ID #" + pr.id);
        lore.add("");
        lore.add(admin ? "§eClick để chỉnh sửa" : "§aClick để mua");
        m.setLore(lore);
        i.setItemMeta(m);
        return i;
    }

    void premium(Player p, int page, boolean admin) {
        Session se = pl.ses(p);
        List<Premium> list = s.premium.values().stream()
                .filter(x -> t.visible(x, admin) && (se.cat == null || x.cat == se.cat))
                .sorted(Comparator.comparingInt((Premium x) -> x.rarity.ordinal()).thenComparingInt(x -> x.id))
                .collect(Collectors.toList());
        int pages = Math.max(1, (list.size() + 35) / 36);
        page = Math.max(0, Math.min(page, pages - 1));
        TradeHolder h = new TradeHolder("premium");
        h.page = page;
        h.admin = admin;
        Inventory inv = Bukkit.createInventory(h, 54, (admin ? "§c[Admin] " : "") + "§6Premium Shop §8(" + (page + 1) + "/" + pages + ")");
        h.inv = inv;
        for (int i = 0; i < 36; i++) {
            int idx = page * 36 + i;
            if (idx >= list.size()) break;
            Premium pr = list.get(idx);
            inv.setItem(i, premiumIcon(pr, admin));
            h.ids[i] = pr.id;
        }
        inv.setItem(36, item(Material.CHEST, (se.cat == null ? "§a▶ " : "§f") + "Tất cả", "§7Hiển thị mọi danh mục"));
        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++)
            inv.setItem(37 + i, item(cats[i].icon, (se.cat == cats[i] ? "§a▶ " : "§f") + cats[i].label, "§7" + cats[i].desc));
        if (admin) inv.setItem(44, item(Material.LIME_DYE, "§a§l+ Thêm sản phẩm",
                "§7Cầm vật phẩm trên con trỏ chuột", "§7rồi click vào đây để thêm.", "§7(vật phẩm không bị mất)"));
        if (page > 0) inv.setItem(45, item(Material.ARROW, "§e« Trang trước"));
        inv.setItem(47, item(Material.GOLD_INGOT, "§eSố dư: §f" + fmt(t.bal(p.getUniqueId())) + " " + cur()));
        inv.setItem(49, item(Material.BARRIER, "§cVề menu chính"));
        if (page < pages - 1) inv.setItem(53, item(Material.ARROW, "§eTrang sau »"));
        Util.fill(inv, Material.YELLOW_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    /** Giao diện chỉnh sửa sản phẩm Premium (Admin). */
    void pedit(Player p, int id) {
        Premium pr = s.premium.get(id);
        if (pr == null) { premium(p, 0, true); return; }
        TradeHolder h = new TradeHolder("pedit");
        h.ref = id;
        Inventory inv = Bukkit.createInventory(h, 27, "§c[Admin] §6Sản phẩm #" + id);
        h.inv = inv;
        inv.setItem(4, premiumIcon(pr, true));
        inv.setItem(10, item(Material.GOLD_INGOT, "§eGiá: §f" + fmt(pr.price) + " " + cur(),
                "§7Trái +100 • Phải -100", "§7Shift+Trái +10,000 • Shift+Phải -10,000"));
        inv.setItem(11, item(Material.BARREL, "§eTồn kho: §f" + (pr.stock < 0 ? "Vô hạn" : String.valueOf(pr.stock)),
                "§7Trái +10 • Phải -10", "§7Shift+Click: đặt vô hạn"));
        inv.setItem(12, item(pr.cat.icon, "§eDanh mục: §f" + pr.cat.label, "§7Click để đổi"));
        inv.setItem(13, item(Material.AMETHYST_SHARD, "§eĐộ hiếm: " + pr.rarity.color + pr.rarity.label, "§7Click để đổi"));
        inv.setItem(14, item(Material.PAPER, "§eGiới hạn mua/người: §f" + (pr.limit == 0 ? "Không" : String.valueOf(pr.limit)),
                "§7Trái +1 • Phải -1"));
        inv.setItem(15, item(pr.event ? Material.FIREWORK_ROCKET : Material.GUNPOWDER, "§eChỉ bán khi có sự kiện: " + (pr.event ? "§aBật" : "§cTắt"),
                "§7Click để đổi", "§7Bật sự kiện: /tradeadmin event on"));
        inv.setItem(16, item(Material.EMERALD, "§eGiảm giá: §f" + pr.discount + "%", "§7Trái +5% • Phải -5%", "§7(giảm vô thời hạn, hẹn giờ dùng lệnh)"));
        inv.setItem(18, item(Material.ARROW, "§eQuay lại"));
        inv.setItem(22, item(Material.RED_CONCRETE, "§c§lXÓA SẢN PHẨM", "§7Shift+Click để xóa"));
        Util.fill(inv, Material.BLACK_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    // ================================================================== ĐẤU GIÁ
    ItemStack auctionIcon(Auction a) {
        ItemStack i = a.item.clone();
        ItemMeta m = i.getItemMeta();
        List<String> lore = Util.loreOf(i);
        lore.add("");
        lore.add("§8──────────────");
        if (a.bidder == null) lore.add("§7Giá khởi điểm: §e" + fmt(a.startPrice) + " " + cur());
        else {
            lore.add("§7Giá hiện tại: §e" + fmt(a.bid) + " " + cur());
            lore.add("§7Dẫn đầu: §f" + a.bidderName);
        }
        lore.add("§7Lượt trả giá: §f" + a.bids);
        if (a.buyNow > 0) lore.add("§7Mua ngay: §6" + fmt(a.buyNow) + " " + cur());
        lore.add("§7Người bán: §f" + a.sellerName);
        lore.add("§7Kết thúc sau: §f" + Util.left(a.ends));
        lore.add("§8ID #" + a.id);
        lore.add("");
        lore.add("§aClick để xem / trả giá");
        m.setLore(lore);
        i.setItemMeta(m);
        return i;
    }

    void auctions(Player p, int page) {
        List<Auction> list = s.auctions.values().stream().sorted(Comparator.comparingLong((Auction a) -> a.ends)).collect(Collectors.toList());
        int pages = Math.max(1, (list.size() + 44) / 45);
        page = Math.max(0, Math.min(page, pages - 1));
        TradeHolder h = new TradeHolder("auctions");
        h.page = page;
        Inventory inv = Bukkit.createInventory(h, 54, "§dAuction §8(" + (page + 1) + "/" + pages + ")");
        h.inv = inv;
        for (int i = 0; i < 45; i++) {
            int idx = page * 45 + i;
            if (idx >= list.size()) break;
            inv.setItem(i, auctionIcon(list.get(idx)));
            h.ids[i] = list.get(idx).id;
        }
        if (page > 0) inv.setItem(45, item(Material.ARROW, "§e« Trang trước"));
        inv.setItem(47, item(Material.WRITABLE_BOOK, "§aTạo phiên đấu giá", "§7Cầm vật phẩm trên tay và gõ:",
                "§f/trade auction start <khởi điểm> [mua ngay] [giờ]", "§7Trả giá tùy ý: §f/trade bid <id> <số tiền>"));
        inv.setItem(49, item(Material.BARRIER, "§cVề menu chính"));
        if (page < pages - 1) inv.setItem(53, item(Material.ARROW, "§eTrang sau »"));
        Util.fill(inv, Material.PURPLE_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    void auctionView(Player p, int id) {
        Auction a = s.auctions.get(id);
        if (a == null) { auctions(p, 0); return; }
        TradeHolder h = new TradeHolder("auction");
        h.ref = id;
        Inventory inv = Bukkit.createInventory(h, 27, "§dĐấu giá #" + id);
        h.inv = inv;
        inv.setItem(13, auctionIcon(a));
        inv.setItem(11, item(Material.LIME_CONCRETE, "§a§lTRẢ GIÁ TỐI THIỂU: §e" + fmt(t.minBid(a)) + " " + cur(),
                "§7Số dư: §e" + fmt(t.bal(p.getUniqueId())), "§7Tiền được giữ và hoàn lại nếu bị trả giá cao hơn.", "§7Giá khác: /trade bid " + id + " <số tiền>"));
        if (a.buyNow > 0) inv.setItem(15, item(Material.GOLD_BLOCK, "§6§lMUA NGAY: §e" + fmt(a.buyNow) + " " + cur(), "§7Kết thúc phiên ngay lập tức."));
        if (a.seller.equals(p.getUniqueId()) && a.bids == 0)
            inv.setItem(22, item(Material.RED_CONCRETE, "§c§lHỦY PHIÊN", "§7Chỉ hủy được khi chưa có người trả giá."));
        inv.setItem(18, item(Material.ARROW, "§eQuay lại"));
        Util.fill(inv, Material.PURPLE_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    // ================================================================== VÍ + THỐNG KÊ
    void wallet(Player p) {
        UUID u = p.getUniqueId();
        PStats st = s.st(u);
        TradeHolder h = new TradeHolder("wallet");
        Inventory inv = Bukkit.createInventory(h, 27, "§e§lMy Wallet");
        h.inv = inv;
        inv.setItem(11, item(Material.GOLD_INGOT, "§e§lSố dư: §f" + fmt(t.bal(u)) + " " + cur()));
        inv.setItem(13, item(Material.EMERALD, "§a§lThống kê của bạn",
                "§7Tiền kiếm từ bán hàng: §a+" + fmt(st.earned), "§7Tiền đã chi tiêu: §c-" + fmt(st.spent),
                "§7Số lần bán: §f" + st.sales, "§7Số lần mua: §f" + st.purchases));
        List<String> hist = s.history.get(u);
        List<String> lore = new ArrayList<>();
        if (hist == null || hist.isEmpty()) lore.add("§7Chưa có giao dịch.");
        else for (String line : hist.subList(Math.max(0, hist.size() - 8), hist.size())) lore.add(line);
        inv.setItem(15, item(Material.BOOK, "§6§lGiao dịch gần đây", lore));
        inv.setItem(22, item(Material.BARRIER, "§cVề menu chính"));
        Util.fill(inv, Material.YELLOW_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    String nameOf(UUID u) {
        String n = Bukkit.getOfflinePlayer(u).getName();
        return n == null ? "?" : n;
    }

    List<String> topPlayers(Map<UUID, Long> m) {
        List<String> o = new ArrayList<>();
        List<Map.Entry<UUID, Long>> es = m.entrySet().stream().filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<UUID, Long>comparingByValue().reversed()).limit(5).collect(Collectors.toList());
        int i = 1;
        for (Map.Entry<UUID, Long> e : es) o.add("§7#" + (i++) + " §f" + nameOf(e.getKey()) + " §8- §e" + fmt(e.getValue()));
        if (o.isEmpty()) o.add("§8(chưa có dữ liệu)");
        return o;
    }

    List<String> topItems(Map<String, Long> m, boolean money) {
        List<String> o = new ArrayList<>();
        List<Map.Entry<String, Long>> es = m.entrySet().stream().filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(5).collect(Collectors.toList());
        int i = 1;
        for (Map.Entry<String, Long> e : es)
            o.add("§7#" + (i++) + " §f" + e.getKey().toLowerCase().replace('_', ' ') + " §8- §e" + fmt(e.getValue()) + (money ? " " + cur() : ""));
        if (o.isEmpty()) o.add("§8(chưa có dữ liệu)");
        return o;
    }

    void stats(Player p) {
        TradeHolder h = new TradeHolder("stats");
        Inventory inv = Bukkit.createInventory(h, 27, "§b§lMarket Statistics");
        h.inv = inv;
        Map<UUID, Long> earned = s.stats.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().earned));
        Map<UUID, Long> spent = s.stats.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().spent));
        Map<UUID, Long> trades = s.stats.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> (long) (e.getValue().sales + e.getValue().purchases)));
        Map<String, Long> bought = s.itemStats.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue()[0]));
        Map<String, Long> volume = s.itemStats.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue()[1]));
        inv.setItem(10, item(Material.GOLD_BLOCK, "§6§lNgười chơi giàu nhất", topPlayers(s.balances)));
        inv.setItem(11, item(Material.EMERALD_BLOCK, "§a§lDoanh thu bán cao nhất", topPlayers(earned)));
        inv.setItem(12, item(Material.CHEST, "§e§lMua nhiều nhất (chi tiêu)", topPlayers(spent)));
        inv.setItem(14, item(Material.CLOCK, "§d§lGiao dịch nhiều nhất (số lần)", topPlayers(trades)));
        inv.setItem(15, item(Material.HOPPER, "§b§lVật phẩm được mua nhiều nhất", topItems(bought, false)));
        inv.setItem(16, item(Material.DIAMOND, "§c§lVật phẩm giá trị giao dịch cao nhất", topItems(volume, true)));
        inv.setItem(22, item(Material.BARRIER, "§cVề menu chính"));
        Util.fill(inv, Material.CYAN_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    // ================================================================== XÁC NHẬN MUA
    void confirm(Player p, boolean prem, int id) {
        ItemStack icon;
        List<String> info = new ArrayList<>();
        if (prem) {
            Premium pr = s.premium.get(id);
            if (pr == null) { pl.msg(p, "§cSản phẩm không còn tồn tại."); premium(p, 0, false); return; }
            icon = premiumIcon(pr, false);
        } else {
            Listing l = s.listings.get(id);
            if (l == null) { pl.msg(p, "§cVật phẩm đã được bán hoặc thu hồi."); market(p, 0, false); return; }
            if (l.seller.equals(p.getUniqueId())) { pl.msg(p, "§cĐây là tin của bạn, hãy dùng My Listings để thu hồi."); return; }
            icon = listingIcon(l, false);
            info = t.infoLines(l.item.getType());
        }
        TradeHolder h = new TradeHolder("confirm");
        h.prem = prem;
        h.ref = id;
        Inventory inv = Bukkit.createInventory(h, 27, "§aXác nhận mua");
        h.inv = inv;
        inv.setItem(13, icon);
        inv.setItem(11, item(Material.LIME_CONCRETE, "§a§l✔ XÁC NHẬN MUA", "§7Số dư: §e" + fmt(t.bal(p.getUniqueId())) + " " + cur()));
        inv.setItem(15, item(Material.RED_CONCRETE, "§c§l✘ HỦY"));
        if (!info.isEmpty()) inv.setItem(22, item(Material.PAPER, "§6§lBảng giá thị trường", info.subList(1, info.size())));
        Util.fill(inv, Material.BLACK_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    // ================================================================== SỰ KIỆN CLICK
    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof TradeHolder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != top) return;
        int slot = e.getRawSlot();
        if (slot < 0 || slot >= top.getSize()) return;
        Session se = pl.ses(p);

        switch (h.type) {
            case "main" -> {
                if (slot == 10) market(p, 0, false);
                else if (slot == 12) premium(p, 0, false);
                else if (slot == 14) auctions(p, 0);
                else if (slot == 16) mine(p);
                else if (slot == 20) wallet(p);
                else if (slot == 24) stats(p);
            }
            case "market" -> {
                if (slot < 45 && h.ids[slot] > 0) {
                    if (h.admin) {
                        if (e.isShiftClick()) t.adminRemoveListing(p, h.ids[slot]);
                        else pl.msg(p, "§7Shift+Click để gỡ tin (hoàn trả cho người bán).");
                    } else confirm(p, false, h.ids[slot]);
                }
                else if (slot == 45 && h.page > 0) market(p, h.page - 1, h.admin);
                else if (slot == 53) market(p, h.page + 1, h.admin);
                else if (slot == 47) { se.asc = !se.asc; market(p, 0, h.admin); }
                else if (slot == 49) main(p);
                else if (slot == 51) { se.text = ""; se.min = 0; se.max = Long.MAX_VALUE; market(p, 0, h.admin); }
            }
            case "premium" -> {
                if (slot < 36 && h.ids[slot] > 0) {
                    if (h.admin) pedit(p, h.ids[slot]); else confirm(p, true, h.ids[slot]);
                }
                else if (slot == 36) { se.cat = null; premium(p, 0, h.admin); }
                else if (slot >= 37 && slot < 37 + Category.values().length) { se.cat = Category.values()[slot - 37]; premium(p, 0, h.admin); }
                else if (slot == 44 && h.admin) {
                    ItemStack cur = e.getCursor();
                    if (cur == null || cur.getType().isAir()) { pl.msg(p, "§cHãy cầm vật phẩm trên con trỏ rồi click vào nút này."); return; }
                    Premium pr = new Premium();
                    pr.id = s.nextPremium++;
                    pr.item = cur.clone();
                    pr.price = pl.getConfig().getLong("premium-default-price", 1000);
                    s.premium.put(pr.id, pr);
                    s.log("ADMIN-ADD premium#" + pr.id + " by " + p.getName() + " " + Util.itemName(pr.item));
                    s.save();
                    pedit(p, pr.id);
                }
                else if (slot == 45 && h.page > 0) premium(p, h.page - 1, h.admin);
                else if (slot == 53) premium(p, h.page + 1, h.admin);
                else if (slot == 49) main(p);
            }
            case "pedit" -> {
                Premium pr = s.premium.get(h.ref);
                if (pr == null) { premium(p, 0, true); return; }
                boolean left = e.isLeftClick(), shift = e.isShiftClick();
                switch (slot) {
                    case 10 -> pr.price = Math.max(1, pr.price + (left ? 1 : -1) * (shift ? 10000L : 100L));
                    case 11 -> {
                        if (shift) pr.stock = -1;
                        else { if (pr.stock < 0) pr.stock = 0; pr.stock = Math.max(0, pr.stock + (left ? 10 : -10)); }
                    }
                    case 12 -> pr.cat = Category.values()[(pr.cat.ordinal() + 1) % Category.values().length];
                    case 13 -> pr.rarity = Rarity.values()[(pr.rarity.ordinal() + 1) % Rarity.values().length];
                    case 14 -> pr.limit = Math.max(0, pr.limit + (left ? 1 : -1));
                    case 15 -> pr.event = !pr.event;
                    case 16 -> { pr.discount = Math.max(0, Math.min(90, pr.discount + (left ? 5 : -5))); pr.discountUntil = 0; }
                    case 18 -> { premium(p, 0, true); return; }
                    case 22 -> {
                        if (shift) {
                            s.premium.remove(pr.id);
                            s.log("ADMIN-REMOVE premium#" + pr.id + " by " + p.getName());
                            s.save();
                            pl.msg(p, "§aĐã xóa sản phẩm #" + pr.id);
                            premium(p, 0, true);
                        } else pl.msg(p, "§cShift+Click để xác nhận xóa.");
                        return;
                    }
                    default -> { return; }
                }
                s.save();
                pedit(p, pr.id);
            }
            case "mine" -> {
                if (slot < 45 && h.ids[slot] > 0) t.withdraw(p, h.ids[slot]);
                else if (slot == 45) { t.afterDeliver(p); mine(p); }
                else if (slot == 49) main(p);
            }
            case "auctions" -> {
                if (slot < 45 && h.ids[slot] > 0) auctionView(p, h.ids[slot]);
                else if (slot == 45 && h.page > 0) auctions(p, h.page - 1);
                else if (slot == 53) auctions(p, h.page + 1);
                else if (slot == 49) main(p);
            }
            case "auction" -> {
                Auction a = s.auctions.get(h.ref);
                if (a == null) { pl.msg(p, "§cPhiên đấu giá không còn hoạt động."); auctions(p, 0); return; }
                if (slot == 11) t.bid(p, a.id, t.minBid(a));
                else if (slot == 15 && a.buyNow > 0) t.bid(p, a.id, a.buyNow);
                else if (slot == 22 && a.seller.equals(p.getUniqueId()) && a.bids == 0) t.cancelAuction(p, a.id, false);
                else if (slot == 18) auctions(p, 0);
            }
            case "confirm" -> {
                if (slot == 11) { if (h.prem) t.buyPremium(p, h.ref); else t.buyListing(p, h.ref); }
                else if (slot == 15) { if (h.prem) premium(p, 0, false); else market(p, 0, false); }
            }
            case "wallet", "stats" -> { if (slot == 22) main(p); }
            default -> { }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof TradeHolder) e.setCancelled(true);
    }
}
