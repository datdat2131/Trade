package vn.astraxtrade;

/** Hai loại tiền: Avast (kiếm được trong game) và Avast Premium (chỉ có khi mua, hiếm hơn). */
enum Cur {
    AVAST("§e", "§6"),
    PREMIUM("§d", "§5");

    final String num, name;   // màu của con số / màu của tên tiền

    Cur(String n, String m) { num = n; name = m; }

    static Cur of(String s) {
        try { return valueOf(s.toUpperCase()); } catch (Exception e) { return AVAST; }
    }
}
