package vn.astraxtrade;

/** Một nhiệm vụ hằng ngày của người chơi. */
final class Quest {
    String type;            // KILL_MOBS, MINE_ORES, PLAY_MINUTES, MARKET_SELL, MARKET_BUY
    long amount, reward, progress;
    boolean claimed;        // đã hoàn thành và nhận thưởng

    Quest(String type, long amount, long reward) { this.type = type; this.amount = amount; this.reward = reward; }

    String encode() { return type + "|" + amount + "|" + reward + "|" + progress + "|" + claimed; }

    static Quest decode(String s) {
        String[] p = s.split("\\|");
        Quest q = new Quest(p[0], Long.parseLong(p[1]), Long.parseLong(p[2]));
        q.progress = Long.parseLong(p[3]);
        q.claimed = Boolean.parseBoolean(p[4]);
        return q;
    }
}
