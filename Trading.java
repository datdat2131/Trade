package vn.astraxtrade;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static vn.astraxtrade.Util.fmt;

/** Toàn bộ logic mua bán, đấu giá, ví, thống kê. Chạy trên main thread nên mỗi thao tác là nguyên tử. */
final class Trading {
    final AstraxTrade pl;
    final Store s;
    private final Map<UUID, Long> lastTx = new HashMap<>(), lastSell = new HashMap<>();

    Trading(AstraxTrade pl) { this.pl = pl; this.s = pl.store; }

    // ------------------------------------------------------------------ VÍ AVAST
    String cur() { return pl.getConfig().getString("currency", "Avast"); }

    long bal(UUID u) { return s.balances.getOrDefault(u, pl.getConfig().getLong("starting-balance", 0L)); }

    void add(UUID u, long d) { s.balances.put(u, Math.max(0, bal(u) + d)); }

    long fee(long price) {
        double pct = pl.getConfig().getDouble("fee-percent", 5);
        return Math.min(price, Math.round(price * pct / 100.0));
    }

    // ------------------------------------------------------------------ TIỆN ÍCH
    /** Chống bấm liên tục / giao dịch hai lần. */
    boolean throttle(Player p) {
        long now = System.currentTimeMillis();
        Long last = lastTx.put(p.getUniqueId(), now);
        if (last != null && now - last < 500) { pl.msg(p, "§cThao tác quá nhanh, vui lòng chờ một chút."); return true; }
        return false;
    }

    void note(UUID u, String text) {
        Player p = Bukkit.getPlayer(u);
        if (p != null) pl.msg(p, text); else s.unread.merge(u, 1L, Long::sum);
    }

    boolean blacklisted(ItemStack i) { return s.blacklist.contains(i.getType().name()); }

    void queue(UUID u, ItemStack i) { s.pending.computeIfAbsent(u, k -> new ArrayList<>()).add(i.clone()); }

    /** Trao vật phẩm đang chờ vào túi đồ. Vật phẩm chỉ rời hàng chờ khi chắc chắn có chỗ. */
    int deliver(Player p) {
        List<ItemStack> q = s.pending.get(p.getUniqueId());
        if (q == null || q.isEmpty()) return 0;
        int n = 0;
        Iterator<ItemStack> it = q.iterator();
        while (it.hasNext()) {
            ItemStack i = it.next();
            if (!Util.canFit(p.getInventory(), i)) break;
            p.getInventory().addItem(i.clone());
            it.remove();
            n++;
        }
        if (q.isEmpty()) s.pending.remove(p.getUniqueId());
        if (n > 0) { s.save(); pl.msg(p, "§aĐã nhận §f" + n + " §avật phẩm vào túi đồ."); }
        return n;
    }

    void afterDeliver(Player p) {
        deliver(p);
        if (s.pending.containsKey(p.getUniqueId()))
            pl.msg(p, "§eTúi đồ đầy! Vật phẩm đang chờ nhận, dọn chỗ rồi gõ §f/trade claim§e.");
    }

    void sound(Player p) { p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.2f); }

    /** Ghi thống kê + lịch sử giá. net = tiền người bán thực nhận (sau phí). */
    void record(UUID seller, UUID buyer, ItemStack it, long price, long net, boolean market) {
        String mat = it.getType().name();
        PStats b = s.st(buyer);
        b.spent += price;
        b.purchases++;
        if (seller != null) {
            PStats sp = s.st(seller);
            sp.earned += net;
            sp.sales++;
        }
        long[] a = s.itemStats.computeIfAbsent(mat, k -> new long[3]);
        a[0] += it.getAmount();
        a[1] += price;
        a[2] = Math.max(a[2], price);
        if (market) s.addSale(mat, Util.unit(it, price), it.getAmount());
    }

    // ------------------------------------------------------------------ ĐỊNH GIÁ THỊ TRƯỜNG
    /** {thấp nhất, trung bình, cao nhất, tổng số lượng đang bán} theo đơn giá, hoặc null nếu không có tin. */
    long[] marketStats(Material m) {
        long min = Long.MAX_VALUE, max = 0, sum = 0, n = 0, cnt = 0;
        for (Listing l : s.listings.values()) {
            if (l.item.getType() != m) continue;
            long u = Util.unit(l.item, l.price);
            min = Math.min(min, u);
            max = Math.max(max, u);
            sum += u;
            n++;
            cnt += l.item.getAmount();
        }
        return n == 0 ? null : new long[]{min, sum / n, max, cnt};
    }

    /** Gợi ý giá/đơn vị: ưu tiên trung bình 10 giao dịch gần nhất, không có thì lấy giá trung bình đang rao. */
    long suggest(Material m) {
        List<long[]> sl = s.sales.get(m.name());
        if (sl != null && !sl.isEmpty()) {
            int from = Math.max(0, sl.size() - 10);
            long sum = 0;
            for (int i = from; i < sl.size(); i++) sum += sl.get(i)[0];
            return sum / (sl.size() - from);
        }
        long[] mk = marketStats(m);
        return mk == null ? -1 : mk[1];
    }

    List<String> infoLines(Material m) {
        List<String> o = new ArrayList<>();
        o.add("§6§lBảng giá: §f" + Util.pretty(m));
        long[] mk = marketStats(m);
        if (mk == null) o.add("§7Hiện chưa có tin đăng nào.");
        else {
            o.add("§7Thấp nhất: §a" + fmt(mk[0]) + " §7/đơn vị");
            o.add("§7Trung bình: §e" + fmt(mk[1]) + " §7/đơn vị");
            o.add("§7Cao nhất: §c" + fmt(mk[2]) + " §7/đơn vị");
            o.add("§7Đang bán: §f" + fmt(mk[3]) + " §7vật phẩm");
        }
        List<long[]> sl = s.sales.get(m.name());
        if (sl == null || sl.isEmpty()) o.add("§7Chưa có giao dịch nào.");
        else {
            o.add("§7Giao dịch gần nhất: §f" + fmt(sl.get(sl.size() - 1)[0]) + " §7/đơn vị");
            StringBuilder sb = new StringBuilder();
            for (int i = Math.max(0, sl.size() - 6); i < sl.size(); i++) {
                if (sb.length() > 0) sb.append(" §8→ ");
                sb.append("§f").append(fmt(sl.get(i)[0]));
            }
            o.add("§7Biến động giá: " + sb);
        }
        long sg = suggest(m);
        if (sg > 0) o.add("§aGợi ý giá bán: §e" + fmt(sg) + " " + cur() + " §7/đơn vị");
        return o;
    }

    // ------------------------------------------------------------------ PLAYER MARKET
    void sell(Player p, long price) {
        if (!p.hasPermission("astraxtrade.sell")) { pl.msg(p, "§cBạn không có quyền đăng bán."); return; }
        long min = pl.getConfig().getLong("min-price", 1), max = pl.getConfig().getLong("max-price", 1_000_000_000L);
        if (price < min || price > max) {
            pl.msg(p, "§cGiá phải từ §e" + fmt(min) + "§c đến §e" + fmt(max) + " " + cur() + "§c."); return;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand == null || hand.getType().isAir()) { pl.msg(p, "§cHãy cầm vật phẩm muốn bán trên tay."); return; }
        if (blacklisted(hand)) { pl.msg(p, "§cVật phẩm này bị cấm giao dịch."); return; }
        UUID u = p.getUniqueId();
        long now = System.currentTimeMillis();
        long cd = pl.getConfig().getLong("sell-cooldown-seconds", 3) * 1000L;
        Long ls = lastSell.get(u);
        if (ls != null && now - ls < cd) { pl.msg(p, "§cVui lòng chờ vài giây trước khi đăng tiếp."); return; }
        int limit = pl.getConfig().getInt("max-listings", 10);
        long count = s.listings.values().stream().filter(l -> l.seller.equals(u)).count();
        if (count >= limit && !p.hasPermission("astraxtrade.admin")) {
            pl.msg(p, "§cBạn đã đạt giới hạn §e" + limit + "§c tin đăng."); return;
        }
        Listing l = new Listing();
        l.id = s.nextListing++;
        l.seller = u;
        l.sellerName = p.getName();
        l.item = hand.clone();
        l.price = price;
        l.created = now;
        l.expires = now + pl.getConfig().getLong("listing-duration-hours", 72L) * 3600000L;
        p.getInventory().setItemInMainHand(null); // khóa vật phẩm: rời khỏi túi đồ ngay khi đăng
        s.listings.put(l.id, l);
        lastSell.put(u, now);
        s.log("SELL listing#" + l.id + " " + p.getName() + " " + Util.itemName(l.item) + " price=" + price);
        s.save();
        pl.msg(p, "§aĐã đăng bán §f" + Util.itemName(l.item) + " §avới giá §e" + fmt(price) + " " + cur() + " §7(ID #" + l.id + ")");
        long sg = suggest(l.item.getType());
        if (sg > 0) pl.msg(p, "§7Giá thị trường tham khảo: §e" + fmt(sg) + " §7/đơn vị (≈ §e" + fmt(sg * l.item.getAmount()) + "§7 cho cả stack).");
    }

    void setPrice(Player p, int id, long price) {
        Listing l = s.listings.get(id);
        if (l == null || !l.seller.equals(p.getUniqueId())) { pl.msg(p, "§cKhông tìm thấy tin đăng của bạn với ID này."); return; }
        long min = pl.getConfig().getLong("min-price", 1), max = pl.getConfig().getLong("max-price", 1_000_000_000L);
        if (price < min || price > max) { pl.msg(p, "§cGiá phải từ §e" + fmt(min) + "§c đến §e" + fmt(max) + "§c."); return; }
        long old = l.price;
        l.price = price;
        s.log("SETPRICE listing#" + id + " " + p.getName() + " " + old + " -> " + price);
        s.save();
        pl.msg(p, "§aĐã đổi giá tin #" + id + " thành §e" + fmt(price) + " " + cur());
    }

    void withdraw(Player p, int id) {
        Listing l = s.listings.get(id);
        if (l == null || !l.seller.equals(p.getUniqueId())) { pl.msg(p, "§cTin đăng không còn tồn tại."); pl.gui.mine(p); return; }
        s.listings.remove(id);
        queue(p.getUniqueId(), l.item);
        s.log("WITHDRAW listing#" + id + " " + p.getName());
        s.save();
        pl.msg(p, "§aĐã thu hồi §f" + Util.itemName(l.item) + "§a.");
        afterDeliver(p);
        pl.gui.mine(p);
    }

    void adminRemoveListing(Player admin, int id) {
        Listing l = s.listings.remove(id);
        if (l == null) { pl.msg(admin, "§cTin đăng không còn tồn tại."); pl.gui.market(admin, 0, true); return; }
        queue(l.seller, l.item);
        note(l.seller, "§eTin đăng #" + id + " của bạn đã bị Admin gỡ, vật phẩm được hoàn trả.");
        Player sp = Bukkit.getPlayer(l.seller);
        if (sp != null) afterDeliver(sp);
        s.log("ADMIN-REMOVE listing#" + id + " by " + admin.getName());
        s.save();
        pl.msg(admin, "§aĐã gỡ tin #" + id + " và hoàn trả vật phẩm cho §f" + l.sellerName + "§a.");
        pl.gui.market(admin, 0, true);
    }

    void buyListing(Player p, int id) {
        if (throttle(p)) return;
        Listing l = s.listings.get(id);
        if (l == null) { pl.msg(p, "§cVật phẩm đã được bán hoặc thu hồi."); pl.gui.market(p, 0, false); return; }
        if (!p.hasPermission("astraxtrade.buy")) { pl.msg(p, "§cBạn không có quyền mua."); return; }
        UUID u = p.getUniqueId();
        if (l.seller.equals(u)) { pl.msg(p, "§cKhông thể tự mua hàng của mình."); return; }
        if (l.expires <= System.currentTimeMillis()) { pl.msg(p, "§cTin đăng đã hết hạn."); pl.gui.market(p, 0, false); return; }
        if (l.item == null || l.item.getType().isAir()) { s.listings.remove(id); s.save(); pl.msg(p, "§cTin đăng lỗi, đã bị gỡ."); return; }
        if (bal(u) < l.price) { pl.msg(p, "§cBạn không đủ §e" + cur() + "§c (cần " + fmt(l.price) + ")."); return; }

        s.listings.remove(id); // xóa tin TRƯỚC khi trao đồ -> không thể mua hai lần / nhân đôi
        long fee = fee(l.price), net = l.price - fee;
        add(u, -l.price);
        add(l.seller, net);
        queue(u, l.item);
        String name = Util.itemName(l.item);
        record(l.seller, u, l.item, l.price, net, true);
        s.hist(u, "Mua " + name + " của " + l.sellerName + ": §c-" + fmt(l.price) + " " + cur());
        s.hist(l.seller, "Bán " + name + " cho " + p.getName() + ": §a+" + fmt(net) + " " + cur() + " §8(phí " + fmt(fee) + ")");
        s.log("BUY listing#" + id + " buyer=" + p.getName() + " seller=" + l.sellerName + " " + name + " price=" + l.price + " fee=" + fee);
        s.save();
        pl.msg(p, "§aĐã mua §f" + name + " §avới giá §e" + fmt(l.price) + " " + cur() + "§a.");
        sound(p);
        note(l.seller, "§a" + p.getName() + " đã mua §f" + name + " §a- bạn nhận §e" + fmt(net) + " " + cur() + " §7(phí " + fmt(fee) + ")");
        afterDeliver(p);
        pl.gui.market(p, 0, false);
    }

    // ------------------------------------------------------------------ PREMIUM
    boolean discActive(Premium p) {
        return p.discount > 0 && (p.discountUntil == 0 || System.currentTimeMillis() < p.discountUntil);
    }

    long eff(Premium p) { return discActive(p) ? Math.max(1, p.price * (100 - p.discount) / 100) : p.price; }

    boolean visible(Premium p, boolean admin) {
        return admin || (p.start <= System.currentTimeMillis() && (!p.event || s.event));
    }

    void buyPremium(Player p, int id) {
        if (throttle(p)) return;
        Premium pr = s.premium.get(id);
        if (pr == null) { pl.msg(p, "§cSản phẩm không còn tồn tại."); pl.gui.premium(p, 0, false); return; }
        boolean admin = p.hasPermission("astraxtrade.admin");
        if (!p.hasPermission("astraxtrade.premium")) { pl.msg(p, "§cBạn không có quyền mua hàng Premium."); return; }
        if (!visible(pr, admin)) { pl.msg(p, "§cSản phẩm hiện chưa mở bán."); return; }
        if (pr.stock == 0) { pl.msg(p, "§cSản phẩm đã hết hàng."); pl.gui.premium(p, 0, false); return; }
        UUID u = p.getUniqueId();
        Map<UUID, Integer> bought = s.pbought.computeIfAbsent(id, k -> new HashMap<>());
        if (pr.limit > 0 && bought.getOrDefault(u, 0) >= pr.limit) {
            pl.msg(p, "§cBạn đã đạt giới hạn mua §e" + pr.limit + "§c sản phẩm này."); return;
        }
        long price = eff(pr);
        if (bal(u) < price) { pl.msg(p, "§cBạn không đủ §e" + cur() + "§c (cần " + fmt(price) + ")."); return; }
        if (pr.stock > 0) pr.stock--;
        bought.merge(u, 1, Integer::sum);
        add(u, -price);
        queue(u, pr.item);
        String name = Util.itemName(pr.item);
        record(null, u, pr.item, price, 0, false);
        s.hist(u, "Mua Premium " + name + ": §c-" + fmt(price) + " " + cur());
        s.log("PREMIUM#" + id + " buyer=" + p.getName() + " " + name + " price=" + price);
        s.save();
        pl.msg(p, "§aĐã mua §f" + name + " §avới giá §e" + fmt(price) + " " + cur() + "§a.");
        sound(p);
        afterDeliver(p);
        pl.gui.premium(p, 0, false);
    }

    // ------------------------------------------------------------------ ĐẤU GIÁ
    long minBid(Auction a) {
        if (a.bidder == null) return a.startPrice;
        long inc = Math.max(1, Math.round(a.bid * pl.getConfig().getDouble("auction-min-increment-percent", 5) / 100.0));
        return a.bid + inc;
    }

    void createAuction(Player p, long start, long buyNow, long hours) {
        if (!p.hasPermission("astraxtrade.sell")) { pl.msg(p, "§cBạn không có quyền đăng bán."); return; }
        long min = pl.getConfig().getLong("min-price", 1), max = pl.getConfig().getLong("max-price", 1_000_000_000L);
        if (start < min || start > max) { pl.msg(p, "§cGiá khởi điểm phải từ §e" + fmt(min) + "§c đến §e" + fmt(max) + "§c."); return; }
        if (buyNow != 0 && (buyNow <= start || buyNow > max)) { pl.msg(p, "§cGiá mua ngay phải lớn hơn giá khởi điểm (hoặc 0 = không dùng)."); return; }
        long maxH = pl.getConfig().getLong("auction-max-hours", 72);
        if (hours <= 0) hours = pl.getConfig().getLong("auction-default-hours", 24);
        hours = Math.min(hours, maxH);
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand == null || hand.getType().isAir()) { pl.msg(p, "§cHãy cầm vật phẩm muốn đấu giá trên tay."); return; }
        if (blacklisted(hand)) { pl.msg(p, "§cVật phẩm này bị cấm giao dịch."); return; }
        UUID u = p.getUniqueId();
        long now = System.currentTimeMillis();
        long cd = pl.getConfig().getLong("sell-cooldown-seconds", 3) * 1000L;
        Long ls = lastSell.get(u);
        if (ls != null && now - ls < cd) { pl.msg(p, "§cVui lòng chờ vài giây trước khi đăng tiếp."); return; }
        int limit = pl.getConfig().getInt("auction-max-per-player", 3);
        long count = s.auctions.values().stream().filter(a -> a.seller.equals(u)).count();
        if (count >= limit && !p.hasPermission("astraxtrade.admin")) { pl.msg(p, "§cBạn đã đạt giới hạn §e" + limit + "§c phiên đấu giá."); return; }
        Auction a = new Auction();
        a.id = s.nextAuction++;
        a.seller = u;
        a.sellerName = p.getName();
        a.item = hand.clone();
        a.startPrice = start;
        a.buyNow = buyNow;
        a.created = now;
        a.ends = now + hours * 3600000L;
        p.getInventory().setItemInMainHand(null);
        s.auctions.put(a.id, a);
        lastSell.put(u, now);
        s.alog("CREATE #" + a.id + " seller=" + p.getName() + " " + Util.itemName(a.item) + " start=" + start + " buynow=" + buyNow + " hours=" + hours);
        s.save();
        pl.msg(p, "§aĐã tạo phiên đấu giá #" + a.id + " cho §f" + Util.itemName(a.item) + "§a, khởi điểm §e" + fmt(start) + " " + cur()
                + (buyNow > 0 ? "§a, mua ngay §6" + fmt(buyNow) : "") + "§a, kéo dài §f" + hours + "h§a.");
    }

    void bid(Player p, int id, long amount) {
        if (throttle(p)) return;
        Auction a = s.auctions.get(id);
        if (a == null || a.ends <= System.currentTimeMillis()) { pl.msg(p, "§cPhiên đấu giá không còn hoạt động."); pl.gui.auctions(p, 0); return; }
        if (!p.hasPermission("astraxtrade.buy")) { pl.msg(p, "§cBạn không có quyền đấu giá."); return; }
        UUID u = p.getUniqueId();
        if (a.seller.equals(u)) { pl.msg(p, "§cBạn không thể trả giá phiên của chính mình."); return; }
        boolean instant = a.buyNow > 0 && amount >= a.buyNow;
        if (instant) amount = a.buyNow;
        else if (amount < minBid(a)) { pl.msg(p, "§cGiá tối thiểu hiện tại là §e" + fmt(minBid(a)) + " " + cur() + "§c."); return; }
        long avail = bal(u) + (u.equals(a.bidder) ? a.bid : 0);
        if (avail < amount) { pl.msg(p, "§cBạn không đủ §e" + cur() + "§c (cần " + fmt(amount) + ")."); return; }

        UUID prev = a.bidder;
        long prevBid = a.bid;
        if (prev != null) { // hoàn tiền người dẫn đầu cũ
            add(prev, prevBid);
            if (!prev.equals(u)) note(prev, "§eBạn đã bị trả giá cao hơn ở phiên #" + id + ", đã hoàn §e" + fmt(prevBid) + " " + cur() + "§e.");
        }
        add(u, -amount); // giữ tiền (escrow) của người dẫn đầu mới
        a.bidder = u;
        a.bidderName = p.getName();
        a.bid = amount;
        a.bids++;
        s.alog("BID #" + id + " " + p.getName() + " amount=" + amount + (instant ? " (BUY NOW)" : ""));
        note(a.seller, "§a" + p.getName() + " trả giá §e" + fmt(amount) + " " + cur() + " §acho phiên đấu giá #" + id + ".");

        if (instant) {
            finish(a);
            s.save();
            pl.gui.auctions(p, 0);
            return;
        }
        long now = System.currentTimeMillis();
        long window = pl.getConfig().getLong("auction-anti-snipe-seconds", 30) * 1000L;
        if (a.ends - now < window) {
            a.ends = now + pl.getConfig().getLong("auction-extend-seconds", 30) * 1000L;
            pl.msg(p, "§7Phiên đấu giá được gia hạn thêm một chút vì có người trả giá sát giờ.");
        }
        s.save();
        pl.msg(p, "§aBạn đang dẫn đầu phiên #" + id + " với §e" + fmt(amount) + " " + cur() + "§a.");
        pl.gui.auctionView(p, id);
    }

    /** Kết thúc phiên: trao vật phẩm + tiền. Người gọi phải tự gọi s.save(). */
    void finish(Auction a) {
        s.auctions.remove(a.id);
        String name = Util.itemName(a.item);
        if (a.bidder == null) {
            queue(a.seller, a.item);
            note(a.seller, "§eĐấu giá #" + a.id + " kết thúc không có người trả giá, §f" + name + " §eđược hoàn trả.");
            s.alog("END #" + a.id + " no bids, item returned to " + a.sellerName);
        } else {
            long fee = fee(a.bid), net = a.bid - fee;
            add(a.seller, net);
            queue(a.bidder, a.item);
            record(a.seller, a.bidder, a.item, a.bid, net, true);
            s.hist(a.bidder, "Thắng đấu giá " + name + " của " + a.sellerName + ": §c-" + fmt(a.bid) + " " + cur());
            s.hist(a.seller, "Đấu giá " + name + " cho " + a.bidderName + ": §a+" + fmt(net) + " " + cur() + " §8(phí " + fmt(fee) + ")");
            note(a.bidder, "§aBạn đã thắng đấu giá #" + a.id + ": §f" + name + " §avới giá §e" + fmt(a.bid) + " " + cur() + "§a.");
            note(a.seller, "§aĐấu giá #" + a.id + " kết thúc: §f" + name + " §abán cho §f" + a.bidderName + " §a- bạn nhận §e" + fmt(net) + " " + cur() + "§a.");
            s.alog("END #" + a.id + " winner=" + a.bidderName + " price=" + a.bid + " fee=" + fee + " seller=" + a.sellerName);
        }
        Player sp = Bukkit.getPlayer(a.seller);
        if (sp != null) afterDeliver(sp);
        if (a.bidder != null) {
            Player w = Bukkit.getPlayer(a.bidder);
            if (w != null) afterDeliver(w);
        }
    }

    boolean checkAuctions() {
        long now = System.currentTimeMillis();
        boolean any = false;
        for (Auction a : new ArrayList<>(s.auctions.values())) {
            if (a.ends <= now) { finish(a); any = true; }
        }
        return any;
    }

    void cancelAuction(CommandSender who, int id, boolean admin) {
        Auction a = s.auctions.get(id);
        if (a == null) { pl.msg(who, "§cKhông tìm thấy phiên đấu giá."); return; }
        if (!admin) {
            if (!(who instanceof Player p) || !a.seller.equals(p.getUniqueId())) { pl.msg(who, "§cĐây không phải phiên của bạn."); return; }
            if (a.bids > 0) { pl.msg(who, "§cPhiên đã có người trả giá, không thể hủy."); return; }
        }
        if (a.bidder != null) {
            add(a.bidder, a.bid);
            note(a.bidder, "§ePhiên đấu giá #" + id + " bị hủy, đã hoàn §e" + fmt(a.bid) + " " + cur() + "§e.");
        }
        s.auctions.remove(id);
        queue(a.seller, a.item);
        s.alog("CANCEL #" + id + " by " + who.getName());
        s.save();
        pl.msg(who, "§aĐã hủy phiên đấu giá #" + id + ", vật phẩm hoàn trả cho người bán.");
        Player sp = Bukkit.getPlayer(a.seller);
        if (sp != null) afterDeliver(sp);
        if (who instanceof Player p2) pl.gui.auctions(p2, 0);
    }
}
