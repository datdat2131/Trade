package vn.astraxtrade;

import java.util.ArrayList;
import java.util.List;

/** Tiến độ nhận Avast miễn phí của một người chơi. */
final class EarnData {
    long lastDaily = -1;   // ngày (epoch day) nhận điểm danh gần nhất
    int streak = 0;        // chuỗi ngày liên tiếp
    long dayKey = -1;      // ngày của các bộ đếm bên dưới (sang ngày mới thì reset)
    int playMin = 0;       // số phút online đang tích lũy cho phần thưởng kế tiếp
    int playRewards = 0;   // số lần đã nhận thưởng online hôm nay
    long mobEarned = 0;    // Avast đã kiếm từ săn quái hôm nay
    final List<Quest> quests = new ArrayList<>();   // nhiệm vụ hôm nay
    long exchangeEarned = 0;                       // Avast kiếm từ đổi vật phẩm hôm nay
    boolean questBonus = false;                    // đã nhận thưởng hoàn thành tất cả
}
