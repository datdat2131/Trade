package vn.astraxtrade;

enum Rarity {
    PREMIUM("Premium", "§b"), EPIC("Epic", "§5"), LEGENDARY("Legendary", "§6"),
    MYTHIC("Mythic", "§c"), EXCLUSIVE("Exclusive", "§d");

    final String label, color;

    Rarity(String l, String c) { label = l; color = c; }

    static Rarity of(String s) {
        try { return valueOf(s.toUpperCase()); } catch (Exception e) { return null; }
    }
}
