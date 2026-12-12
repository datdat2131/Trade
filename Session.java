package vn.astraxtrade;

/** Trạng thái bộ lọc của từng người chơi (không lưu xuống đĩa). */
final class Session {
    boolean asc = true;
    String text = "";
    long min = 0, max = Long.MAX_VALUE;
    Category cat = null;
    Cur curFilter = null;   // null = hiện cả hai loại tiền
}
