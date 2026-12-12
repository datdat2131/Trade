package vn.astraxtrade;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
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

import static vn.astraxtrade.Util.DIV;
import static vn.astraxtrade.Util.fmt;
import static vn.astraxtrade.Util.item;

/**
 * Giao diện AstraxTrade.
 * Quy ước màu: §9 xanh Astrax (tiêu đề) • §6 vàng (tiền) • §e giá • §a hành động • §c cảnh báo • §7 nhãn • §f giá trị • §8 phụ.
 * Nút "Quay lại" luôn nằm ở giữa hàng dưới cùng của mọi menu.
 */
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
    final Earn earn;

    Gui(AstraxTrade pl) { this.pl = pl; this.s = pl.store; this.t = pl.trading; this.earn = pl.earn; }

    // ------------------------------------------------------------------ TIỆN ÍCH GIAO DIỆN
    String cur() { return t.cur(); }

    String avast(long n) { return t.money(Cur.AVAST, n); }

    String money(Cur c, long n) { return t.money(c, n); }

    static String title(String name) { return "§9§lASTRAX §8» §f" + name; }

    static String title(String name, int page, int pages) { return title(name) + " §8(" + page + "/" + pages + ")"; }

    Inventory make(TradeHolder h, int size, String title) {
        Inventory inv = Bukkit.createInventory(h, size, title);
        h.inv = inv;
        return inv;
    }

    /** Nút Quay lại ở giữa hàng dưới cùng. */
    void back(Inventory inv) { inv.setItem(inv.getSize() - 5, item(Material.ARROW, "§e« Quay lại", "§7Về menu trước")); }

    ItemStack prev(int page, int pages) { return item(Material.ARROW, "§e« Trang trước", "§7Trang " + page + "/" + pages); }

    ItemStack next(int page, int pages) { return item(Material.ARROW, "§eTrang sau »", "§7Trang " + page + "/" + pages); }

    /** Nút thường: tên màu + mô tả + dòng hành động. */
    ItemStack button(Material m, String name, String desc, String action) {
        return item(m, name, "§7" + desc, "", "§a▸ " + action);
    }

    // ================================================================== MENU CHÍNH
    void main(Player p) {
        TradeHolder h = new TradeHolder("main");
        Inventory inv = make(h, 45, title("Trade"));
        UUID u = p.getUniqueId();
        inv.setItem(4, item(Material.GOLD_INGOT, "§6§lSố dư của bạn", avast(t.bal(u)), money(Cur.PREMIUM, t.bal(u, Cur.PREMIUM)), DIV,
                "§7Phí giao dịch §f" + pl.getConfig().getDouble("fee-percent", 5) + "%"));
        inv.setItem(10, button(Material.EMERALD, "§a§lPlayer Market", "Mua bán vật phẩm giữa người chơi.", "Click để mở"));
        inv.setItem(12, button(Material.DIAMOND, "§b§lPremium Shop", "Vật phẩm cao cấp do Admin bán.", "Click để mở"));
        inv.setItem(14, button(Material.CLOCK, "§d§lAuction", "Đấu giá vật phẩm giá trị cao.", "Click để mở"));
        inv.setItem(16, button(Material.CHEST, "§e§lTin của tôi", "Quản lý vật phẩm đang bán.", "Click để mở"));
        boolean ready = earn.dailyReady(u);
        inv.setItem(19, item(Material.SUNFLOWER, "§a§l★ Kiếm Avast miễn phí",
                "§7Điểm danh, thưởng online,", "§7săn quái, mã quà tặng.", "",
                ready ? "§a§l✔ Có quà chưa nhận!" : "§a▸ Click để mở"));
        inv.setItem(21, item(Material.WRITABLE_BOOK, "§e§lNhiệm vụ hằng ngày", "§7Làm nhiệm vụ nhận Avast.", "",
                questsLeft(u) > 0 ? "§a▸ Còn " + questsLeft(u) + " nhiệm vụ chưa xong" : "§a✔ Đã xong hết hôm nay"));
        inv.setItem(23, button(Material.GOLD_BLOCK, "§6§lVí", "Avast, Avast Premium, lịch sử.", "Click để mở"));
        inv.setItem(25, button(Material.BOOK, "§3§lThống kê", "Bảng xếp hạng thị trường.", "Click để mở"));
        inv.setItem(40, item(Material.NETHER_STAR, "§8AstraxBoxMine • Economy System"));
        Util.border(inv, Material.BLUE_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    int questsLeft(UUID u) {
        if (!pl.earn.questsOn()) return 0;
        return (int) pl.earn.data(u).quests.stream().filter(q -> !q.claimed).count();
    }

    // ================================================================== PLAYER MARKET
    boolean matches(Listing l, Session se) {
        if (se.curFilter != null && l.cur != se.curFilter) return false;
        if (l.price < se.min || l.price > se.max) return false;
        if (se.text.isEmpty()) return true;
        String mat = Util.pretty(l.item.getType());
        ItemMeta m = l.item.getItemMeta();
        String dn = (m != null && m.hasDisplayName()) ? ChatColor.stripColor(m.getDisplayName()).toLowerCase() : "";
        return mat.contains(se.text) || dn.contains(se.text);
    }

    /** mode: 0 = người mua, 1 = chủ tin, 2 = Admin. */
    ItemStack listingIcon(Listing l, int mode) {
        ItemStack i = l.item.clone();
        ItemMeta m = i.getItemMeta();
        List<String> lore = Util.loreOf(i);
        lore.add("");
        lore.add(DIV);
        lore.add("§7Giá bán  " + money(l.cur, l.price));
        if (l.item.getAmount() > 1) lore.add("§7Đơn giá  §f" + fmt(Util.unit(l.item, l.price)) + " §7/ cái");
        lore.add("§7Người bán  §f" + l.sellerName);
        lore.add("§7Còn lại  §f" + Util.left(l.expires));
        lore.add(DIV);
        if (mode == 0) lore.add("§a▸ Click để mua");
        else if (mode == 1) { lore.add("§c▸ Click để thu hồi"); lore.add("§8Đổi giá: /trade setprice " + l.id + " <giá>"); }
        else lore.add("§c▸ Shift+Click để gỡ tin");
        lore.add("§8#" + l.id);
        m.setLore(lore);
        i.setItemMeta(m);
        return i;
    }

    void market(Player p, int page, boolean admin) {
        Session se = pl.ses(p);
        List<Listing> list = s.listings.values().stream().filter(l -> matches(l, se))
                .sorted(Comparator.comparingInt((Listing l) -> l.cur.ordinal()).thenComparingLong(l -> l.price).thenComparingInt(l -> l.id))
                .collect(Collectors.toList());
        if (!se.asc) Collections.reverse(list);
        int pages = Math.max(1, (list.size() + 44) / 45);
        page = Math.max(0, Math.min(page, pages - 1));
        TradeHolder h = new TradeHolder("market");
        h.page = page;
        h.admin = admin;
        Inventory inv = make(h, 54, (admin ? "§c[Admin] " : "") + title("Player Market", page + 1, pages));
        for (int i = 0; i < 45; i++) {
            int idx = page * 45 + i;
            if (idx >= list.size()) break;
            Listing l = list.get(idx);
            inv.setItem(i, listingIcon(l, admin ? 2 : 0));
            h.ids[i] = l.id;
        }
        if (page > 0) inv.setItem(45, prev(page, pages));
        inv.setItem(46, item(Material.PRISMARINE_SHARD, "§bLoại tiền",
                "§7Đang xem  §f" + (se.curFilter == null ? "Tất cả" : t.cname(se.curFilter)), "", "§a▸ Click để đổi"));
        inv.setItem(47, item(Material.HOPPER, "§6Sắp xếp giá", "§7Hiện tại: §f" + (se.asc ? "Thấp → Cao" : "Cao → Thấp"), "", "§a▸ Click để đổi"));
        inv.setItem(48, item(Material.KNOWLEDGE_BOOK, "§eHướng dẫn", "§7Bán đồ: cầm vật phẩm rồi gõ", "§f/trade sell <giá>", "§7Xem giá thị trường: §f/trade info"));
        back(inv);
        inv.setItem(50, item(Material.CHEST, "§eTin của tôi", "§7Quản lý vật phẩm bạn đang bán.", "", "§a▸ Click để mở"));
        boolean filtered = !se.text.isEmpty() || se.min > 0 || se.max != Long.MAX_VALUE || se.curFilter != null;
        inv.setItem(51, item(Material.COMPASS, "§bTìm kiếm & lọc",
                "§7Tên  §f" + (se.text.isEmpty() ? "—" : se.text),
                "§7Giá  §f" + fmt(se.min) + " – " + (se.max == Long.MAX_VALUE ? "∞" : fmt(se.max)), DIV,
                "§8/trade search <tên>", "§8/trade price <min> <max>",
                filtered ? "§a▸ Click để xóa bộ lọc" : "§8(chưa lọc)"));
        if (page < pages - 1) inv.setItem(53, next(page + 1, pages));
        Util.bar(inv, 45, 54, Material.GRAY_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    void mine(Player p) {
        UUID u = p.getUniqueId();
        List<Listing> mine = s.listings.values().stream().filter(l -> l.seller.equals(u)).collect(Collectors.toList());
        TradeHolder h = new TradeHolder("mine");
        Inventory inv = make(h, 54, title("Tin của tôi", mine.size(), Math.max(1, pl.getConfig().getInt("max-listings", 10))));
        for (int i = 0; i < 45 && i < mine.size(); i++) {
            inv.setItem(i, listingIcon(mine.get(i), 1));
            h.ids[i] = mine.get(i).id;
        }
        List<ItemStack> r = s.pending.get(u);
        int n = r == null ? 0 : r.size();
        inv.setItem(46, item(Material.ENDER_CHEST, "§dVật phẩm chờ nhận §f(" + n + ")",
                "§7Đồ hoàn trả / đồ mua khi đầy túi.", "", n > 0 ? "§a▸ Click để nhận" : "§8Không có gì đang chờ"));
        back(inv);
        Util.bar(inv, 45, 54, Material.GRAY_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    // ================================================================== PREMIUM
    ItemStack premiumIcon(Premium pr, boolean admin) {
        ItemStack i = pr.item.clone();
        ItemMeta m = i.getItemMeta();
        List<String> lore = Util.loreOf(i);
        lore.add("");
        lore.add(DIV);
        lore.add(pr.rarity.color + "◆ " + pr.rarity.label + " §8• §7" + pr.cat.label);
        if (t.discActive(pr))
            lore.add("§7Giá  §8§m" + fmt(pr.price) + "§r  " + money(pr.cur, t.eff(pr)) + " §c-" + pr.discount + "%");
        else lore.add("§7Giá  " + money(pr.cur, pr.price));
        lore.add("§7Tồn kho  " + (pr.stock < 0 ? "§fKhông giới hạn" : pr.stock == 0 ? "§cHết hàng" : "§f" + pr.stock));
        if (pr.limit > 0) lore.add("§7Giới hạn  §f" + pr.limit + " §7/ người");
        if (pr.event) lore.add("§dChỉ bán trong sự kiện" + (s.event ? " §a(đang diễn ra)" : " §c(đang tắt)"));
        if (pr.start > System.currentTimeMillis()) lore.add("§7Mở bán sau  §f" + Util.left(pr.start));
        lore.add(DIV);
        lore.add(admin ? "§e▸ Click để chỉnh sửa" : "§a▸ Click để mua");
        if (admin) lore.add("§8#" + pr.id);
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
        Inventory inv = make(h, 54, (admin ? "§c[Admin] " : "") + title("Premium Shop", page + 1, pages));
        for (int i = 0; i < 36; i++) {
            int idx = page * 36 + i;
            if (idx >= list.size()) break;
            Premium pr = list.get(idx);
            inv.setItem(i, premiumIcon(pr, admin));
            h.ids[i] = pr.id;
        }
        inv.setItem(36, item(Material.CHEST, (se.cat == null ? "§a§l▸ " : "§f") + "Tất cả", "§7Mọi danh mục"));
        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++)
            inv.setItem(37 + i, item(cats[i].icon, (se.cat == cats[i] ? "§a§l▸ " : "§f") + cats[i].label, "§7" + cats[i].desc));
        Util.bar(inv, 36, 45, Material.BLACK_STAINED_GLASS_PANE);
        if (admin) inv.setItem(44, item(Material.LIME_DYE, "§a§l+ Thêm sản phẩm",
                "§7Cầm vật phẩm trên con trỏ chuột", "§7rồi click vào đây.", "§8(vật phẩm không bị mất)"));
        if (page > 0) inv.setItem(45, prev(page, pages));
        inv.setItem(47, item(Material.GOLD_INGOT, "§6Số dư", "§f" + fmt(t.bal(p.getUniqueId())) + " §6" + cur()));
        back(inv);
        if (page < pages - 1) inv.setItem(53, next(page + 1, pages));
        Util.bar(inv, 45, 54, Material.GRAY_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    /** Giao diện chỉnh sửa sản phẩm Premium (Admin). */
    void pedit(Player p, int id) {
        Premium pr = s.premium.get(id);
        if (pr == null) { premium(p, 0, true); return; }
        TradeHolder h = new TradeHolder("pedit");
        h.ref = id;
        Inventory inv = make(h, 27, "§c[Admin] §fSản phẩm #" + id);
        inv.setItem(4, premiumIcon(pr, true));
        inv.setItem(10, item(Material.GOLD_INGOT, "§6Giá  §f" + fmt(pr.price),
                "§7Trái §a+100 §8• §7Phải §c-100", "§7Shift+Trái §a+10,000 §8• §7Shift+Phải §c-10,000"));
        inv.setItem(11, item(Material.BARREL, "§6Tồn kho  §f" + (pr.stock < 0 ? "Vô hạn" : String.valueOf(pr.stock)),
                "§7Trái §a+10 §8• §7Phải §c-10", "§7Shift+Click: đặt vô hạn"));
        inv.setItem(12, item(pr.cat.icon, "§6Danh mục  §f" + pr.cat.label, "§a▸ Click để đổi"));
        inv.setItem(13, item(Material.AMETHYST_SHARD, "§6Độ hiếm  " + pr.rarity.color + pr.rarity.label, "§a▸ Click để đổi"));
        inv.setItem(14, item(Material.PAPER, "§6Giới hạn mua  §f" + (pr.limit == 0 ? "Không" : pr.limit + " / người"),
                "§7Trái §a+1 §8• §7Phải §c-1"));
        inv.setItem(15, item(pr.event ? Material.FIREWORK_ROCKET : Material.GUNPOWDER, "§6Chỉ bán khi có sự kiện  " + (pr.event ? "§aBật" : "§cTắt"),
                "§a▸ Click để đổi", "§8Bật sự kiện: /tradeadmin event on"));
        inv.setItem(16, item(Material.EMERALD, "§6Giảm giá  §f" + pr.discount + "%",
                "§7Trái §a+5% §8• §7Phải §c-5%", "§8Hẹn giờ: /tradeadmin edit"));
        inv.setItem(17, item(Material.PRISMARINE_SHARD, "§6Loại tiền  " + pr.cur.num + t.cname(pr.cur), "§a▸ Click để đổi Avast / Avast Premium"));
        back(inv);
        inv.setItem(26, item(Material.RED_CONCRETE, "§c§lXóa sản phẩm", "§7Shift+Click để xác nhận xóa."));
        Util.fill(inv, Material.BLACK_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    // ================================================================== ĐẤU GIÁ
    ItemStack auctionIcon(Auction a) {
        ItemStack i = a.item.clone();
        ItemMeta m = i.getItemMeta();
        List<String> lore = Util.loreOf(i);
        lore.add("");
        lore.add(DIV);
        if (a.bidder == null) lore.add("§7Khởi điểm  " + money(a.cur, a.startPrice));
        else {
            lore.add("§7Giá hiện tại  " + money(a.cur, a.bid));
            lore.add("§7Dẫn đầu  §f" + a.bidderName);
        }
        lore.add("§7Lượt trả giá  §f" + a.bids);
        if (a.buyNow > 0) lore.add("§7Mua ngay  " + money(a.cur, a.buyNow));
        lore.add("§7Người bán  §f" + a.sellerName);
        lore.add("§7Kết thúc sau  §f" + Util.left(a.ends));
        lore.add(DIV);
        lore.add("§a▸ Click để xem & trả giá");
        lore.add("§8#" + a.id);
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
        Inventory inv = make(h, 54, title("Auction", page + 1, pages));
        for (int i = 0; i < 45; i++) {
            int idx = page * 45 + i;
            if (idx >= list.size()) break;
            inv.setItem(i, auctionIcon(list.get(idx)));
            h.ids[i] = list.get(idx).id;
        }
        if (page > 0) inv.setItem(45, prev(page, pages));
        inv.setItem(47, item(Material.WRITABLE_BOOK, "§aTạo phiên đấu giá", "§7Cầm vật phẩm rồi gõ:",
                "§f/trade auction start <khởi điểm> [mua ngay] [giờ]", DIV, "§7Trả giá tùy ý: §f/trade bid <id> <số tiền>"));
        back(inv);
        if (page < pages - 1) inv.setItem(53, next(page + 1, pages));
        Util.bar(inv, 45, 54, Material.GRAY_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    void auctionView(Player p, int id) {
        Auction a = s.auctions.get(id);
        if (a == null) { auctions(p, 0); return; }
        TradeHolder h = new TradeHolder("auction");
        h.ref = id;
        Inventory inv = make(h, 27, title("Đấu giá #" + id));
        inv.setItem(13, auctionIcon(a));
        inv.setItem(11, item(Material.LIME_CONCRETE, "§a§lTRẢ GIÁ TỐI THIỂU", "§7Mức giá  " + money(a.cur, t.minBid(a)),
                "§7Số dư  " + money(a.cur, t.bal(p.getUniqueId(), a.cur)), DIV, "§7Tiền được giữ, hoàn lại nếu bị vượt giá.",
                "§8Giá khác: /trade bid " + id + " <số tiền>", "", "§a▸ Click để trả giá"));
        if (a.buyNow > 0) inv.setItem(15, item(Material.GOLD_BLOCK, "§6§lMUA NGAY", "§7Mức giá  " + money(a.cur, a.buyNow),
                "§7Kết thúc phiên ngay lập tức.", "", "§a▸ Click để mua"));
        if (a.seller.equals(p.getUniqueId()) && a.bids == 0)
            inv.setItem(26, item(Material.RED_CONCRETE, "§c§lHủy phiên", "§7Chỉ hủy được khi chưa có ai trả giá.", "", "§c▸ Click để hủy"));
        back(inv);
        Util.border(inv, Material.PURPLE_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    // ================================================================== KIẾM AVAST MIỄN PHÍ
    void earn(Player p) {
        UUID u = p.getUniqueId();
        EarnData d = earn.data(u);
        TradeHolder h = new TradeHolder("earn");
        Inventory inv = make(h, 45, title("Kiếm Avast"));
        inv.setItem(4, item(Material.SUNFLOWER, "§a§l★ Kiếm Avast miễn phí", "§7Nhận Avast mỗi ngày", "§7mà không cần bán đồ.", DIV,
                "§7Số dư  §f" + fmt(t.bal(u)) + " §6" + cur()));

        // --- điểm danh
        int streak = earn.streakNow(d);
        boolean ready = earn.dailyReady(u);
        List<String> dl = new ArrayList<>();
        if (!earn.on("daily")) dl.add("§cĐang tắt.");
        else {
            dl.add("§7Điểm danh mỗi ngày, chuỗi càng dài");
            dl.add("§7thưởng càng lớn.");
            dl.add(DIV);
            dl.add("§7Chuỗi hiện tại  §f" + streak + " ngày");
            dl.add("§7Nhận hôm nay  " + avast(earn.dailyReward(ready ? streak + 1 : streak)));
            if (!ready) dl.add("§7Ngày mai  " + avast(earn.dailyReward(streak + 1)));
            dl.add(DIV);
            dl.add(ready ? "§a▸ Click để nhận" : "§a✔ Đã nhận hôm nay §8- quay lại ngày mai");
        }
        inv.setItem(20, item(ready ? Material.CHEST_MINECART : Material.MINECART, "§e§lĐiểm danh hằng ngày", dl));

        // --- thưởng online
        long need = earn.cfg("earn.playtime.minutes", 30), reward = earn.cfg("earn.playtime.reward", 50), limit = earn.cfg("earn.playtime.daily-limit", 8);
        List<String> pl2 = new ArrayList<>();
        if (!earn.on("playtime")) pl2.add("§cĐang tắt.");
        else {
            pl2.add("§7Online §f" + need + " phút §7nhận " + avast(reward));
            if (pl.getConfig().getBoolean("earn.playtime.require-movement", true)) pl2.add("§8Phải di chuyển, treo máy không tính.");
            pl2.add(DIV);
            pl2.add("§7Tiến độ  " + Util.progress(d.playMin, need) + " §f" + d.playMin + "/" + need + " phút");
            pl2.add("§7Hôm nay  §f" + d.playRewards + "/" + limit + " §7lần");
            pl2.add(DIV);
            pl2.add(d.playRewards >= limit ? "§c✘ Đã đạt giới hạn hôm nay" : "§a▸ Tự động cộng khi đủ thời gian");
        }
        inv.setItem(22, item(Material.CLOCK, "§b§lThưởng online", pl2));

        // --- săn quái
        long cap = earn.cfg("earn.mobs.daily-cap", 500);
        List<String> ml = new ArrayList<>();
        if (!earn.on("mobs")) ml.add("§cĐang tắt.");
        else {
            ml.add("§7Hạ quái để nhận Avast.");
            ml.add(DIV);
            org.bukkit.configuration.ConfigurationSection sec = pl.getConfig().getConfigurationSection("earn.mobs.rewards");
            if (sec != null) {
                List<String> keys = new ArrayList<>(sec.getKeys(false));
                keys.sort(Comparator.comparingLong((String k) -> sec.getLong(k)).reversed());
                for (int i = 0; i < Math.min(6, keys.size()); i++)
                    ml.add("§7" + keys.get(i).toLowerCase().replace('_', ' ') + " §8» §e" + fmt(sec.getLong(keys.get(i))));
                if (keys.size() > 6) ml.add("§8…và " + (keys.size() - 6) + " loại khác");
            }
            ml.add(DIV);
            ml.add("§7Hôm nay  " + Util.progress(d.mobEarned, cap) + " §f" + fmt(d.mobEarned) + "/" + fmt(cap));
            ml.add(d.mobEarned >= cap ? "§c✘ Đã đạt giới hạn hôm nay" : "§a▸ Tự động cộng khi hạ quái");
        }
        inv.setItem(24, item(Material.DIAMOND_SWORD, "§c§lSăn quái", ml));

        int qd = pl.earn.questsOn() ? (int) d.quests.stream().filter(q -> q.claimed).count() : 0;
        inv.setItem(29, item(Material.WRITABLE_BOOK, "§e§lNhiệm vụ hằng ngày", "§7Hoàn thành " + qd + "/" + d.quests.size(),
                Util.progress(qd, Math.max(1, d.quests.size())), "", "§a▸ Click để xem"));
        inv.setItem(33, item(Material.NAME_TAG, "§d§lMã quà tặng", "§7Có mã từ sự kiện / Admin?", "§7Gõ §f/trade code <mã>", "§7để nhận Avast ngay."));
        back(inv);
        Util.border(inv, Material.LIME_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    // ================================================================== VÍ + THỐNG KÊ
    void wallet(Player p) {
        UUID u = p.getUniqueId();
        PStats st = s.st(u);
        TradeHolder h = new TradeHolder("wallet");
        Inventory inv = make(h, 36, title("Ví"));
        inv.setItem(10, item(Material.GOLD_INGOT, "§6§l" + t.cname(Cur.AVAST), avast(t.bal(u)), DIV,
                "§7Tiền thường, kiếm được trong game.", "§8Chuyển: /trade pay <tên> <số>"));
        inv.setItem(12, item(Material.AMETHYST_SHARD, "§d§l" + t.cname(Cur.PREMIUM), money(Cur.PREMIUM, t.bal(u, Cur.PREMIUM)), DIV,
                "§7Tiền hiếm, chỉ có khi mua.", "§7Dùng được như Avast: bán, đấu giá,", "§7mua Premium Shop, chuyển cho bạn bè.",
                "§8Chuyển: /trade pay <tên> <số> ap", "§8" + pl.getConfig().getString("premium-buy-info", "Liên hệ Admin để mua.")));
        inv.setItem(14, item(Material.EMERALD, "§a§lThu & chi",
                "§7Kiếm từ bán hàng  §a+" + fmt(st.earned) + " §6Avast", "§7Đã chi tiêu  §c-" + fmt(st.spent) + " §6Avast",
                "§7Kiếm (Premium)  §a+" + fmt(st.pEarned), "§7Chi (Premium)  §c-" + fmt(st.pSpent), DIV,
                "§7Đã bán  §f" + st.sales + " §7lần", "§7Đã mua  §f" + st.purchases + " §7lần"));
        List<String> hist = s.history.get(u);
        List<String> lore = new ArrayList<>();
        if (hist == null || hist.isEmpty()) lore.add("§8Chưa có giao dịch.");
        else for (String line : hist.subList(Math.max(0, hist.size() - 8), hist.size())) lore.add(line);
        inv.setItem(16, item(Material.WRITTEN_BOOK, "§e§lGiao dịch gần đây", lore));
        back(inv);
        Util.border(inv, Material.YELLOW_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    // ================================================================== NHIỆM VỤ HẰNG NGÀY
    ItemStack questIcon(Quest q) {
        Material m;
        switch (q.type) {
            case "KILL_MOBS": m = Material.DIAMOND_SWORD; break;
            case "MINE_ORES": m = Material.DIAMOND_PICKAXE; break;
            case "PLAY_MINUTES": m = Material.CLOCK; break;
            case "MARKET_SELL": m = Material.EMERALD; break;
            default: m = Material.CHEST; break;
        }
        return item(m, (q.claimed ? "§a§l✔ " : "§e§l") + Earn.questLabel(q),
                "§7Tiến độ  " + Util.progress(q.progress, q.amount) + " §f" + fmt(q.progress) + "/" + fmt(q.amount),
                "§7Thưởng  " + avast(q.reward), DIV,
                q.claimed ? "§a✔ Đã hoàn thành" : "§8Tự động nhận thưởng khi xong");
    }

    void quests(Player p) {
        UUID u = p.getUniqueId();
        EarnData d = earn.data(u);
        TradeHolder h = new TradeHolder("quests");
        Inventory inv = make(h, 45, title("Nhiệm vụ"));
        int total = d.quests.size();
        int done = (int) d.quests.stream().filter(q -> q.claimed).count();
        long mins = java.time.Duration.between(java.time.LocalDateTime.now(), java.time.LocalDate.now().plusDays(1).atStartOfDay()).toMinutes();
        inv.setItem(4, item(Material.WRITABLE_BOOK, "§e§lNhiệm vụ hằng ngày", "§7Hoàn thành §f" + done + "/" + total,
                Util.progress(done, Math.max(1, total)), DIV, "§7Làm mới sau §f" + (mins / 60) + "h " + (mins % 60) + "m"));
        if (!pl.earn.questsOn() || total == 0) {
            inv.setItem(22, item(Material.GRAY_DYE, "§7Hôm nay chưa có nhiệm vụ", "§8Quay lại vào ngày mai."));
        } else {
            int[][] pos = {{}, {22}, {21, 23}, {20, 22, 24}, {19, 21, 23, 25}};
            int[] slots = pos[Math.min(total, 4)];
            for (int i = 0; i < Math.min(total, slots.length); i++) inv.setItem(slots[i], questIcon(d.quests.get(i)));
            long bonus = earn.cfg("quests.completion-bonus", 100);
            inv.setItem(31, item(d.questBonus ? Material.GOLD_BLOCK : Material.CHEST, "§6§lThưởng hoàn thành tất cả",
                    "§7Xong mọi nhiệm vụ hôm nay", "§7nhận thêm " + avast(bonus), DIV,
                    d.questBonus ? "§a✔ Đã nhận" : "§8Tự động nhận khi xong hết"));
        }
        back(inv);
        Util.border(inv, Material.ORANGE_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    String nameOf(UUID u) {
        String n = Bukkit.getOfflinePlayer(u).getName();
        return n == null ? "?" : n;
    }

    static final String[] RANK = {"§6", "§f", "§c", "§7", "§7"};

    List<String> topPlayers(Map<UUID, Long> m) {
        List<String> o = new ArrayList<>();
        List<Map.Entry<UUID, Long>> es = m.entrySet().stream().filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<UUID, Long>comparingByValue().reversed()).limit(5).collect(Collectors.toList());
        int i = 0;
        for (Map.Entry<UUID, Long> e : es) { o.add(RANK[i] + "#" + (i + 1) + " §f" + nameOf(e.getKey()) + " §8» §e" + fmt(e.getValue())); i++; }
        if (o.isEmpty()) o.add("§8(chưa có dữ liệu)");
        return o;
    }

    List<String> topItems(Map<String, Long> m, boolean money) {
        List<String> o = new ArrayList<>();
        List<Map.Entry<String, Long>> es = m.entrySet().stream().filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(5).collect(Collectors.toList());
        int i = 0;
        for (Map.Entry<String, Long> e : es) {
            o.add(RANK[i] + "#" + (i + 1) + " §f" + e.getKey().toLowerCase().replace('_', ' ') + " §8» §e" + fmt(e.getValue()) + (money ? " §6" + cur() : ""));
            i++;
        }
        if (o.isEmpty()) o.add("§8(chưa có dữ liệu)");
        return o;
    }

    ItemStack top(Material m, String name, String sub, List<String> lines) {
        List<String> l = new ArrayList<>();
        l.add("§7" + sub);
        l.add(DIV);
        l.addAll(lines);
        return item(m, name, l);
    }

    void stats(Player p) {
        TradeHolder h = new TradeHolder("stats");
        Inventory inv = make(h, 36, title("Thống kê"));
        Map<UUID, Long> earned = s.stats.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().earned));
        Map<UUID, Long> spent = s.stats.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().spent));
        Map<UUID, Long> trades = s.stats.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> (long) (e.getValue().sales + e.getValue().purchases)));
        Map<String, Long> bought = s.itemStats.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue()[0]));
        Map<String, Long> volume = s.itemStats.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue()[1]));
        inv.setItem(10, top(Material.GOLD_BLOCK, "§6§lGiàu nhất", "Số dư Avast cao nhất", topPlayers(s.balances)));
        inv.setItem(11, top(Material.EMERALD_BLOCK, "§a§lDoanh thu cao nhất", "Tổng tiền kiếm từ bán hàng", topPlayers(earned)));
        inv.setItem(12, top(Material.CHEST, "§e§lChi tiêu nhiều nhất", "Tổng tiền đã mua sắm", topPlayers(spent)));
        inv.setItem(13, top(Material.AMETHYST_SHARD, "§d§lAvast Premium nhiều nhất", "Số dư Avast Premium cao nhất", topPlayers(s.pbalances)));
        inv.setItem(14, top(Material.CLOCK, "§d§lGiao dịch nhiều nhất", "Tổng số lần mua + bán", topPlayers(trades)));
        inv.setItem(15, top(Material.HOPPER, "§b§lĐược mua nhiều nhất", "Số lượng vật phẩm đã bán ra", topItems(bought, false)));
        inv.setItem(16, top(Material.DIAMOND, "§c§lGiá trị giao dịch cao nhất", "Tổng giá trị theo vật phẩm", topItems(volume, true)));
        back(inv);
        Util.border(inv, Material.CYAN_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    // ================================================================== XÁC NHẬN MUA
    void confirm(Player p, boolean prem, int id) {
        ItemStack icon;
        long price;
        Cur cu;
        List<String> info = new ArrayList<>();
        if (prem) {
            Premium pr = s.premium.get(id);
            if (pr == null) { pl.msg(p, "§cSản phẩm không còn tồn tại."); premium(p, 0, false); return; }
            icon = premiumIcon(pr, false);
            price = t.eff(pr);
            cu = pr.cur;
        } else {
            Listing l = s.listings.get(id);
            if (l == null) { pl.msg(p, "§cVật phẩm đã được bán hoặc thu hồi."); market(p, 0, false); return; }
            if (l.seller.equals(p.getUniqueId())) { pl.msg(p, "§cĐây là tin của bạn, hãy dùng Tin của tôi để thu hồi."); return; }
            icon = listingIcon(l, 0);
            price = l.price;
            cu = l.cur;
            info = t.infoLines(l.item.getType());
        }
        long bal = t.bal(p.getUniqueId(), cu);
        TradeHolder h = new TradeHolder("confirm");
        h.prem = prem;
        h.ref = id;
        Inventory inv = make(h, 27, title("Xác nhận mua"));
        inv.setItem(13, icon);
        List<String> cl = new ArrayList<>();
        cl.add("§7Giá  " + money(cu, price));
        cl.add("§7Số dư  " + money(cu, bal));
        cl.add(bal >= price ? "§7Còn lại  §f" + fmt(bal - price) : "§c✘ Không đủ " + t.cname(cu) + " (thiếu " + fmt(price - bal) + ")");
        cl.add("");
        cl.add("§a▸ Click để xác nhận");
        inv.setItem(11, item(Material.LIME_CONCRETE, "§a§l✔ XÁC NHẬN", cl));
        inv.setItem(15, item(Material.RED_CONCRETE, "§c§l✘ HỦY", "§7Quay lại danh sách."));
        if (info.size() > 1) inv.setItem(22, item(Material.PAPER, "§6§lBảng giá thị trường", info.subList(1, info.size())));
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
        boolean isBack = slot == top.getSize() - 5;

        switch (h.type) {
            case "main" -> {
                if (slot == 10) market(p, 0, false);
                else if (slot == 12) premium(p, 0, false);
                else if (slot == 14) auctions(p, 0);
                else if (slot == 16) mine(p);
                else if (slot == 19) earn(p);
                else if (slot == 21) quests(p);
                else if (slot == 23) wallet(p);
                else if (slot == 25) stats(p);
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
                else if (slot == 46) { se.curFilter = se.curFilter == null ? Cur.AVAST : se.curFilter == Cur.AVAST ? Cur.PREMIUM : null; market(p, 0, h.admin); }
                else if (slot == 47) { se.asc = !se.asc; market(p, 0, h.admin); }
                else if (slot == 50) mine(p);
                else if (slot == 51) { se.text = ""; se.min = 0; se.max = Long.MAX_VALUE; se.curFilter = null; market(p, 0, h.admin); }
                else if (isBack) main(p);
            }
            case "premium" -> {
                if (slot < 36 && h.ids[slot] > 0) {
                    if (h.admin) pedit(p, h.ids[slot]); else confirm(p, true, h.ids[slot]);
                }
                else if (slot == 36) { se.cat = null; premium(p, 0, h.admin); }
                else if (slot >= 37 && slot < 37 + Category.values().length) { se.cat = Category.values()[slot - 37]; premium(p, 0, h.admin); }
                else if (slot == 44 && h.admin) {
                    ItemStack held = e.getCursor();
                    if (held == null || held.getType().isAir()) { pl.msg(p, "§cHãy cầm vật phẩm trên con trỏ rồi click vào nút này."); return; }
                    Premium pr = new Premium();
                    pr.id = s.nextPremium++;
                    pr.item = held.clone();
                    pr.price = pl.getConfig().getLong("premium-default-price", 1000);
                    s.premium.put(pr.id, pr);
                    s.log("ADMIN-ADD premium#" + pr.id + " by " + p.getName() + " " + Util.itemName(pr.item));
                    s.save();
                    pedit(p, pr.id);
                }
                else if (slot == 45 && h.page > 0) premium(p, h.page - 1, h.admin);
                else if (slot == 53) premium(p, h.page + 1, h.admin);
                else if (isBack) main(p);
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
                    case 17 -> pr.cur = pr.cur == Cur.AVAST ? Cur.PREMIUM : Cur.AVAST;
                    case 16 -> { pr.discount = Math.max(0, Math.min(90, pr.discount + (left ? 5 : -5))); pr.discountUntil = 0; }
                    case 22 -> { s.save(); premium(p, 0, true); return; }
                    case 26 -> {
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
                else if (slot == 46) { t.afterDeliver(p); mine(p); }
                else if (isBack) main(p);
            }
            case "auctions" -> {
                if (slot < 45 && h.ids[slot] > 0) auctionView(p, h.ids[slot]);
                else if (slot == 45 && h.page > 0) auctions(p, h.page - 1);
                else if (slot == 53) auctions(p, h.page + 1);
                else if (isBack) main(p);
            }
            case "auction" -> {
                Auction a = s.auctions.get(h.ref);
                if (a == null) { pl.msg(p, "§cPhiên đấu giá không còn hoạt động."); auctions(p, 0); return; }
                if (slot == 11) t.bid(p, a.id, t.minBid(a));
                else if (slot == 15 && a.buyNow > 0) t.bid(p, a.id, a.buyNow);
                else if (slot == 26 && a.seller.equals(p.getUniqueId()) && a.bids == 0) t.cancelAuction(p, a.id, false);
                else if (isBack) auctions(p, 0);
            }
            case "earn" -> {
                if (slot == 20) { earn.claimDaily(p); earn(p); }
                else if (slot == 29) quests(p);
                else if (isBack) main(p);
            }
            case "wallet", "quests" -> { if (isBack) main(p); }
            case "stats" -> { if (isBack) main(p); }
            case "confirm" -> {
                if (slot == 11) { if (h.prem) t.buyPremium(p, h.ref); else t.buyListing(p, h.ref); }
                else if (slot == 15) { if (h.prem) premium(p, 0, false); else market(p, 0, false); }
            }
            default -> { }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof TradeHolder) e.setCancelled(true);
    }
}
