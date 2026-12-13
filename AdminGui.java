package vn.astraxtrade;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import static vn.astraxtrade.Util.DIV;
import static vn.astraxtrade.Util.fmt;
import static vn.astraxtrade.Util.item;

/** Bảng điều khiển Admin: Panel, chỉnh nhiệm vụ, hệ số nhân Avast. */
final class AdminGui implements Listener {
    final AstraxTrade pl;
    final Store s;
    final Earn earn;

    static final long[] HOURS = {0, 1, 3, 6, 12, 24, 72};

    AdminGui(AstraxTrade pl) { this.pl = pl; this.s = pl.store; this.earn = pl.earn; }

    String cur() { return pl.trading.cur(); }

    String avast(long n) { return pl.trading.money(Cur.AVAST, n); }

    // ================================================================== PANEL
    void panel(Player p) {
        Gui.TradeHolder h = new Gui.TradeHolder("panel");
        Inventory inv = pl.gui.make(h, 36, "§c§lADMIN §8» §fBảng điều khiển");
        inv.setItem(10, item(Material.DIAMOND, "§b§lPremium Shop", "§7Thêm, sửa, xóa sản phẩm.", "", "§a▸ Click để mở"));
        inv.setItem(12, item(Material.EMERALD, "§a§lQuản lý chợ", "§7Xem và gỡ tin đăng của người chơi.", "", "§a▸ Click để mở"));
        inv.setItem(14, item(Material.GOLD_INGOT, "§6§lĐổi vật phẩm", "§7Chọn vật phẩm đào được thu mua", "§7và đặt giá Avast.", DIV,
                "§7Đang thu mua  §f" + s.exchange.size() + " §7loại", "", "§a▸ Click để mở"));
        inv.setItem(16, item(Material.WRITABLE_BOOK, "§e§lNhiệm vụ hằng ngày", "§7Chỉnh số lượng, thưởng, số nhiệm vụ.", "", "§a▸ Click để mở"));
        double g = s.mult.getOrDefault("GLOBAL", 1.0);
        inv.setItem(20, item(Material.EXPERIENCE_BOTTLE, "§d§lNhân Avast",
                "§7Tăng thưởng Avast miễn phí.", DIV,
                "§7Toàn bộ  §dx" + Earn.fmtMult(g) + (earn.globalActive() ? "" : " §c(hết hạn)"), "", "§a▸ Click để mở"));
        inv.setItem(22, item(s.event ? Material.FIREWORK_ROCKET : Material.GUNPOWDER, "§d§lSự kiện: " + (s.event ? "§aĐANG BẬT" : "§cĐANG TẮT"),
                "§7Bật để hiện sản phẩm Premium", "§7chỉ bán trong sự kiện.", "", "§a▸ Click để bật/tắt"));
        inv.setItem(24, item(Material.PAPER, "§3§lTổng quan", "§7Tin Market  §f" + s.listings.size(), "§7Đấu giá  §f" + s.auctions.size(),
                "§7Sản phẩm Premium  §f" + s.premium.size(), "§7Mã quà tặng  §f" + s.codes.size()));
        inv.setItem(31, item(Material.BARRIER, "§cĐóng"));
        Util.border(inv, Material.RED_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    // ================================================================== CHỈNH NHIỆM VỤ
    Material questIcon(String type) {
        switch (type) {
            case "KILL_MOBS": return Material.DIAMOND_SWORD;
            case "MINE_ORES": return Material.DIAMOND_PICKAXE;
            case "PLAY_MINUTES": return Material.CLOCK;
            case "MARKET_SELL": return Material.EMERALD;
            default: return Material.CHEST;
        }
    }

    void qedit(Player p) {
        Gui.TradeHolder h = new Gui.TradeHolder("qedit");
        Inventory inv = pl.gui.make(h, 45, "§c§lADMIN §8» §fNhiệm vụ");
        inv.setItem(4, item(Material.WRITABLE_BOOK, "§e§lChỉnh nhiệm vụ hằng ngày", "§7Hàng trên: số lượng cần làm", "§7Hàng dưới: thưởng Avast",
                DIV, "§8Số lượng 0 = tắt loại nhiệm vụ đó.", "§8Thay đổi áp dụng từ ngày mai;", "§8dùng nút đỏ để áp dụng ngay."));
        for (int i = 0; i < Earn.QUEST_TYPES.length; i++) {
            String type = Earn.QUEST_TYPES[i];
            long[] def = earn.questDef(type);
            String label = Earn.questLabel(new Quest(type, def[0], 0));
            inv.setItem(10 + i, item(questIcon(type), "§e" + label,
                    def[0] > 0 ? "§7Số lượng  §f" + fmt(def[0]) : "§cĐang tắt (0)", DIV,
                    "§aTrái §7+1  §8•  §cPhải §7-1", "§aShift §7±10"));
            inv.setItem(19 + i, item(Material.GOLD_NUGGET, "§6Thưởng", "§7" + label, "§7Thưởng  " + avast(def[1]), DIV,
                    "§aTrái §7+10  §8•  §cPhải §7-10", "§aShift §7±100"));
        }
        inv.setItem(16, item(Material.PAPER, "§e§lSố nhiệm vụ mỗi ngày  §f" + earn.perDay(), "§7Mỗi người nhận ngẫu nhiên", "§7bấy nhiêu nhiệm vụ khác loại.", DIV,
                "§aTrái §7+1  §8•  §cPhải §7-1  §8(1 - 4)"));
        inv.setItem(25, item(Material.GOLD_BLOCK, "§6§lThưởng hoàn thành tất cả", "§7Thưởng  " + avast(earn.bonusAmt()), DIV,
                "§aTrái §7+10  §8•  §cPhải §7-10", "§aShift §7±100"));
        inv.setItem(31, item(Material.RED_CONCRETE, "§c§lÁp dụng ngay cho mọi người",
                "§7Tạo lại nhiệm vụ hôm nay cho mọi người.", "§cTiến độ hiện tại sẽ bị xóa.", "", "§cShift+Click để xác nhận"));
        pl.gui.back(inv);
        Util.border(inv, Material.ORANGE_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    // ================================================================== HỆ SỐ NHÂN
    static final String[] MULT_LABEL = {"Toàn bộ", "Điểm danh", "Thưởng online", "Săn quái", "Nhiệm vụ", "Đổi vật phẩm"};
    static final Material[] MULT_ICON = {Material.BEACON, Material.SUNFLOWER, Material.CLOCK, Material.DIAMOND_SWORD, Material.WRITABLE_BOOK, Material.GOLD_INGOT};

    void mult(Player p) {
        Gui.TradeHolder h = new Gui.TradeHolder("mult");
        Inventory inv = pl.gui.make(h, 45, "§c§lADMIN §8» §fNhân Avast");
        double g = s.mult.getOrDefault("GLOBAL", 1.0);
        inv.setItem(13, item(Material.BEACON, "§d§lNhân toàn bộ  §fx" + Earn.fmtMult(g),
                "§7Áp dụng lên MỌI nguồn Avast miễn phí:", "§7điểm danh, online, săn quái,", "§7nhiệm vụ, đổi vật phẩm.", DIV,
                "§7Thời hạn  §f" + (s.multUntil == 0 ? "Không giới hạn" : earn.globalActive() ? "còn " + Util.left(s.multUntil) : "§cĐã hết hạn"),
                DIV, "§aTrái §7+0.1  §8•  §cPhải §7-0.1", "§aShift §7±1.0"));
        inv.setItem(15, item(Material.CLOCK, "§e§lThời hạn", "§7Hệ số toàn bộ tự về x1 khi hết hạn.", "",
                "§a▸ Click để đổi: ∞ → 1h → 3h → 6h → 12h → 24h → 72h", "§8(tính từ lúc click)"));
        inv.setItem(11, item(Material.RED_CONCRETE, "§c§lĐặt lại tất cả về x1", "§cShift+Click để xác nhận"));
        for (int i = 1; i < Earn.MULT_KEYS.length; i++) {
            String key = Earn.MULT_KEYS[i];
            double own = s.mult.getOrDefault(key, 1.0);
            inv.setItem(19 + i, item(MULT_ICON[i], "§e" + MULT_LABEL[i] + "  §fx" + Earn.fmtMult(own),
                    "§7Hệ số thực tế  §dx" + Earn.fmtMult(earn.mult(key)) + " §8(riêng × toàn bộ)", DIV,
                    "§aTrái §7+0.1  §8•  §cPhải §7-0.1", "§aShift §7±1.0"));
        }
        pl.gui.back(inv);
        Util.border(inv, Material.PURPLE_STAINED_GLASS_PANE);
        p.openInventory(inv);
    }

    static double clampMult(double v) { return Math.max(0.1, Math.min(100.0, Math.round(v * 10) / 10.0)); }

    // ================================================================== CLICK
    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof Gui.TradeHolder h)) return;
        if (!(h.type.equals("panel") || h.type.equals("qedit") || h.type.equals("mult"))) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != top) return;
        if (!p.hasPermission("astraxtrade.admin")) { p.closeInventory(); return; }
        int slot = e.getRawSlot();
        if (slot < 0 || slot >= top.getSize()) return;
        boolean left = e.isLeftClick(), right = e.isRightClick(), shift = e.isShiftClick();
        if (!left && !right) return;
        boolean isBack = slot == top.getSize() - 5;

        switch (h.type) {
            case "panel" -> {
                if (slot == 10) pl.gui.premium(p, 0, true);
                else if (slot == 12) pl.gui.market(p, 0, true);
                else if (slot == 14) pl.exchange.open(p, 0, true);
                else if (slot == 16) qedit(p);
                else if (slot == 20) mult(p);
                else if (slot == 22) {
                    s.event = !s.event;
                    s.log("EVENT " + (s.event ? "on" : "off") + " by " + p.getName());
                    s.save();
                    panel(p);
                }
                else if (isBack) p.closeInventory();
            }
            case "qedit" -> {
                if (isBack) { panel(p); return; }
                if (slot >= 10 && slot < 10 + Earn.QUEST_TYPES.length) {
                    String type = Earn.QUEST_TYPES[slot - 10];
                    long[] def = earn.questDef(type).clone();
                    def[0] = Math.max(0, def[0] + (left ? 1 : -1) * (shift ? 10 : 1));
                    s.questDefs.put(type, def);
                } else if (slot >= 19 && slot < 19 + Earn.QUEST_TYPES.length) {
                    String type = Earn.QUEST_TYPES[slot - 19];
                    long[] def = earn.questDef(type).clone();
                    def[1] = Math.max(0, def[1] + (left ? 1 : -1) * (shift ? 100 : 10));
                    s.questDefs.put(type, def);
                } else if (slot == 16) {
                    s.questPerDay = Math.max(1, Math.min(4, earn.perDay() + (left ? 1 : -1)));
                } else if (slot == 25) {
                    s.questBonusOverride = Math.max(0, earn.bonusAmt() + (left ? 1 : -1) * (shift ? 100 : 10));
                } else if (slot == 31) {
                    if (!shift) { pl.msg(p, "§cShift+Click để xác nhận áp dụng ngay cho mọi người."); return; }
                    earn.regenAll();
                    s.log("QUESTS-REGEN by " + p.getName());
                    pl.msg(p, "§aĐã tạo lại nhiệm vụ hôm nay cho mọi người.");
                    qedit(p);
                    return;
                } else return;
                s.log("QUESTS-EDIT by " + p.getName());
                s.save();
                qedit(p);
            }
            case "mult" -> {
                if (isBack) { panel(p); return; }
                String key = null;
                if (slot == 13) key = "GLOBAL";
                else if (slot >= 20 && slot < 20 + Earn.MULT_KEYS.length - 1) key = Earn.MULT_KEYS[slot - 19];
                if (key != null) {
                    double v = s.mult.getOrDefault(key, 1.0) + (left ? 1 : -1) * (shift ? 1.0 : 0.1);
                    s.mult.put(key, clampMult(v));
                } else if (slot == 15) {
                    int idx = 0;
                    if (s.multUntil > 0) {
                        long remainH = Math.max(0, (s.multUntil - System.currentTimeMillis()) / 3600000L);
                        for (int i = 1; i < HOURS.length; i++) if (HOURS[i] <= remainH + 1) idx = i;
                    }
                    long next = HOURS[(idx + 1) % HOURS.length];
                    s.multUntil = next == 0 ? 0 : System.currentTimeMillis() + next * 3600000L;
                } else if (slot == 11) {
                    if (!shift) { pl.msg(p, "§cShift+Click để xác nhận đặt lại."); return; }
                    s.mult.clear();
                    s.multUntil = 0;
                } else return;
                s.log("MULT-EDIT by " + p.getName() + " global=" + s.mult.getOrDefault("GLOBAL", 1.0) + " until=" + s.multUntil);
                s.save();
                mult(p);
            }
            default -> { }
        }
    }
}
