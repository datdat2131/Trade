package vn.astraxtrade;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/** Phiên đấu giá. Tiền của người dẫn đầu được giữ (escrow) cho tới khi kết thúc hoặc bị trả giá cao hơn. */
final class Auction {
    int id;
    UUID seller;
    String sellerName;
    ItemStack item;
    long startPrice, buyNow, bid;
    UUID bidder;
    String bidderName;
    int bids;
    long created, ends;
    Cur cur = Cur.AVAST;
}
