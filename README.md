# AstraxTrade 2.2 – Ultimate Economy System

Hệ thống kinh tế cho **AstraxBoxMine** (Paper 1.21.x, Java 21). Hai loại tiền, ví nội bộ lưu trong `data.yml`: **Avast** (kiếm được trong game) và **Avast Premium** (tiền hiếm, chỉ có khi mua).

## Module
| Module | Nội dung |
|---|---|
| **Player Market** | Đăng bán vật phẩm đang cầm, tự đặt giá, đổi giá không cần đăng lại, tìm kiếm tên/loại/giá, sắp xếp giá, hết hạn tự hoàn trả |
| **Định giá thị trường** | Bảng giá mỗi vật phẩm: thấp nhất / trung bình / cao nhất, số lượng đang bán, giá giao dịch gần đây, biến động giá, **gợi ý giá bán** (`/trade info`, màn hình xác nhận mua, khi đăng bán) |
| **Premium Shop** | Admin tạo/sửa sản phẩm **bằng giao diện** (`/tradeadmin premium`), 6 danh mục (Weapons, Armor, Materials, Skills, Keys, Exclusive), 5 hạng hiếm, tồn kho, hẹn giờ mở bán, giảm giá, **giới hạn mua mỗi người**, sản phẩm **chỉ bán khi có sự kiện** |
| **Auction** | Giá khởi điểm, giá mua ngay, thời gian tùy chọn, tiền người dẫn đầu được giữ và **hoàn lại tự động** khi bị trả giá cao hơn, **tự gia hạn** nếu trả giá sát giờ, lưu lịch sử đấu giá |
| **Wallet** | Số dư, tiền kiếm / đã chi, số lần mua bán, lịch sử thu chi, thông báo giao dịch (cả khi đang offline) |
| **Security** | Xem phần dưới |
| **Nhiệm vụ hằng ngày** | Mỗi người nhận ngẫu nhiên 3 nhiệm vụ khác loại mỗi ngày (hạ quái, đào quặng, online, đăng bán, mua trên Market). Tự trả thưởng khi hoàn thành, xong hết nhận thêm thưởng. Menu **Nhiệm vụ** hiện tiến độ và thời gian làm mới |
| **Avast Premium** | Tiền thứ hai, **không kiếm được free**, chỉ có khi mua (Admin cấp). Dùng được như Avast: đăng bán / đấu giá bằng Avast Premium, mua hàng Premium Shop, chuyển cho người chơi (`/trade pay`). Hiển thị màu hồng, có bảng xếp hạng riêng |
| **Kiếm Avast miễn phí** | Điểm danh hằng ngày (chuỗi ngày liên tiếp được thưởng thêm), thưởng online (phải di chuyển, chống treo máy), săn quái (có giới hạn mỗi ngày), mã quà tặng do Admin tạo. Mọi số liệu chỉnh trong `config.yml` mục `earn` |
| **Statistics** | Top giàu nhất, doanh thu bán, chi tiêu, số giao dịch, vật phẩm mua nhiều nhất, vật phẩm giá trị giao dịch cao nhất (GUI) |

## Giao diện
Mọi menu dùng chung một bộ màu: xanh Astrax `§9` cho tiêu đề, vàng `§6` cho tiền, xanh lá `§a` cho hành động, đỏ `§c` cho cảnh báo. Nút **Quay lại** luôn ở giữa hàng dưới cùng; menu chính chia nhóm Giao dịch (Market, Premium, Auction, Tin của tôi) và Tài khoản (Kiếm Avast, Ví, Thống kê).

## Lệnh người chơi (`/trade`)
| Lệnh | Chức năng |
|---|---|
| `/trade` | Mở giao diện chính |
| `/trade sell <giá> [ap]` | Đăng bán vật phẩm đang cầm (`ap` = bán bằng Avast Premium) |
| `/trade pay <tên> <số> [ap]` | Chuyển Avast / Avast Premium cho người chơi đang online |
| `/trade quests` | Nhiệm vụ hằng ngày |
| `/trade info` | Bảng giá thị trường của vật phẩm đang cầm |
| `/trade search <tên>` · `/trade price <min> <max>` | Tìm kiếm · lọc giá |
| `/trade setprice <id> <giá>` | Đổi giá tin đăng |
| `/trade auction` · `auction start <khởi điểm> [mua ngay] [giờ] [ap]` · `auction cancel <id>` | Đấu giá |
| `/trade bid <id> <số tiền>` | Trả giá tùy ý |
| `/trade wallet` · `stats` · `history` · `listings` · `market` · `premium` | Mở từng khu vực |
| `/trade earn` · `daily` · `code <mã>` | Kiếm Avast miễn phí: mở menu · điểm danh · nhập mã |
| `/trade claim` | Nhận vật phẩm đang chờ (khi đầy túi) |

## Lệnh Admin (`/tradeadmin`)
| Lệnh | Chức năng |
|---|---|
| `premium` | Quản lý Premium bằng GUI: click sản phẩm để sửa giá/kho/danh mục/độ hiếm/giới hạn/sự kiện/giảm giá; kéo vật phẩm trên con trỏ vào nút **+** để thêm |
| `market` | Xem chợ, **Shift+Click** để gỡ tin (hoàn trả cho người bán) |
| `add <giá> [rarity] [category] [stock] [ap]` | Thêm vật phẩm đang cầm vào Premium |
| `edit <id> price\|rarity\|category\|stock\|limit\|event\|discount\|start <giá trị>` | Sửa sản phẩm (`discount <%> [giờ]`, `start <giờ>`) |
| `remove <id>` · `list` · `stock <id> <n>` | Xóa · liệt kê · tồn kho (`-1` = vô hạn) |
| `event on\|off` | Bật/tắt sự kiện (hiện/ẩn sản phẩm chỉ bán trong sự kiện) |
| `blacklist add\|remove\|list [VẬT_PHẨM]` | Cấm giao dịch vật phẩm |
| `cancelauction <id>` | Hủy phiên đấu giá (hoàn tiền người dẫn đầu) |
| `code create <mã> <số> [lượt]` · `code delete <mã>` · `code list` | Quản lý mã quà tặng |
| `give\|take\|set <người chơi> <số> [ap]` | Quản lý Avast; thêm `ap` để cấp Avast Premium |
| `reload` | Tải lại `config.yml` |

Quyền: `astraxtrade.use`, `.sell`, `.buy`, `.premium` (mặc định bật), `astraxtrade.admin` (op).

## Bán Avast Premium bằng tiền thật
Plugin **không tự xử lý thanh toán**. Quy trình: người chơi trả tiền qua cửa hàng/liên hệ Admin, rồi Admin hoặc cửa hàng cấp Avast Premium bằng lệnh:
```
tradeadmin give <tên người chơi> <số lượng> ap
```
Nếu dùng Tebex (hoặc nền tảng tương tự), tạo gói hàng với lệnh console `tradeadmin give {username} 100 ap` (đổi 100 theo gói). Lệnh chạy từ console nên không cần thêm quyền. Chỉnh tên tiền, phí giao dịch, giá tối thiểu/tối đa ở các khóa `premium-*` và `*-premium` trong `config.yml`.

## Bảo mật giao dịch
- Vật phẩm **rời túi người bán ngay khi đăng** (khóa vật phẩm), tin bị **xóa trước khi trao đồ** nên không thể mua hai lần hay nhân đôi.
- Kiểm tra số dư, kiểm tra vật phẩm hợp lệ trước khi thanh toán; chống bấm liên tục; chống spam đăng bán (cooldown + giới hạn tin).
- Mọi vật phẩm đã thanh toán đi vào **hàng chờ nhận được lưu trên đĩa**, rồi mới vào túi đồ. Túi đầy, người nhận offline hoặc server khởi động lại: vật phẩm không mất, tự giao khi người chơi online hoặc gõ `/trade claim`.
- Ghi **nhật ký mọi giao dịch** vào `plugins/AstraxTrade/transactions.log`; `data.yml` được ghi qua file tạm để tránh hỏng file.
- Cấm giao dịch vật phẩm theo blacklist.
- Lưu ý thật: plugin lưu dữ liệu ngay sau mỗi giao dịch, nhưng nếu server **sập đột ngột đúng khoảnh khắc** vật phẩm vừa vào túi, vẫn có một khoảng cực nhỏ có thể sai lệch. Hãy bật sao lưu định kỳ thư mục `plugins/AstraxTrade/`.

## Chưa có trong bản này
Vault, PlaceholderAPI, ItemsAdder/Oraxen, MySQL/SQLite và bảng hologram **chưa được tích hợp** (dữ liệu dùng YAML, hợp cho server nhỏ-vừa). Các tính năng V3 (Price Alert, Seller Rating, Trade Contract, Featured Items, Shop Rotation, Market Events kinh tế) chưa làm; Market Tax (phí) và Blacklist đã có.

## Avast
Plugin khác có thể gọi `AstraxTrade.getBalance(uuid)`, `deposit(uuid, n)`, `withdraw(uuid, n)`; với Avast Premium dùng `getPremiumBalance`, `depositPremium`, `withdrawPremium`.

## Build
Repo dạng flat (file .java ở thư mục gốc). Đẩy lên GitHub, tab **Actions** tự build ra `AstraxTrade.jar` (cũng đăng ở tab **Releases**). Bỏ jar vào `plugins/` rồi restart server.
