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
            case "history" -> history(p);
            case "claim" -> {
                if (t.deliver(p) == 0) pl.msg(p, s.pending.containsKey(p.getUniqueId())
                        ? "§cTúi đồ đã đầy, hãy dọn chỗ rồi thử lại." : "§7Bạn không có vật phẩm nào chờ nhận.");
            }
            case "info" -> info(p);
            case "sell" -> {
                if (a.length < 2) { info(p); pl.msg(p, "§cDùng: /trade sell <giá>"); return true; }
                Long price = parse(a[1]);
                if (price == null) { pl.msg(p, "§cGiá không hợp lệ."); return true; }
                t.sell(p, price);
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
            default -> {
                pl.msg(p, "§e/trade §7- mở giao diện chính");
                pl.msg(p, "§e/trade sell <giá> §7- đăng bán vật phẩm đang cầm §8| §e/trade info §7- bảng giá thị trường");
                pl.msg(p, "§e/trade market | premium | auction | wallet | stats | listings | history | claim");
                pl.msg(p, "§e/trade search <tên> §7| §e/trade price <min> <max> §7| §e/trade setprice <id> <giá>");
                pl.msg(p, "§e/trade auction start <khởi điểm> [mua ngay] [giờ] §7| §e/trade bid <id> <số tiền>");
            }
        }
        return true;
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
                if (a.length < 3) { pl.msg(p, "§cDùng: /trade auction start <khởi điểm> [mua ngay] [số giờ]"); return; }
                Long start = parse(a[2]);
                Long buyNow = a.length >= 4 ? parse(a[3]) : Long.valueOf(0);
                Long hours = a.length >= 5 ? parse(a[4]) : Long.valueOf(0);
                if (start == null || buyNow == null || hours == null || start <= 0 || buyNow < 0 || hours < 0) {
                    pl.msg(p, "§cGiá trị không hợp lệ."); return;
                }
                t.createAuction(p, start, buyNow, hours);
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
        String sub = a.length == 0 ? "help" : a[0].toLowerCase();
        switch (sub) {
            case "premium" -> { if (sender instanceof Player p) g.premium(p, 0, true); else pl.msg(sender, "Chỉ người chơi."); }
            case "market" -> { if (sender instanceof Player p) g.market(p, 0, true); else pl.msg(sender, "Chỉ người chơi."); }
            case "add" -> {
                if (!(sender instanceof Player p)) { pl.msg(sender, "Chỉ người chơi mới dùng được."); return true; }
                if (a.length < 2) { pl.msg(sender, "§cDùng: /tradeadmin add <giá> [rarity] [category] [stock]"); return true; }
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
                    if (r != null) pr.rarity = r;
                    else if (ct != null) pr.cat = ct;
                    else if (n != null) pr.stock = (int) Math.max(-1, n);
                    else { pl.msg(sender, "§cKhông hiểu tham số: " + a[i]); return true; }
                }
                pr.id = s.nextPremium++;
                s.premium.put(pr.id, pr);
                s.log("ADMIN-ADD premium#" + pr.id + " by " + p.getName() + " " + Util.itemName(pr.item));
                s.save();
                pl.msg(sender, "§aĐã thêm sản phẩm Premium #" + pr.id + " (" + pr.rarity.label + ", " + pr.cat.label + ", " + fmt(pr.price) + " " + t.cur() + ").");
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
                            + " §7- " + pr.cat.label + " §7- §e" + fmt(pr.price) + " §7- stock " + pr.stock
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
            case "cancelauction" -> {
                Long id = a.length < 2 ? null : parse(a[1]);
                if (id == null) { pl.msg(sender, "§cDùng: /tradeadmin cancelauction <id>"); return true; }
                t.cancelAuction(sender, id.intValue(), true);
            }
            case "give", "take", "set" -> {
                if (a.length < 3) { pl.msg(sender, "§cDùng: /tradeadmin " + sub + " <người chơi> <số lượng>"); return true; }
                OfflinePlayer op = Bukkit.getOfflinePlayerIfCached(a[1]);
                if (op == null) { pl.msg(sender, "§cKhông tìm thấy người chơi (cần từng vào server)."); return true; }
                Long n = parse(a[2]);
                if (n == null || n < 0) { pl.msg(sender, "§cSố lượng không hợp lệ."); return true; }
                UUID u = op.getUniqueId();
                if (sub.equals("give")) t.add(u, n);
                else if (sub.equals("take")) s.balances.put(u, Math.max(0, t.bal(u) - n));
                else s.balances.put(u, n);
                s.log("ADMIN-" + sub.toUpperCase() + " " + a[1] + " " + n + " by " + sender.getName());
                s.save();
                pl.msg(sender, "§aSố dư của §f" + a[1] + " §ahiện là §e" + fmt(t.bal(u)) + " " + t.cur());
                if (sub.equals("give")) t.note(u, "§aBạn nhận được §e" + fmt(n) + " " + t.cur() + " §atừ Admin.");
            }
            case "reload" -> { pl.reloadConfig(); pl.loadPrefix(); pl.msg(sender, "§aĐã tải lại cấu hình."); }
            default -> {
                pl.msg(sender, "§e/tradeadmin premium §7- quản lý Premium bằng giao diện");
                pl.msg(sender, "§e/tradeadmin market §7- quản lý chợ (gỡ tin)");
                pl.msg(sender, "§e/tradeadmin add <giá> [rarity] [category] [stock] §7- thêm vật phẩm đang cầm");
                pl.msg(sender, "§e/tradeadmin remove <id> | list | stock <id> <n>");
                pl.msg(sender, "§e/tradeadmin edit <id> price|rarity|category|stock|limit|event|discount|start <giá trị>");
                pl.msg(sender, "§e/tradeadmin event on|off §7| §e/tradeadmin blacklist add|remove|list [VẬT_PHẨM]");
                pl.msg(sender, "§e/tradeadmin cancelauction <id> §7| §e/tradeadmin give|take|set <người chơi> <số>");
                pl.msg(sender, "§e/tradeadmin reload");
            }
        }
        return true;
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
            if (adm) o.addAll(List.of("premium", "market", "add", "remove", "edit", "stock", "list", "event", "blacklist", "cancelauction", "give", "take", "set", "reload"));
            else o.addAll(List.of("market", "premium", "auction", "wallet", "stats", "history", "sell", "info", "search", "price", "setprice", "bid", "claim", "listings"));
            return o.stream().filter(x -> x.startsWith(a[0].toLowerCase())).collect(Collectors.toList());
        }
        if (adm && a.length == 2 && List.of("give", "take", "set").contains(a[0].toLowerCase()))
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(x -> x.toLowerCase().startsWith(a[1].toLowerCase())).collect(Collectors.toList());
        if (adm && a.length == 2 && a[0].equalsIgnoreCase("event")) return List.of("on", "off");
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
