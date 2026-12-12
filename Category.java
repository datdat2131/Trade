package vn.astraxtrade;

import org.bukkit.Material;

enum Category {
    WEAPONS("Weapons", "Vũ khí đặc biệt", Material.DIAMOND_SWORD),
    ARMOR("Armor", "Giáp cao cấp", Material.DIAMOND_CHESTPLATE),
    MATERIALS("Materials", "Nguyên liệu hiếm", Material.NETHERITE_INGOT),
    SKILLS("Skills", "Sách kỹ năng", Material.ENCHANTED_BOOK),
    KEYS("Keys", "Chìa khóa", Material.TRIPWIRE_HOOK),
    EXCLUSIVE("Exclusive", "Vật phẩm độc quyền", Material.NETHER_STAR);

    final String label, desc;
    final Material icon;

    Category(String l, String d, Material i) { label = l; desc = d; icon = i; }

    static Category of(String s) {
        try { return valueOf(s.toUpperCase()); } catch (Exception e) { return null; }
    }
}
