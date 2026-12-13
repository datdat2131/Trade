package vn.astraxtrade;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/** Toàn bộ dữ liệu của plugin (data.yml) + nhật ký giao dịch (transactions.log). */
final class Store {
    final AstraxTrade pl;
    final File file, logFile;

    int nextListing = 1, nextPremium = 1, nextAuction = 1;
    boolean event = false;

    final Map<Integer, Listing> listings = new LinkedHashMap<>();
    final Map<Integer, Premium> premium = new LinkedHashMap<>();
    final Map<Integer, Auction> auctions = new LinkedHashMap<>();
    final Map<UUID, Long> balances = new HashMap<>();
    final Map<UUID, Long> pbalances = new HashMap<>();   // Avast Premium
    final Map<UUID, List<String>> history = new HashMap<>();
    /** Vật phẩm đã thanh toán nhưng chưa vào túi đồ (đầy túi / offline / server restart). */
    final Map<UUID, List<ItemStack>> pending = new HashMap<>();
    final Map<UUID, PStats> stats = new HashMap<>();
    final Map<String, long[]> itemStats = new HashMap<>();      // MATERIAL -> {số lượng mua, tổng giá trị, giá cao nhất}
    final Map<String, List<long[]>> sales = new HashMap<>();    // MATERIAL -> {đơn giá, số lượng, thời gian}
    final Map<Integer, Map<UUID, Integer>> pbought = new HashMap<>();
    final Map<UUID, Long> unread = new HashMap<>();
    final Set<String> blacklist = new TreeSet<>();
    final List<String> auctionLog = new ArrayList<>();
    final Map<UUID, EarnData> earn = new HashMap<>();
    final Map<String, PromoCode> codes = new HashMap<>();

    // ---- cài đặt do Admin chỉnh bằng GUI/lệnh (ghi đè config.yml)
    /** Vật phẩm đào được có thể đổi lấy Avast: MATERIAL -> giá mỗi cái. */
    final Map<String, Long> exchange = new java.util.TreeMap<>();
    /** Nhiệm vụ do Admin chỉnh: TYPE -> {số lượng, thưởng}. Không có thì dùng config.yml. */
    final Map<String, long[]> questDefs = new HashMap<>();
    int questPerDay = -1;               // -1 = dùng config
    long questBonusOverride = -1;       // -1 = dùng config
    /** Hệ số nhân Avast: GLOBAL, DAILY, PLAYTIME, MOBS, QUESTS, EXCHANGE (mặc định 1.0). */
    final Map<String, Double> mult = new HashMap<>();
    long multUntil = 0;                 // thời điểm hết hạn của hệ số GLOBAL (0 = vô thời hạn)
    /** true khi có thay đổi nhỏ chưa lưu (thưởng săn quái...); tick định kỳ sẽ lưu. */
    boolean dirty = false;

    void touch() { dirty = true; }

    Store(AstraxTrade pl) {
        this.pl = pl;
        pl.getDataFolder().mkdirs();
        file = new File(pl.getDataFolder(), "data.yml");
        logFile = new File(pl.getDataFolder(), "transactions.log");
    }

    PStats st(UUID u) { return stats.computeIfAbsent(u, k -> new PStats()); }

    void hist(UUID u, String line) {
        List<String> l = history.computeIfAbsent(u, k -> new ArrayList<>());
        l.add("§8" + Util.shortStamp() + " §7" + line);
        while (l.size() > 60) l.remove(0);
    }

    void addSale(String mat, long unit, int qty) {
        List<long[]> l = sales.computeIfAbsent(mat, k -> new ArrayList<>());
        l.add(new long[]{unit, qty, System.currentTimeMillis()});
        while (l.size() > 60) l.remove(0);
    }

    void log(String line) {
        try {
            Files.writeString(logFile.toPath(), Util.stamp() + " " + line + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) { pl.getLogger().warning("Không ghi được transactions.log: " + e); }
    }

    void alog(String line) {
        auctionLog.add(Util.stamp() + " " + line);
        while (auctionLog.size() > 200) auctionLog.remove(0);
        log("AUCTION " + line);
    }

    // ------------------------------------------------------------------ LOAD
    void load() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        nextListing = y.getInt("next.listing", 1);
        nextPremium = y.getInt("next.premium", 1);
        nextAuction = y.getInt("next.auction", 1);
        event = y.getBoolean("event", false);
        blacklist.addAll(y.getStringList("blacklist"));
        auctionLog.addAll(y.getStringList("auction-log"));

        ConfigurationSection s = y.getConfigurationSection("balances");
        if (s != null) for (String k : s.getKeys(false)) balances.put(UUID.fromString(k), s.getLong(k));

        s = y.getConfigurationSection("pbalances");
        if (s != null) for (String k : s.getKeys(false)) pbalances.put(UUID.fromString(k), s.getLong(k));

        s = y.getConfigurationSection("unread");
        if (s != null) for (String k : s.getKeys(false)) unread.put(UUID.fromString(k), s.getLong(k));

        s = y.getConfigurationSection("listings");
        if (s != null) for (String k : s.getKeys(false)) {
            try {
                ConfigurationSection c = s.getConfigurationSection(k);
                Listing l = new Listing();
                l.id = Integer.parseInt(k);
                l.seller = UUID.fromString(c.getString("seller"));
                l.sellerName = c.getString("seller-name", "?");
                l.price = c.getLong("price");
                l.created = c.getLong("created");
                l.expires = c.getLong("expires");
                l.item = Util.dec(c.getString("item"));
                l.cur = Cur.of(c.getString("currency", "AVAST"));
                listings.put(l.id, l);
            } catch (Exception e) { pl.getLogger().warning("Bỏ qua listing lỗi " + k + ": " + e); }
        }

        s = y.getConfigurationSection("premium");
        if (s != null) for (String k : s.getKeys(false)) {
            try {
                ConfigurationSection c = s.getConfigurationSection(k);
                Premium p = new Premium();
                p.id = Integer.parseInt(k);
                p.item = Util.dec(c.getString("item"));
                p.price = c.getLong("price");
                Rarity r = Rarity.of(c.getString("rarity", "PREMIUM"));
                p.rarity = r == null ? Rarity.PREMIUM : r;
                Category ct = Category.of(c.getString("category", "WEAPONS"));
                p.cat = ct == null ? Category.WEAPONS : ct;
                p.stock = c.getInt("stock", -1);
                p.start = c.getLong("start", 0);
                p.discount = c.getInt("discount", 0);
                p.discountUntil = c.getLong("discount-until", 0);
                p.limit = c.getInt("limit", 0);
                p.event = c.getBoolean("event", false);
                p.cur = Cur.of(c.getString("currency", "AVAST"));
                premium.put(p.id, p);
            } catch (Exception e) { pl.getLogger().warning("Bỏ qua premium lỗi " + k + ": " + e); }
        }

        s = y.getConfigurationSection("auctions");
        if (s != null) for (String k : s.getKeys(false)) {
            try {
                ConfigurationSection c = s.getConfigurationSection(k);
                Auction a = new Auction();
                a.id = Integer.parseInt(k);
                a.seller = UUID.fromString(c.getString("seller"));
                a.sellerName = c.getString("seller-name", "?");
                a.item = Util.dec(c.getString("item"));
                a.startPrice = c.getLong("start-price");
                a.buyNow = c.getLong("buy-now");
                a.bid = c.getLong("bid");
                String b = c.getString("bidder");
                a.bidder = b == null ? null : UUID.fromString(b);
                a.bidderName = c.getString("bidder-name");
                a.bids = c.getInt("bids");
                a.created = c.getLong("created");
                a.ends = c.getLong("ends");
                a.cur = Cur.of(c.getString("currency", "AVAST"));
                auctions.put(a.id, a);
            } catch (Exception e) { pl.getLogger().warning("Bỏ qua auction lỗi " + k + ": " + e); }
        }

        s = y.getConfigurationSection("history");
        if (s != null) for (String k : s.getKeys(false)) history.put(UUID.fromString(k), new ArrayList<>(s.getStringList(k)));

        s = y.getConfigurationSection("pending");
        if (s != null) for (String k : s.getKeys(false)) {
            List<ItemStack> list = new ArrayList<>();
            for (String str : s.getStringList(k)) {
                try { list.add(Util.dec(str)); } catch (Exception e) { pl.getLogger().warning("Item chờ nhận lỗi: " + e); }
            }
            if (!list.isEmpty()) pending.put(UUID.fromString(k), list);
        }

        s = y.getConfigurationSection("stats");
        if (s != null) for (String k : s.getKeys(false)) {
            ConfigurationSection c = s.getConfigurationSection(k);
            PStats p = new PStats();
            p.earned = c.getLong("earned");
            p.spent = c.getLong("spent");
            p.sales = c.getInt("sales");
            p.purchases = c.getInt("purchases");
            p.pEarned = c.getLong("p-earned");
            p.pSpent = c.getLong("p-spent");
            stats.put(UUID.fromString(k), p);
        }

        s = y.getConfigurationSection("itemstats");
        if (s != null) for (String k : s.getKeys(false)) {
            ConfigurationSection c = s.getConfigurationSection(k);
            itemStats.put(k, new long[]{c.getLong("count"), c.getLong("volume"), c.getLong("max")});
        }

        s = y.getConfigurationSection("sales");
        if (s != null) for (String k : s.getKeys(false)) {
            List<long[]> l = new ArrayList<>();
            for (String str : s.getStringList(k)) {
                try {
                    String[] p = str.split(":");
                    l.add(new long[]{Long.parseLong(p[0]), Long.parseLong(p[1]), Long.parseLong(p[2])});
                } catch (Exception ignored) { }
            }
            sales.put(k, l);
        }

        s = y.getConfigurationSection("pbought");
        if (s != null) for (String k : s.getKeys(false)) {
            ConfigurationSection c = s.getConfigurationSection(k);
            Map<UUID, Integer> m = new HashMap<>();
            for (String u : c.getKeys(false)) m.put(UUID.fromString(u), c.getInt(u));
            pbought.put(Integer.parseInt(k), m);
        }

        s = y.getConfigurationSection("earn");
        if (s != null) for (String k : s.getKeys(false)) {
            ConfigurationSection c = s.getConfigurationSection(k);
            EarnData d = new EarnData();
            d.lastDaily = c.getLong("last-daily", -1);
            d.streak = c.getInt("streak");
            d.dayKey = c.getLong("day", -1);
            d.playMin = c.getInt("play-min");
            d.playRewards = c.getInt("play-rewards");
            d.mobEarned = c.getLong("mob-earned");
            d.exchangeEarned = c.getLong("exchange-earned");
            d.questBonus = c.getBoolean("quest-bonus");
            for (String q : c.getStringList("quests")) {
                try { d.quests.add(Quest.decode(q)); } catch (Exception ignored) { }
            }
            earn.put(UUID.fromString(k), d);
        }

        s = y.getConfigurationSection("exchange");
        if (s != null) for (String k : s.getKeys(false)) exchange.put(k, s.getLong(k));

        s = y.getConfigurationSection("quest-defs");
        if (s != null) for (String k : s.getKeys(false)) {
            ConfigurationSection c = s.getConfigurationSection(k);
            questDefs.put(k, new long[]{c.getLong("amount"), c.getLong("reward")});
        }
        questPerDay = y.getInt("quest-per-day", -1);
        questBonusOverride = y.getLong("quest-bonus", -1);

        s = y.getConfigurationSection("mult");
        if (s != null) for (String k : s.getKeys(false)) mult.put(k, s.getDouble(k, 1.0));
        multUntil = y.getLong("mult-until", 0);

        s = y.getConfigurationSection("codes");
        if (s != null) for (String k : s.getKeys(false)) {
            ConfigurationSection c = s.getConfigurationSection(k);
            PromoCode pc = new PromoCode();
            pc.name = k;
            pc.amount = c.getLong("amount");
            pc.maxUses = c.getInt("max-uses");
            for (String u : c.getStringList("used")) pc.used.add(UUID.fromString(u));
            codes.put(k, pc);
        }
    }

    // ------------------------------------------------------------------ SAVE
    void save() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("next.listing", nextListing);
        y.set("next.premium", nextPremium);
        y.set("next.auction", nextAuction);
        y.set("event", event);
        y.set("blacklist", new ArrayList<>(blacklist));
        y.set("auction-log", auctionLog);

        for (Map.Entry<UUID, Long> e : balances.entrySet()) y.set("balances." + e.getKey(), e.getValue());
        for (Map.Entry<UUID, Long> e : pbalances.entrySet()) y.set("pbalances." + e.getKey(), e.getValue());
        for (Map.Entry<UUID, Long> e : unread.entrySet()) y.set("unread." + e.getKey(), e.getValue());

        for (Listing l : listings.values()) {
            String b = "listings." + l.id + ".";
            y.set(b + "seller", l.seller.toString());
            y.set(b + "seller-name", l.sellerName);
            y.set(b + "price", l.price);
            y.set(b + "created", l.created);
            y.set(b + "expires", l.expires);
            y.set(b + "item", Util.enc(l.item));
            y.set(b + "currency", l.cur.name());
        }
        for (Premium p : premium.values()) {
            String b = "premium." + p.id + ".";
            y.set(b + "item", Util.enc(p.item));
            y.set(b + "price", p.price);
            y.set(b + "rarity", p.rarity.name());
            y.set(b + "category", p.cat.name());
            y.set(b + "stock", p.stock);
            y.set(b + "start", p.start);
            y.set(b + "discount", p.discount);
            y.set(b + "discount-until", p.discountUntil);
            y.set(b + "limit", p.limit);
            y.set(b + "event", p.event);
            y.set(b + "currency", p.cur.name());
        }
        for (Auction a : auctions.values()) {
            String b = "auctions." + a.id + ".";
            y.set(b + "seller", a.seller.toString());
            y.set(b + "seller-name", a.sellerName);
            y.set(b + "item", Util.enc(a.item));
            y.set(b + "start-price", a.startPrice);
            y.set(b + "buy-now", a.buyNow);
            y.set(b + "bid", a.bid);
            y.set(b + "bidder", a.bidder == null ? null : a.bidder.toString());
            y.set(b + "bidder-name", a.bidderName);
            y.set(b + "bids", a.bids);
            y.set(b + "created", a.created);
            y.set(b + "ends", a.ends);
            y.set(b + "currency", a.cur.name());
        }
        for (Map.Entry<UUID, List<String>> e : history.entrySet()) y.set("history." + e.getKey(), e.getValue());
        for (Map.Entry<UUID, List<ItemStack>> e : pending.entrySet())
            y.set("pending." + e.getKey(), e.getValue().stream().map(Util::enc).collect(Collectors.toList()));
        for (Map.Entry<UUID, PStats> e : stats.entrySet()) {
            String b = "stats." + e.getKey() + ".";
            y.set(b + "earned", e.getValue().earned);
            y.set(b + "spent", e.getValue().spent);
            y.set(b + "sales", e.getValue().sales);
            y.set(b + "purchases", e.getValue().purchases);
            y.set(b + "p-earned", e.getValue().pEarned);
            y.set(b + "p-spent", e.getValue().pSpent);
        }
        for (Map.Entry<String, long[]> e : itemStats.entrySet()) {
            String b = "itemstats." + e.getKey() + ".";
            y.set(b + "count", e.getValue()[0]);
            y.set(b + "volume", e.getValue()[1]);
            y.set(b + "max", e.getValue()[2]);
        }
        for (Map.Entry<String, List<long[]>> e : sales.entrySet())
            y.set("sales." + e.getKey(), e.getValue().stream()
                    .map(a -> a[0] + ":" + a[1] + ":" + a[2]).collect(Collectors.toList()));
        for (Map.Entry<Integer, Map<UUID, Integer>> e : pbought.entrySet())
            for (Map.Entry<UUID, Integer> u : e.getValue().entrySet())
                y.set("pbought." + e.getKey() + "." + u.getKey(), u.getValue());

        for (Map.Entry<UUID, EarnData> e : earn.entrySet()) {
            String b = "earn." + e.getKey() + ".";
            EarnData d = e.getValue();
            y.set(b + "last-daily", d.lastDaily);
            y.set(b + "streak", d.streak);
            y.set(b + "day", d.dayKey);
            y.set(b + "play-min", d.playMin);
            y.set(b + "play-rewards", d.playRewards);
            y.set(b + "mob-earned", d.mobEarned);
            y.set(b + "exchange-earned", d.exchangeEarned);
            y.set(b + "quest-bonus", d.questBonus);
            y.set(b + "quests", d.quests.stream().map(Quest::encode).collect(Collectors.toList()));
        }
        for (Map.Entry<String, Long> e : exchange.entrySet()) y.set("exchange." + e.getKey(), e.getValue());
        for (Map.Entry<String, long[]> e : questDefs.entrySet()) {
            y.set("quest-defs." + e.getKey() + ".amount", e.getValue()[0]);
            y.set("quest-defs." + e.getKey() + ".reward", e.getValue()[1]);
        }
        y.set("quest-per-day", questPerDay);
        y.set("quest-bonus", questBonusOverride);
        for (Map.Entry<String, Double> e : mult.entrySet()) y.set("mult." + e.getKey(), e.getValue());
        y.set("mult-until", multUntil);
        for (PromoCode pc : codes.values()) {
            String b = "codes." + pc.name + ".";
            y.set(b + "amount", pc.amount);
            y.set(b + "max-uses", pc.maxUses);
            y.set(b + "used", pc.used.stream().map(UUID::toString).collect(Collectors.toList()));
        }
        dirty = false;

        try {
            // ghi file tạm rồi đổi tên: tránh hỏng data.yml nếu server sập giữa chừng
            File tmp = new File(pl.getDataFolder(), "data.yml.tmp");
            y.save(tmp);
            Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) { pl.getLogger().severe("Không lưu được data.yml: " + ex); }
    }
}
