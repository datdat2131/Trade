package vn.astraxtrade;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * AstraxTrade V2 - Ultimate Economy System cho AstraxBoxMine.
 * Market + Premium + Auction + Wallet + Security + Statistics. Tiền tệ: Avast (ví nội bộ).
 */
public final class AstraxTrade extends JavaPlugin implements Listener {

    static AstraxTrade inst;
    Store store;
    Trading trading;
    Earn earn;
    Exchange exchange;
    AdminGui adminGui;
    Gui gui;
    String prefix = "§9§lASTRAX §8» §r";
    final Map<UUID, Session> sessions = new HashMap<>();

    @Override
    public void onEnable() {
        inst = this;
        saveDefaultConfig();
        loadPrefix();
        store = new Store(this);
        store.load();
        trading = new Trading(this);
        earn = new Earn(this);
        gui = new Gui(this);
        exchange = new Exchange(this);
        adminGui = new AdminGui(this);

        Bukkit.getPluginManager().registerEvents(gui, this);
        Bukkit.getPluginManager().registerEvents(earn, this);
        Bukkit.getPluginManager().registerEvents(exchange, this);
        Bukkit.getPluginManager().registerEvents(adminGui, this);
        Bukkit.getPluginManager().registerEvents(this, this);

        Cmd cmd = new Cmd(this);
        for (String name : new String[]{"trade", "tradeadmin"}) {
            if (getCommand(name) != null) {
                getCommand(name).setExecutor(cmd);
                getCommand(name).setTabCompleter(cmd);
            }
        }
        Bukkit.getScheduler().runTaskTimer(this, this::tick, 100L, 100L);
        Bukkit.getScheduler().runTaskTimer(this, earn::minute, 1200L, 1200L);
        getLogger().info("AstraxTrade V2 đã bật. Market: " + store.listings.size() + ", Premium: " + store.premium.size()
                + ", Auction: " + store.auctions.size());
    }

    @Override
    public void onDisable() {
        if (store != null) store.save();
    }

    void loadPrefix() {
        prefix = ChatColor.translateAlternateColorCodes('&', getConfig().getString("prefix", "&9[AstraxTrade] &r"));
    }

    void msg(CommandSender s, String t) { s.sendMessage(prefix + t); }

    Session ses(Player p) { return sessions.computeIfAbsent(p.getUniqueId(), k -> new Session()); }

    // ------------------------------------------------------------------ API VÍ AVAST (plugin khác có thể gọi)
    public static long getBalance(UUID u) { return inst.trading.bal(u); }

    /** Avast Premium (tiền mua bằng tiền thật). */
    public static long getPremiumBalance(UUID u) { return inst.trading.bal(u, Cur.PREMIUM); }

    public static void depositPremium(UUID u, long amount) { inst.trading.add(u, Cur.PREMIUM, amount); inst.store.save(); }

    public static boolean withdrawPremium(UUID u, long amount) {
        if (inst.trading.bal(u, Cur.PREMIUM) < amount) return false;
        inst.trading.add(u, Cur.PREMIUM, -amount);
        inst.store.save();
        return true;
    }

    public static void deposit(UUID u, long amount) { inst.trading.add(u, amount); inst.store.save(); }

    public static boolean withdraw(UUID u, long amount) {
        if (inst.trading.bal(u) < amount) return false;
        inst.trading.add(u, -amount);
        inst.store.save();
        return true;
    }

    // ------------------------------------------------------------------ TÁC VỤ ĐỊNH KỲ (5 giây)
    void tick() {
        long now = System.currentTimeMillis();
        boolean ch = false;
        Iterator<Listing> it = store.listings.values().iterator();
        while (it.hasNext()) {
            Listing l = it.next();
            if (l.expires <= now) {
                it.remove();
                trading.queue(l.seller, l.item);
                trading.note(l.seller, "§eTin đăng #" + l.id + " đã hết hạn, vật phẩm được hoàn trả.");
                store.log("EXPIRE listing#" + l.id + " seller=" + l.sellerName);
                ch = true;
            }
        }
        if (trading.checkAuctions()) ch = true;
        if (ch || store.dirty) store.save();
        for (Player p : Bukkit.getOnlinePlayers()) trading.deliver(p);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (!p.isOnline()) return;
            trading.deliver(p); // phục hồi vật phẩm còn dang dở sau khi server restart / offline
            if (store.pending.containsKey(p.getUniqueId()))
                msg(p, "§eBạn có vật phẩm đang chờ nhận. Dọn túi đồ rồi gõ §f/trade claim§e.");
            if (earn.dailyReady(p.getUniqueId()))
                msg(p, "§a★ Bạn có thưởng điểm danh hôm nay! Gõ §f/trade daily §ahoặc mở §f/trade §a→ Kiếm Avast.");
            Long n = store.unread.remove(p.getUniqueId());
            if (n != null && n > 0) {
                msg(p, "§aBạn có §f" + n + " §athông báo giao dịch mới khi offline. Gõ §f/trade history§a để xem.");
                store.save();
            }
        }, 40L);
    }
}
