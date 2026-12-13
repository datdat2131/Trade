package vn.astraxtrade;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static vn.astraxtrade.Util.fmt;
import static vn.astraxtrade.Util.parse;

/** /trade và /tradeadmin. */
final class Cmd implements TabExecutor {
    final AstraxTrade pl;
    final Store s;
    final Trading t;
    final Gui g;

    Cmd(AstraxTrade pl) { this.pl = pl; this.s = pl.store; this.t = pl.trading; this.g = pl.gui; }

    @Override
    public boolean onCommand(CommandSender sender, Command c, String label, String[] a) {
        if (c.getName().equalsIgnoreCase("tradeadmin")) return admin(sender, a);
        if (!(sender instanceof Player p)) { pl.msg(sender, "Chỉ người chơi mới dùng được lệnh này."); return true; }
        if (!p.hasPermission("astraxtrade.use")) { pl.msg(p, "§cBạn không có quyền."); return true; }
        String sub = a.length == 0 ? "" : a[0].toLowerCase();
        switch (sub) {
            case "" -> g.main(p);
            case "market" -> g.market(p, 0, false);
            case "premium" -> g.premium(p, 0, false);
            case "listings" -> g.mine(p);
            case "wallet", "balance", "bal" -> g.wallet(p);
            case "stats" -> g.stats(p);
            case "earn", "free" -> g.earn(p);
            case "daily" -> pl.earn.claimDaily(p);
            case "exchange", "doi" -> pl.exchange.open(p, 0, false);
            case "sellall" -> pl.exchange.sellAll(p);
            case "quests", "quest", "nhiemvu" -> g.quests(p);
            case "pay" -> {
                Long amount = a.length < 3 ? null : parse(a[2]);
                if (amount == null || amount <= 0) { pl.msg(p, "§cDùng: /trade pay <người chơi> <số tiền> [ap]"); return true; }
                Player to = Bukkit.getPlayerExact(a[1]);
                if (to == null) { pl.msg(p, "§cNgười chơi không online."); return true; }
                t.pay(p, to, amount, isAp(a, 3) ? Cur.PREMIUM : Cur.AVAST);
            }
            case "code" -> {
                if (a.length < 2) { pl.msg(p, "§cDùng: /trade code <mã>"); return true; }
                pl.earn.redeem(p, a[1]);
            }
            case "history" -> history(p);
            case "claim" -> {
                if (t.deliver(p) == 0) pl.msg(p, s.pending.containsKey(p.getUniqueId())
                        ? "§cTúi đồ đã đầy, hãy dọn chỗ rồi thử lại." : "§7Bạn không có vật phẩm nào chờ nhận.");
            }
            case "info" -> info(p);
            case "sell" -> {
                if (a.length < 2) { info(p); pl.msg(p, "§cDùng: /trade sell <giá> [ap]  §7(ap = bán bằng Avast Premium)"); return true; }
                Long price = parse(a[1]);
                if (price == null) { pl.msg(p, "§cGiá không hợp lệ."); return true; }
                t.sell(p, price, isAp(a, 2) ? Cur.PREMIUM : Cur.AVAST);
            }
            case "setprice" -> {
                Long id = a.length < 3 ? null : parse(a[1]), price = a.length < 3 ? null : parse(a[2]);
                if (id == null || price == null) { pl.msg(p, "§cDùng: /trade setprice <id> <giá>"); return true; }
                t.setPrice(p, id.intValue(), price);
            }
            case "search" -> {
                Session se = pl.ses(p);
                se.text = a.length < 2 ? "" : String.join(" ", Arrays.copyOfRange(a, 1, a.length)).toLowerCase().replace('_', ' ');
                g.market(p, 0, false);
            }
            case "price" -> {
                Session se = pl.ses(p);
                if (a.length < 3) { se.min = 0; se.max = Long.MAX_VALUE; }
                else {
                    Long mn = parse(a[1]), mx = parse(a[2]);
                    if (mn == null || mx == null) { pl.msg(p, "§cDùng: /trade price <min> <max>"); return true; }
                    se.min = mn; se.max = mx;
                }
                g.market(p, 0, false);
            }
            case "bid" -> {
                Long id = a.length < 3 ? null : parse(a[1]), amount = a.length < 3 ? null : parse(a[2]);
                if (id == null || amount == null || amount <= 0) { pl.msg(p, "§cDùng: /trade bid <id> <số tiền>"); return true; }
                t.bid(p, id.intValue(), amount);
            }
            case "auction" -> auction(p, a);
            default -> help(p);
        }
        return true;
    }

    /** Tham số tại vị trí i có phải "ap" (Avast Premium) không. */
    static boolean isAp(String[] a, int i) { return a.length > i && (a[i].equalsIgnoreCase("ap") || a[i].equalsIgnoreCase("premium")); }

    void head(CommandSender to, String name) {
        to.sendMessage("§9§m          §r §9§l" + name + " §9§m          ");
    }

    void line(CommandSender to, String cmd, String desc) { to.sendMessage(" §b" + cmd + " §8» §7" + desc); }

    void help(Player p) {
        head(p, "ASTRAX TRADE");
        line(p, "/trade", "mở menu, làm mọi thứ bằng nút bấm");
        line(p, "/trade sell <giá> [ap]", "bán món đang cầm  (ap = Avast Premium)");
        line(p, "/trade auction start <giá>", "đấu giá món đang cầm");
        line(p, "/trade bid <id> <số>", "trả giá đấu giá");
        line(p, "/trade pay <tên> <số> [ap]", "chuyển tiền");
        line(p, "/trade daily · code <mã>", "điểm danh · nhập mã quà");
        line(p, "/trade search <tên>", "tìm trên chợ");
        p.sendMessage(" §8Mở nhanh: market · premium · auction · earn · exchange · wallet · quests");
    }

    void history(Player p) {
        List<String> h = s.history.get(p.getUniqueId());
        if (h == null || h.isEmpty()) { pl.msg(p, "§7Bạn chưa có giao dịch nào."); return; }
        pl.msg(p, "§6Lịch sử giao dịch gần đây:");
        for (String line : h.subList(Math.max(0, h.size() - 10), h.size())) p.sendMessage(" " + line);
    }

    void info(Player p) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand == null || hand.getType().isAir()) { pl.msg(p, "§cHãy cầm vật phẩm muốn xem giá trên tay."); return; }
        for (String line : t.infoLines(hand.getType())) p.sendMessage(" " + line);
    }

    void auction(Player p, String[] a) {
        if (a.length < 2) { g.auctions(p, 0); return; }
        switch (a[1].toLowerCase()) {
            case "start" -> {
                if (a.length < 3) { pl.msg(p, "§cDùng: /trade auction start <khởi điểm> [mua ngay] [số giờ] [ap]"); return; }
                Cur cu = a[a.length - 1].equalsIgnoreCase("ap") ? Cur.PREMIUM : Cur.AVAST;
                int n = cu == Cur.PREMIUM ? a.length - 1 : a.length;   // số tham số, không tính "ap"
                Long start = parse(a[2]);
                Long buyNow = n >= 4 ? parse(a[3]) : Long.valueOf(0);
                Long hours = n >= 5 ? parse(a[4]) : Long.valueOf(0);
                if (start == null || buyNow == null || hours == null || start <= 0 || buyNow < 0 || hours < 0) {
                    pl.msg(p, "§cGiá trị không hợp lệ."); return;
                }
                t.createAuction(p, start, buyNow, hours, cu);
            }
            case "cancel" -> {
                Long id = a.length < 3 ? null : parse(a[2]);
                if (id == null) { pl.msg(p, "§cDùng: /trade auction cancel <id>"); return; }
                t.cancelAuction(p, id.intValue(), false);
            }
            default -> g.auctions(p, 0);
        }
    }

    // ================================================================== ADMIN
    Premium prem(String id) {
        Long n = parse(id);
        return n == null ? null : s.premium.get(n.intValue());
    }

    boolean admin(CommandSender sender, String[] a) {
        if (!sender.hasPermission("astraxtrade.admin")) { pl.msg(sender, "§cBạn không có quyền."); return true; }
        String sub = a.length == 0 ? (sender instanceof Player ? "panel" : "help") : a[0].toLowerCase();
        switch (sub) {
            case "panel" -> { if (sender instanceof Player p) pl.adminGui.panel(p); else pl.msg(sender, "Chỉ người chơi."); }
            case "exchange" -> exchangeAdmin(sender, a);
            case "quests" -> questsAdmin(sender, a);
            case "multiplier", "mult" -> multAdmin(sender, a);
            case "premium" -> { if (sender instanceof Player p) g.premium(p, 0, true); else pl.msg(sender, "Chỉ người chơi."); }
            case "market" -> { if (sender instanceof Player p) g.market(p, 0, true); else pl.msg(sender, "Chỉ người chơi."); }
            case "add" -> {
                if (!(sender instanceof Player p)) { pl.msg(sender, "Chỉ người chơi mới dùng được."); return true; }
                if (a.length < 2) { pl.msg(sender, "§cDùng: /tradeadmin add <giá> [rarity] [category] [stock] [ap]"); return true; }
                Long price = parse(a[1]);
                ItemStack hand = p.getInventory().getItemInMainHand();
                if (price == null || price <= 0) { pl.msg(sender, "§cGiá không hợp lệ."); return true; }
                if (hand == null || hand.getType().isAir()) { pl.msg(sender, "§cHãy cầm vật phẩm trên tay."); return true; }
                Premium pr = new Premium();
                pr.item = hand.clone();
                pr.price = price;
                for (int i = 2; i < a.length; i++) {
                    Rarity r = Rarity.of(a[i]);
                    Category ct = Category.of(a[i]);
                    Long n = parse(a[i]);
                    if (a[i].equalsIgnoreCase("ap")) pr.cur = Cur.PREMIUM;
                    else if (a[i].equalsIgnoreCase("avast")) pr.cur = Cur.AVAST;
                    else if (r != null) pr.rarity = r;
                    else if (ct != null) pr.cat = ct;
                    else if (n != null) pr.stock = (int) Math.max(-1, n);
                    else { pl.msg(sender, "§cKhông hiểu tham số: " + a[i]); return true; }
                }
                pr.id = s.nextPremium++;
                s.premium.put(pr.id, pr);
                s.log("ADMIN-ADD premium#" + pr.id + " by " + p.getName() + " " + Util.itemName(pr.item));
                s.save();
                pl.msg(sender, "§aĐã thêm sản phẩm Premium #" + pr.id + " (" + pr.rarity.label + ", " + pr.cat.label + ", " + t.money(pr.cur, pr.price) + "§a).");
            }
            case "remove" -> {
                Premium pr = a.length < 2 ? null : prem(a[1]);
                if (pr == null) { pl.msg(sender, "§cKhông tìm thấy sản phẩm. Dùng /tradeadmin list"); return true; }
                s.premium.remove(pr.id);
                s.log("ADMIN-REMOVE premium#" + pr.id + " by " + sender.getName());
                s.save();
                pl.msg(sender, "§aĐã xóa sản phẩm #" + pr.id);
            }
            case "stock" -> {
                Premium pr = a.length < 3 ? null : prem(a[1]);
                Long n = a.length < 3 ? null : parse(a[2]);
                if (pr == null || n == null || n < -1) { pl.msg(sender, "§cDùng: /tradeadmin stock <id> <số lượng | -1 = vô hạn>"); return true; }
                pr.stock = n.intValue();
                s.save();
                pl.msg(sender, "§aTồn kho #" + pr.id + " = " + pr.stock);
            }
            case "edit" -> edit(sender, a);
            case "list" -> {
                if (s.premium.isEmpty()) { pl.msg(sender, "§7Chưa có sản phẩm Premium nào."); return true; }
                for (Premium pr : s.premium.values())
                    sender.sendMessage(" §8#" + pr.id + " §f" + Util.itemName(pr.item) + " §7- " + pr.rarity.color + pr.rarity.label
                            + " §7- " + pr.cat.label + " §7- " + t.money(pr.cur, pr.price) + " §7- stock " + pr.stock
                            + (pr.limit > 0 ? " §7- limit " + pr.limit : "") + (pr.event ? " §d[event]" : "")
                            + (t.discActive(pr) ? " §c-" + pr.discount + "%" : ""));
            }
            case "event" -> {
                if (a.length < 2 || !(a[1].equalsIgnoreCase("on") || a[1].equalsIgnoreCase("off"))) {
                    pl.msg(sender, "§7Sự kiện hiện đang: " + (s.event ? "§aBẬT" : "§cTẮT") + " §7- dùng /tradeadmin event on|off"); return true;
                }
                s.event = a[1].equalsIgnoreCase("on");
                s.log("EVENT " + (s.event ? "on" : "off") + " by " + sender.getName());
                s.save();
                pl.msg(sender, "§aSự kiện đã " + (s.event ? "BẬT" : "TẮT") + ". Sản phẩm event " + (s.event ? "đã xuất hiện trong Premium Shop." : "đã ẩn."));
            }
            case "blacklist" -> blacklist(sender, a);
            case "code" -> codeAdmin(sender, a);
            case "cancelauction" -> {
                Long id = a.length < 2 ? null : parse(a[1]);
                if (id == null) { pl.msg(sender, "§cDùng: /tradeadmin cancelauction <id>"); return true; }
                t.cancelAuction(sender, id.intValue(), true);
            }
            case "give", "take", "set" -> {
                if (a.length < 3) { pl.msg(sender, "§cDùng: /tradeadmin " + sub + " <người chơi> <số lượng> [ap]"); return true; }
                OfflinePlayer op = Bukkit.getOfflinePlayerIfCached(a[1]);
                if (op == null) { pl.msg(sender, "§cKhông tìm thấy người chơi (cần từng vào server)."); return true; }
                Long n = parse(a[2]);
                if (n == null || n < 0) { pl.msg(sender, "§cSố lượng không hợp lệ."); return true; }
                Cur c = isAp(a, 3) ? Cur.PREMIUM : Cur.AVAST;
                UUID u = op.getUniqueId();
                if (sub.equals("give")) t.add(u, c, n);
                else if (sub.equals("take")) t.add(u, c, -n);
                else { t.add(u, c, -t.bal(u, c)); t.add(u, c, n); }
                s.log("ADMIN-" + sub.toUpperCase() + " " + a[1] + " " + n + " " + c + " by " + sender.getName());
                s.save();
                pl.msg(sender, "§aSố dư của §f" + a[1] + " §ahiện là " + t.money(c, t.bal(u, c)));
                if (sub.equals("give")) t.note(u, "§aBạn nhận được " + t.money(c, n) + " §atừ Admin.");
            }
            case "reload" -> { pl.reloadConfig(); pl.loadPrefix(); pl.msg(sender, "§aĐã tải lại cấu hình."); }
            default -> adminHelp(sender, a.length > 1 && a[1].equalsIgnoreCase("all"));
        }
        return true;
    }

    void adminHelp(CommandSender sender, boolean all) {
        head(sender, "ASTRAX ADMIN");
        if (!all) {
            line(sender, "/tradeadmin", "bảng điều khiển: mọi thứ bằng nút bấm");
            line(sender, "give|take|set <tên> <số> [ap]", "chỉnh số dư (ap = Avast Premium)");
            line(sender, "code create <mã> <số> [lượt]", "tạo mã quà tặng");
            line(sender, "blacklist add|remove|list", "cấm giao dịch vật phẩm");
            line(sender, "event on|off  ·  reload", "sự kiện · tải lại config");
            sender.sendMessage(" §8Đầy đủ lệnh chữ: /tradeadmin help all");
            return;
        }
        line(sender, "/tradeadmin", "mở bảng điều khiển Admin (GUI)");
        line(sender, "exchange [add|set|remove|list]", "vật phẩm đào được đổi lấy Avast");
        line(sender, "quests [set|perday|bonus|reset]", "chỉnh nhiệm vụ hằng ngày");
        line(sender, "multiplier [set|time|reset]", "hệ số nhân Avast");
        line(sender, "/tradeadmin premium", "quản lý Premium bằng giao diện");
        line(sender, "/tradeadmin market", "xem chợ, Shift+Click để gỡ tin");
        line(sender, "add <giá> [rarity] [category] [stock] [ap]", "thêm vật phẩm đang cầm");
        line(sender, "edit <id> <trường> <giá trị>", "price rarity category stock limit event discount start");
        line(sender, "remove <id> · list · stock <id> <n>", "quản lý sản phẩm");
        line(sender, "event on|off", "bật/tắt sản phẩm sự kiện");
        line(sender, "code create <mã> <số> [lượt]", "tạo mã quà tặng (delete | list)");
        line(sender, "blacklist add|remove|list", "cấm giao dịch vật phẩm");
        line(sender, "give|take|set <tên> <số> [ap]", "quản lý Avast (ap = Avast Premium, dùng cho cửa hàng Tebex)");
        line(sender, "cancelauction <id> · reload", "hủy đấu giá · tải lại config");
    }

    void exchangeAdmin(CommandSender sender, String[] a) {
        String op = a.length < 2 ? "gui" : a[1].toLowerCase();
        switch (op) {
            case "gui" -> { if (sender instanceof Player p) pl.exchange.open(p, 0, true); else pl.msg(sender, "Chỉ người chơi."); }
            case "add", "set" -> {
                Material m = null;
                Long price = null;
                if (a.length >= 4) { m = Material.matchMaterial(a[2]); price = parse(a[3]); }
                else if (a.length == 3 && sender instanceof Player p && !p.getInventory().getItemInMainHand().getType().isAir()) {
                    m = p.getInventory().getItemInMainHand().getType();
                    price = parse(a[2]);
                } else { pl.msg(sender, "§cDùng: /tradeadmin exchange " + op + " <giá> (cầm vật phẩm)  hoặc  " + op + " <VẬT_PHẨM> <giá>"); return; }
                if (m == null || price == null || price <= 0) { pl.msg(sender, "§cVật phẩm hoặc giá không hợp lệ."); return; }
                s.exchange.put(m.name(), price);
                s.log("EXCHANGE-SET " + m.name() + " " + price + " by " + sender.getName());
                s.save();
                pl.msg(sender, "§aĐã thu mua §f" + Util.pretty(m) + " §avới giá " + t.money(Cur.AVAST, price) + " §7/ cái.");
            }
            case "remove" -> {
                Material m = a.length < 3 ? null : Material.matchMaterial(a[2]);
                if (m == null || s.exchange.remove(m.name()) == null) { pl.msg(sender, "§cKhông có vật phẩm này trong danh sách thu mua."); return; }
                s.log("EXCHANGE-REMOVE " + m.name() + " by " + sender.getName());
                s.save();
                pl.msg(sender, "§aĐã xóa §f" + Util.pretty(m) + " §akhỏi danh sách thu mua.");
            }
            default -> {
                if (s.exchange.isEmpty()) { pl.msg(sender, "§7Chưa thu mua vật phẩm nào. Dùng /tradeadmin exchange add <giá>."); return; }
                for (Map.Entry<String, Long> e : s.exchange.entrySet())
                    sender.sendMessage(" §b" + e.getKey().toLowerCase().replace('_', ' ') + " §8» " + t.money(Cur.AVAST, e.getValue()));
            }
        }
    }

    void questsAdmin(CommandSender sender, String[] a) {
        String op = a.length < 2 ? "gui" : a[1].toLowerCase();
        switch (op) {
            case "gui" -> { if (sender instanceof Player p) pl.adminGui.qedit(p); else pl.msg(sender, "Chỉ người chơi."); }
            case "set" -> {
                Long amount = a.length < 5 ? null : parse(a[3]), reward = a.length < 5 ? null : parse(a[4]);
                String type = a.length < 3 ? "" : a[2].toUpperCase();
                if (!Arrays.asList(Earn.QUEST_TYPES).contains(type) || amount == null || reward == null || amount < 0 || reward < 0) {
                    pl.msg(sender, "§cDùng: /tradeadmin quests set <" + String.join("|", Earn.QUEST_TYPES) + "> <số lượng> <thưởng>"); return;
                }
                s.questDefs.put(type, new long[]{amount, reward});
                s.save();
                pl.msg(sender, "§aĐã cập nhật nhiệm vụ §f" + type + "§a: " + amount + " lần, thưởng " + t.money(Cur.AVAST, reward) + "§a. Áp dụng từ ngày mai (hoặc /tradeadmin quests reset).");
            }
            case "perday" -> {
                Long n = a.length < 3 ? null : parse(a[2]);
                if (n == null || n < 1 || n > 4) { pl.msg(sender, "§cDùng: /tradeadmin quests perday <1-4>"); return; }
                s.questPerDay = n.intValue();
                s.save();
                pl.msg(sender, "§aMỗi người nhận §f" + n + " §anhiệm vụ mỗi ngày.");
            }
            case "bonus" -> {
                Long n = a.length < 3 ? null : parse(a[2]);
                if (n == null || n < 0) { pl.msg(sender, "§cDùng: /tradeadmin quests bonus <số Avast>"); return; }
                s.questBonusOverride = n;
                s.save();
                pl.msg(sender, "§aThưởng hoàn thành tất cả nhiệm vụ: " + t.money(Cur.AVAST, n));
            }
            case "reset" -> {
                pl.earn.regenAll();
                s.log("QUESTS-REGEN by " + sender.getName());
                pl.msg(sender, "§aĐã tạo lại nhiệm vụ hôm nay cho mọi người.");
            }
            default -> pl.msg(sender, "§cDùng: /tradeadmin quests [set|perday|bonus|reset]");
        }
    }

    void multAdmin(CommandSender sender, String[] a) {
        String op = a.length < 2 ? "gui" : a[1].toLowerCase();
        switch (op) {
            case "gui" -> { if (sender instanceof Player p) pl.adminGui.mult(p); else pl.msg(sender, "Chỉ người chơi."); }
            case "set" -> {
                String key = a.length < 3 ? "" : a[2].toUpperCase();
                double v;
                try { v = a.length < 4 ? -1 : Double.parseDouble(a[3]); } catch (NumberFormatException ex) { v = -1; }
                if (!Arrays.asList(Earn.MULT_KEYS).contains(key) || v <= 0) {
                    pl.msg(sender, "§cDùng: /tradeadmin multiplier set <" + String.join("|", Earn.MULT_KEYS) + "> <hệ số, ví dụ 2 hoặc 1.5>"); return;
                }
                s.mult.put(key, AdminGui.clampMult(v));
                s.log("MULT-SET " + key + " " + v + " by " + sender.getName());
                s.save();
                pl.msg(sender, "§aHệ số §f" + key + " §a= §dx" + Earn.fmtMult(AdminGui.clampMult(v)));
            }
            case "time" -> {
                Long h = a.length < 3 ? null : parse(a[2]);
                if (h == null || h < 0) { pl.msg(sender, "§cDùng: /tradeadmin multiplier time <số giờ, 0 = không giới hạn>"); return; }
                s.multUntil = h == 0 ? 0 : System.currentTimeMillis() + h * 3600000L;
                s.save();
                pl.msg(sender, "§aHệ số toàn bộ " + (h == 0 ? "không giới hạn thời gian." : "kéo dài §f" + h + "h§a từ bây giờ."));
            }
            case "reset" -> {
                s.mult.clear();
                s.multUntil = 0;
                s.save();
                pl.msg(sender, "§aĐã đặt lại mọi hệ số nhân về x1.");
            }
            default -> pl.msg(sender, "§cDùng: /tradeadmin multiplier [set|time|reset]");
        }
    }

    void edit(CommandSender sender, String[] a) {
        Premium pr = a.length < 4 ? null : prem(a[1]);
        if (pr == null) {
            pl.msg(sender, "§cDùng: /tradeadmin edit <id> price|rarity|category|stock|limit|event|discount|start <giá trị>");
            pl.msg(sender, "§7discount <%> [số giờ]  |  start <số giờ nữa mở bán, 0 = mở ngay>  |  event true|false");
            return;
        }
        String f = a[2].toLowerCase();
        Long n = parse(a[3]);
        switch (f) {
            case "price" -> { if (n == null || n <= 0) { pl.msg(sender, "§cGiá không hợp lệ."); return; } pr.price = n; }
            case "stock" -> { if (n == null || n < -1) { pl.msg(sender, "§cSố lượng không hợp lệ."); return; } pr.stock = n.intValue(); }
            case "limit" -> { if (n == null || n < 0) { pl.msg(sender, "§cGiới hạn không hợp lệ."); return; } pr.limit = n.intValue(); }
            case "rarity" -> {
                Rarity r = Rarity.of(a[3]);
                if (r == null) { pl.msg(sender, "§cRarity: premium, epic, legendary, mythic, exclusive"); return; }
                pr.rarity = r;
            }
            case "category" -> {
                Category ct = Category.of(a[3]);
                if (ct == null) { pl.msg(sender, "§cCategory: weapons, armor, materials, skills, keys, exclusive"); return; }
                pr.cat = ct;
            }
            case "event" -> pr.event = a[3].equalsIgnoreCase("true") || a[3].equalsIgnoreCase("on");
            case "discount" -> {
                if (n == null || n < 0 || n > 99) { pl.msg(sender, "§cGiảm giá phải từ 0 đến 99 (%)."); return; }
                pr.discount = n.intValue();
                Long hrs = a.length >= 5 ? parse(a[4]) : null;
                pr.discountUntil = (hrs == null || hrs <= 0) ? 0 : System.currentTimeMillis() + hrs * 3600000L;
            }
            case "start" -> {
                if (n == null || n < 0) { pl.msg(sender, "§cSố giờ không hợp lệ."); return; }
                pr.start = n == 0 ? 0 : System.currentTimeMillis() + n * 3600000L;
            }
            default -> { pl.msg(sender, "§cTrường không hợp lệ: " + f); return; }
        }
        s.save();
        pl.msg(sender, "§aĐã cập nhật sản phẩm #" + pr.id);
    }

    void codeAdmin(CommandSender sender, String[] a) {
        String op = a.length < 2 ? "list" : a[1].toLowerCase();
        switch (op) {
            case "create" -> {
                Long amount = a.length < 4 ? null : parse(a[3]);
                Long uses = a.length >= 5 ? parse(a[4]) : Long.valueOf(0);
                if (a.length < 4 || amount == null || amount <= 0 || uses == null || uses < 0) {
                    pl.msg(sender, "§cDùng: /tradeadmin code create <mã> <số Avast> [số lượt, 0 = không giới hạn]"); return;
                }
                PromoCode c = new PromoCode();
                c.name = a[2].toLowerCase();
                c.amount = amount;
                c.maxUses = uses.intValue();
                s.codes.put(c.name, c);
                s.log("CODE-CREATE " + c.name + " " + amount + " uses=" + uses + " by " + sender.getName());
                s.save();
                pl.msg(sender, "§aĐã tạo mã §f" + c.name + " §a(" + fmt(amount) + " " + t.cur() + ", " + (c.maxUses == 0 ? "không giới hạn lượt" : c.maxUses + " lượt") + ").");
            }
            case "delete" -> {
                if (a.length < 3 || s.codes.remove(a[2].toLowerCase()) == null) { pl.msg(sender, "§cKhông tìm thấy mã."); return; }
                s.save();
                pl.msg(sender, "§aĐã xóa mã §f" + a[2].toLowerCase());
            }
            default -> {
                if (s.codes.isEmpty()) { pl.msg(sender, "§7Chưa có mã quà tặng nào."); return; }
                for (PromoCode c : s.codes.values())
                    sender.sendMessage(" §b" + c.name + " §8» §e" + fmt(c.amount) + " §7- đã dùng §f" + c.used.size() + (c.maxUses > 0 ? "/" + c.maxUses : ""));
            }
        }
    }

    void blacklist(CommandSender sender, String[] a) {
        String op = a.length < 2 ? "list" : a[1].toLowerCase();
        switch (op) {
            case "list" -> pl.msg(sender, "§7Vật phẩm cấm giao dịch: §f" + (s.blacklist.isEmpty() ? "(trống)" : String.join(", ", s.blacklist)));
            case "add", "remove" -> {
                String mat;
                if (a.length >= 3) {
                    Material m = Material.matchMaterial(a[2]);
                    if (m == null) { pl.msg(sender, "§cKhông có vật phẩm tên " + a[2]); return; }
                    mat = m.name();
                } else if (sender instanceof Player p && !p.getInventory().getItemInMainHand().getType().isAir()) {
                    mat = p.getInventory().getItemInMainHand().getType().name();
                } else { pl.msg(sender, "§cDùng: /tradeadmin blacklist " + op + " <VẬT_PHẨM> (hoặc cầm vật phẩm trên tay)"); return; }
                if (op.equals("add")) s.blacklist.add(mat); else s.blacklist.remove(mat);
                s.save();
                pl.msg(sender, "§a" + (op.equals("add") ? "Đã cấm" : "Đã bỏ cấm") + " giao dịch §f" + mat);
            }
            default -> pl.msg(sender, "§cDùng: /tradeadmin blacklist add|remove|list [VẬT_PHẨM]");
        }
    }

    // ================================================================== TAB COMPLETE
    @Override
    public List<String> onTabComplete(CommandSender sender, Command c, String label, String[] a) {
        boolean adm = c.getName().equalsIgnoreCase("tradeadmin");
        List<String> o = new ArrayList<>();
        if (a.length == 1) {
            if (adm) o.addAll(List.of("premium", "market", "panel", "exchange", "quests", "multiplier", "add", "remove", "edit", "stock", "list", "event", "blacklist", "code", "cancelauction", "give", "take", "set", "reload"));
            else o.addAll(List.of("market", "premium", "auction", "wallet", "stats", "exchange", "sellall", "earn", "quests", "pay", "daily", "code", "history", "sell", "info", "search", "price", "setprice", "bid", "claim", "listings"));
            return o.stream().filter(x -> x.startsWith(a[0].toLowerCase())).collect(Collectors.toList());
        }
        if (adm && a.length == 2 && List.of("give", "take", "set").contains(a[0].toLowerCase()))
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(x -> x.toLowerCase().startsWith(a[1].toLowerCase())).collect(Collectors.toList());
        if (adm && a.length == 2 && a[0].equalsIgnoreCase("event")) return List.of("on", "off");
        if (adm && a.length == 2 && a[0].equalsIgnoreCase("exchange")) return List.of("add", "set", "remove", "list");
        if (adm && a.length == 2 && a[0].equalsIgnoreCase("quests")) return List.of("set", "perday", "bonus", "reset");
        if (adm && a.length == 2 && (a[0].equalsIgnoreCase("multiplier") || a[0].equalsIgnoreCase("mult"))) return List.of("set", "time", "reset");
        if (adm && a.length == 3 && a[0].equalsIgnoreCase("quests") && a[1].equalsIgnoreCase("set")) return Arrays.asList(Earn.QUEST_TYPES);
        if (adm && a.length == 3 && (a[0].equalsIgnoreCase("multiplier") || a[0].equalsIgnoreCase("mult")) && a[1].equalsIgnoreCase("set")) return Arrays.asList(Earn.MULT_KEYS);
        if (adm && a.length == 2 && a[0].equalsIgnoreCase("code")) return List.of("create", "delete", "list");
        if (adm && a.length == 2 && a[0].equalsIgnoreCase("blacklist")) return List.of("add", "remove", "list");
        if (adm && a.length >= 3 && a[0].equalsIgnoreCase("add")) {
            List<String> r = new ArrayList<>();
            Arrays.stream(Rarity.values()).forEach(x -> r.add(x.name().toLowerCase()));
            Arrays.stream(Category.values()).forEach(x -> r.add(x.name().toLowerCase()));
            return r;
        }
        if (adm && a.length == 3 && a[0].equalsIgnoreCase("edit")) return List.of("price", "rarity", "category", "stock", "limit", "event", "discount", "start");
        if (!adm && a.length == 2 && a[0].equalsIgnoreCase("auction")) return List.of("start", "cancel");
        return o;
    }
}
