package vn.astraxtrade;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import static vn.astraxtrade.Util.fmt;

/** Cách kiếm Avast miễn phí: nhiệm vụ hằng ngày, điểm danh, thưởng online, săn quái, mã quà tặng. */
final class Earn implements Listener {
    final AstraxTrade pl;
    final Store s;
    final Trading t;
    private final Map<UUID, String> lastPos = new HashMap<>();

    Earn(AstraxTrade pl) { this.pl = pl; this.s = pl.store; this.t = pl.trading; }

    long cfg(String path, long def) { return pl.getConfig().getLong(path, def); }

    boolean on(String key) { return pl.getConfig().getBoolean("earn." + key + ".enabled", true); }

    boolean questsOn() { return pl.getConfig().getBoolean("quests.enabled", true); }

    long today() { return LocalDate.now().toEpochDay(); }

    // ------------------------------------------------------------------ CÀI ĐẶT DO ADMIN CHỈNH
    static final String[] QUEST_TYPES = {"KILL_MOBS", "MINE_ORES", "PLAY_MINUTES", "MARKET_SELL", "MARKET_BUY"};
    static final String[] MULT_KEYS = {"GLOBAL", "DAILY", "PLAYTIME", "MOBS", "QUESTS", "EXCHANGE"};

    /** {số lượng, thưởng} của một loại nhiệm vụ: ưu tiên cài đặt của Admin, không có thì lấy config.yml. */
    long[] questDef(String type) {
        long[] o = s.questDefs.get(type);
        if (o != null) return o;
        return new long[]{cfg("quests.types." + type + ".amount", 0), cfg("quests.types." + type + ".reward", 0)};
    }

    int perDay() {
        int v = s.questPerDay >= 0 ? s.questPerDay : (int) cfg("quests.per-day", 3);
        return Math.max(1, Math.min(4, v));
    }

    long bonusAmt() { return s.questBonusOverride >= 0 ? s.questBonusOverride : cfg("quests.completion-bonus", 100); }

    /** Tạo lại nhiệm vụ hôm nay cho mọi người (sau khi Admin sửa nhiệm vụ). Tiến độ cũ bị xóa. */
    void regenAll() {
        long day = today();
        for (Map.Entry<UUID, EarnData> e : s.earn.entrySet()) generateQuests(e.getKey(), e.getValue(), day);
        s.save();
    }

    // ---- hệ số nhân Avast
    boolean globalActive() { return s.multUntil == 0 || System.currentTimeMillis() < s.multUntil; }

    /** Hệ số thực tế của một nguồn = hệ số riêng × hệ số toàn bộ (nếu còn hạn). */
    double mult(String src) {
        double m = s.mult.getOrDefault(src, 1.0);
        if (globalActive()) m *= s.mult.getOrDefault("GLOBAL", 1.0);
        return m;
    }

    /** Áp hệ số nhân lên phần thưởng gốc. */
    long scale(String src, long base) { return base <= 0 ? 0 : Math.max(1, Math.round(base * mult(src))); }

    static String fmtMult(double m) { return String.format(java.util.Locale.US, "%.1f", m); }

    /** Hậu tố " (x2.0)" khi nguồn đang được nhân. */
    String tag(String src) {
        double m = mult(src);
        return Math.abs(m - 1.0) < 0.001 ? "" : " §d(x" + fmtMult(m) + ")";
    }

    List<String> bannerLines() {
        List<String> o = new ArrayList<>();
        double g = s.mult.getOrDefault("GLOBAL", 1.0);
        if (globalActive() && Math.abs(g - 1.0) > 0.001)
            o.add("§d§l⚡ Nhân Avast x" + fmtMult(g) + (s.multUntil > 0 ? " §7(còn " + Util.left(s.multUntil) + ")" : ""));
        return o;
    }

    /** Lấy dữ liệu của người chơi; sang ngày mới thì tự reset bộ đếm và tạo nhiệm vụ mới. */
    EarnData data(UUID u) {
        EarnData d = s.earn.computeIfAbsent(u, k -> new EarnData());
        long day = today();
        if (d.dayKey != day) {
            d.dayKey = day;
            d.playRewards = 0;
            d.mobEarned = 0;
            d.exchangeEarned = 0;
            d.playMin = 0;
            generateQuests(u, d, day);
            s.touch();
        }
        return d;
    }

    // ------------------------------------------------------------------ NHIỆM VỤ HẰNG NGÀY
    /** Mỗi ngày mỗi người nhận ngẫu nhiên N nhiệm vụ khác loại nhau (cố định trong ngày). */
    void generateQuests(UUID u, EarnData d, long day) {
        d.quests.clear();
        d.questBonus = false;
        List<String> pool = new ArrayList<>();
        for (String k : QUEST_TYPES) if (questDef(k)[0] > 0) pool.add(k);
        Collections.shuffle(pool, new Random(day * 1000003L ^ u.hashCode()));
        int n = perDay();
        for (int i = 0; i < Math.min(n, pool.size()); i++) {
            long[] def = questDef(pool.get(i));
            d.quests.add(new Quest(pool.get(i), def[0], def[1]));
        }
    }

    static String questLabel(Quest q) {
        String n = fmt(q.amount);
        switch (q.type) {
            case "KILL_MOBS": return "Hạ " + n + " quái vật";
            case "MINE_ORES": return "Đào " + n + " quặng";
            case "PLAY_MINUTES": return "Online " + n + " phút (phải di chuyển)";
            case "MARKET_SELL": return "Đăng bán " + n + " vật phẩm (Market / Đấu giá)";
            case "MARKET_BUY": return "Mua " + n + " vật phẩm trên Market";
            default: return q.type + " x" + n;
        }
    }

    /** Cộng tiến độ cho mọi nhiệm vụ cùng loại; hoàn thành thì tự trả thưởng. */
    void progress(Player p, String type, long n) {
        if (!questsOn()) return;
        UUID u = p.getUniqueId();
        EarnData d = data(u);
        boolean changed = false;
        for (Quest q : d.quests) {
            if (q.claimed || !q.type.equals(type)) continue;
            q.progress = Math.min(q.amount, q.progress + n);
            changed = true;
            if (q.progress >= q.amount) {
                q.claimed = true;
                long rw = scale("QUESTS", q.reward);
                t.add(u, rw);
                s.hist(u, "Nhiệm vụ \"" + questLabel(q) + "\": §a+" + fmt(rw) + " " + t.cur());
                s.log("QUEST " + p.getName() + " " + q.type + " +" + rw);
                s.save();
                pl.msg(p, "§a✔ Hoàn thành nhiệm vụ §f" + questLabel(q) + " §8» " + t.money(Cur.AVAST, rw) + tag("QUESTS"));
                t.sound(p);
                checkBonus(p, d);
                changed = false;
            }
        }
        if (changed) s.touch();
    }

    void checkBonus(Player p, EarnData d) {
        if (d.questBonus || d.quests.isEmpty()) return;
        for (Quest q : d.quests) if (!q.claimed) return;
        d.questBonus = true;
        long bonus = scale("QUESTS", bonusAmt());
        t.add(p.getUniqueId(), bonus);
        s.hist(p.getUniqueId(), "Hoàn thành mọi nhiệm vụ hôm nay: §a+" + fmt(bonus) + " " + t.cur());
        s.log("QUEST-BONUS " + p.getName() + " +" + bonus);
        s.save();
        pl.msg(p, "§6§l★ Hoàn thành TẤT CẢ nhiệm vụ hôm nay! §7Thưởng thêm " + t.money(Cur.AVAST, bonus));
        t.sound(p);
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        String n = e.getBlock().getType().name();
        if (n.endsWith("_ORE") || n.equals("ANCIENT_DEBRIS")) progress(e.getPlayer(), "MINE_ORES", 1);
    }

    // ------------------------------------------------------------------ ĐIỂM DANH
    /** Chuỗi ngày hiện tại (về 0 nếu đã bỏ lỡ một ngày). */
    int streakNow(EarnData d) {
        long day = today();
        return (d.lastDaily == day || d.lastDaily == day - 1) ? d.streak : 0;
    }

    long dailyReward(int streak) {
        long base = cfg("earn.daily.base", 100), bonus = cfg("earn.daily.streak-bonus", 20);
        int max = (int) cfg("earn.daily.max-streak", 7);
        return base + bonus * (Math.max(1, Math.min(streak, max)) - 1);
    }

    boolean dailyReady(UUID u) { return on("daily") && data(u).lastDaily != today(); }

    void claimDaily(Player p) {
        if (!on("daily")) { pl.msg(p, "§cĐiểm danh đang tắt."); return; }
        UUID u = p.getUniqueId();
        EarnData d = data(u);
        long day = today();
        if (d.lastDaily == day) { pl.msg(p, "§7Hôm nay bạn đã điểm danh rồi. Quay lại vào ngày mai nhé!"); return; }
        d.streak = d.lastDaily == day - 1 ? d.streak + 1 : 1;
        d.lastDaily = day;
        long reward = scale("DAILY", dailyReward(d.streak));
        t.add(u, reward);
        s.hist(u, "Điểm danh ngày thứ " + d.streak + ": §a+" + fmt(reward) + " " + t.cur());
        s.log("DAILY " + p.getName() + " streak=" + d.streak + " reward=" + reward);
        s.save();
        pl.msg(p, "§a✔ Điểm danh thành công! Chuỗi §f" + d.streak + " ngày§a, nhận " + t.money(Cur.AVAST, reward) + "§a." + tag("DAILY"));
        t.sound(p);
    }

    // ------------------------------------------------------------------ THƯỞNG ONLINE + TIẾN ĐỘ ONLINE (chạy mỗi phút)
    void minute() {
        boolean pt = on("playtime"), qs = questsOn();
        if (!pt && !qs) return;
        long need = cfg("earn.playtime.minutes", 30), reward = cfg("earn.playtime.reward", 50), limit = cfg("earn.playtime.daily-limit", 8);
        reward = scale("PLAYTIME", reward);
        boolean move = pl.getConfig().getBoolean("earn.playtime.require-movement", true);
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID u = p.getUniqueId();
            if (move) { // chống treo máy: phải di chuyển mới được tính
                Location l = p.getLocation();
                String key = l.getBlockX() + ":" + l.getBlockY() + ":" + l.getBlockZ();
                if (key.equals(lastPos.put(u, key))) continue;
            }
            if (qs) progress(p, "PLAY_MINUTES", 1);
            if (!pt) continue;
            EarnData d = data(u);
            if (d.playRewards >= limit) continue;
            d.playMin++;
            if (d.playMin >= need) {
                d.playMin = 0;
                d.playRewards++;
                t.add(u, reward);
                s.hist(u, "Thưởng online: §a+" + fmt(reward) + " " + t.cur());
                s.touch();
                pl.msg(p, "§a✔ Thưởng online: " + t.money(Cur.AVAST, reward) + " §7(" + d.playRewards + "/" + limit + " hôm nay)" + tag("PLAYTIME"));
                t.sound(p);
            }
        }
    }

    // ------------------------------------------------------------------ SĂN QUÁI
    @EventHandler
    public void onKill(EntityDeathEvent e) {
        Player p = e.getEntity().getKiller();
        if (p == null) return;
        if (e.getEntity() instanceof Monster) progress(p, "KILL_MOBS", 1);
        if (!on("mobs")) return;
        long r = cfg("earn.mobs.rewards." + e.getEntityType().name(), 0);
        if (r <= 0) return;
        r = scale("MOBS", r);
        UUID u = p.getUniqueId();
        EarnData d = data(u);
        long cap = cfg("earn.mobs.daily-cap", 500);
        if (d.mobEarned >= cap) return;
        r = Math.min(r, cap - d.mobEarned);
        d.mobEarned += r;
        t.add(u, r);
        s.touch();
        p.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(
                "§6+" + fmt(r) + " " + t.cur() + " §8| §7săn quái " + d.mobEarned + "/" + cap));
    }

    // ------------------------------------------------------------------ MÃ QUÀ TẶNG
    void redeem(Player p, String raw) {
        PromoCode c = s.codes.get(raw.toLowerCase());
        UUID u = p.getUniqueId();
        if (c == null) { pl.msg(p, "§cMã không tồn tại hoặc đã hết hạn."); return; }
        if (c.used.contains(u)) { pl.msg(p, "§cBạn đã dùng mã này rồi."); return; }
        if (c.maxUses > 0 && c.used.size() >= c.maxUses) { pl.msg(p, "§cMã này đã hết lượt sử dụng."); return; }
        c.used.add(u);
        t.add(u, c.amount);
        s.hist(u, "Nhập mã " + c.name + ": §a+" + fmt(c.amount) + " " + t.cur());
        s.log("CODE " + c.name + " " + p.getName() + " +" + c.amount);
        s.save();
        pl.msg(p, "§a✔ Nhập mã thành công! Bạn nhận " + t.money(Cur.AVAST, c.amount) + "§a.");
        t.sound(p);
    }
}
