package vn.astraxtrade;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/** Tin đăng trên Player Market. */
final class Listing {
    int id;
    UUID seller;
    String sellerName;
    ItemStack item;
    long price, created, expires;
    Cur cur = Cur.AVAST;
}
