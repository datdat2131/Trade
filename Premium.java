package vn.astraxtrade;

import org.bukkit.inventory.ItemStack;

/** Sản phẩm của Premium Shop. */
final class Premium {
    int id;
    ItemStack item;
    long price;
    Rarity rarity = Rarity.PREMIUM;
    Category cat = Category.WEAPONS;
    int stock = -1;          // -1 = vô hạn, 0 = hết hàng
    long start = 0;          // thời điểm mở bán (0 = mở ngay)
    int discount = 0;        // % giảm giá
    long discountUntil = 0;  // 0 = giảm vô thời hạn (nếu discount > 0)
    int limit = 0;           // giới hạn mua mỗi người (0 = không giới hạn)
    boolean event = false;   // chỉ bán khi sự kiện đang bật
    Cur cur = Cur.AVAST;     // tiền dùng để mua
}
