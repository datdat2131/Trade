package vn.astraxtrade;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Mã quà tặng do Admin tạo. */
final class PromoCode {
    String name;
    long amount;
    int maxUses;                      // 0 = không giới hạn
    final Set<UUID> used = new HashSet<>();
}
