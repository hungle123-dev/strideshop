# 01 — Khảo sát website tham chiếu (Requirements Discovery)

| | |
|---|---|
| **Nguồn khảo sát** | adidas.com/us (khảo sát ngày 2026-12-10) |
| **Đọc trước** | [G2.03 Yêu cầu](file:///D:/LearningSE/Lessons/gd2-quy-trinh/03-yeu-cau.md) |
| **Đầu ra** | Danh sách tính năng quan sát được → yêu cầu của StrideShop ([02-srs.md](02-srs.md)) |

Project cá nhân không có khách hàng thật để phỏng vấn. Thay vào đó, ta dùng kỹ thuật **"reverse-engineering requirements"**: quan sát một sản phẩm thật đã được kiểm chứng trên thị trường, ghi lại **hành vi** (không phải code), rồi chuyển thành yêu cầu cho sản phẩm của mình.

---

## 1. Phương pháp khảo sát

### 1.1. Các bước

```
1. Lập sitemap         →  2. Đi từng user journey  →  3. Ghi quan sát (Observation log)
        ↓                                                     ↓
6. Chuyển thành FR/NFR  ←  5. Ưu tiên MoSCoW       ←  4. Gom nhóm theo module (affinity map)
```

| Bước | Việc làm | Công cụ |
|---|---|---|
| 1. Sitemap | Liệt kê các loại trang (không phải từng trang): Home, PLP, PDP, Cart, Checkout, Account… | Duyệt web, đọc footer, `/sitemap` |
| 2. User journey | Đóng vai từng persona, đi từ đầu đến cuối một mục tiêu ("mua một đôi giày chạy bộ size 42") | Trình duyệt, chế độ mobile + desktop |
| 3. Observation log | Ghi **cái thấy được**, có ảnh chụp, không suy diễn | File bảng (mục 3) |
| 4. Affinity map | Gom quan sát theo module: Catalog, Search, Cart… | Giấy nhớ / Miro / bảng markdown |
| 5. MoSCoW | Xếp ưu tiên dựa trên mục tiêu học + giá trị người dùng | Bảng mục 4 |
| 6. Viết yêu cầu | Viết user story + acceptance criteria + mẫu câu EARS | [02-srs.md](02-srs.md) |

### 1.2. Nguyên tắc

- **Quan sát hành vi, không sao chép giao diện.** Ghi "PLP hiển thị số màu còn lại của mỗi sản phẩm", không ghi "copy card sản phẩm của adidas".
- **Hỏi "vì sao" cho mỗi tính năng.** Ví dụ: "vì sao hiển thị *Only a few sizes left*?" → tạo cảm giác khan hiếm, tăng chuyển đổi → yêu cầu: hệ thống phải biết tồn kho **theo size** và có ngưỡng "sắp hết".
- **Suy ra yêu cầu ẩn (implicit).** Thấy nút "Add to Bag" là phải nghĩ tới: khi hết hàng thì sao? Hai tab cùng thêm thì sao? Chưa chọn size thì sao?
- **Tách "cái gì" khỏi "làm thế nào".** Quan sát chỉ cho biết *cái gì*. *Làm thế nào* là việc của kiến trúc ([04](04-architecture.md)).

---

## 2. Sitemap quan sát được

```
Home (/)
├── Header: menu (Men / Women / Kids / Sale / New & Trending), Search, Wishlist, Account (adiClub), Bag
├── Hero banner + campaign ("UP TO 50% OFF", "SHOP THE LATEST DROPS")
├── Carousel theo chủ đề (Holiday Gift Guide, College Fan Shop)
├── Product carousel có tab (Top Gifts / For Him / For Her / For Kids)
├── Bài viết hướng dẫn (Size guide, How to style…)  ← nội dung SEO
└── Footer: Help, Returns & Exchanges, Order Tracker, Gift Cards, Shipping, Size Charts, Promotions, Sitemap, Privacy

Product Listing Page – PLP (/men-shoes, /men-running-shoes, …)
├── Tiêu đề + tổng số sản phẩm ("Men's Shoes 1447") + mô tả SEO ("Show more")
├── Thanh danh mục con (Sneakers, Running, Walking, Slides & Sandals)
├── Panel "Filter & Sort"
└── Lưới sản phẩm (product card)

Product Detail Page – PDP (/<slug>/<SKU>.html, ví dụ /adizero-evo-sl-2-shoes/KK3189.html)
├── Breadcrumb (Home / Men / Shoes)
├── Gallery ảnh + video
├── Thông tin, chọn màu, chọn size, Add to Bag, Wishlist
├── Thông số "Best for", Reviews, Description, Details, Technology
├── Complete the look / You may also like
└── Member benefit (điểm thưởng)

Cart (/cart) → Checkout → Order confirmation
Account: Login / Sign up (adiClub), Wishlist (/wishlists), Order history, Order tracker
```

**Quan sát về URL**: PLP dùng slug có nghĩa (`/men-shoes`, `/men-running-shoes`), PDP có cả slug lẫn mã SKU/model (`KK3189`). → Yêu cầu SEO: URL thân thiện, ổn định, mã sản phẩm duy nhất.

---

## 3. Observation log (nhật ký quan sát)

| ID | Trang | Quan sát | Vì sao (giả thuyết) | Yêu cầu suy ra |
|---|---|---|---|---|
| OBS-01 | Header | Thanh thông báo trên cùng xoay vòng ưu đãi ("Free standard shipping", "Member Appreciation Weekend") | Truyền thông ưu đãi trên mọi trang | Admin cấu hình được announcement bar |
| OBS-02 | Header | Icon giỏ hàng có số lượng; icon tài khoản có badge thông báo | Phản hồi tức thì | Mini-cart count cập nhật realtime sau khi thêm |
| OBS-03 | Home | Carousel sản phẩm theo tab (Top Gifts / For Him / For Her / For Kids) | Cá nhân hóa nhẹ theo phân khúc | API lấy "collection" sản phẩm theo tag |
| OBS-04 | PLP | Tiêu đề hiển thị **tổng số** sản phẩm (1447) | Người dùng biết quy mô kết quả | API trả `totalElements` |
| OBS-05 | PLP | Bộ lọc: Sort by, Shipping, **Size, Gender, Category, Product Type, Sport, Color, Activity, Collection, Best For, Features, Width, Brand, Price** | Catalog rất nhiều chiều | Mô hình thuộc tính linh hoạt + faceted search |
| OBS-06 | PLP | Sort: Price low→high, Newest, Top Sellers, Price high→low | Bốn kiểu sắp xếp phổ biến nhất | `sort=price,asc|price,desc|newest|bestseller` |
| OBS-07 | PLP | Panel lọc hiển thị "Applied filters" có nút xóa từng filter + "Clear all"; footer "1447 items found – Show items" | Lọc trên mobile theo kiểu "chọn xong mới áp dụng" | Filter state đồng bộ lên URL query string |
| OBS-08 | PLP | Một số filter là link riêng (`/men-shoes-prime`) | SEO cho landing page lọc sẵn | Route tĩnh cho một số tổ hợp filter phổ biến |
| OBS-09 | Card | Giá thường hoặc giá sale + giá gốc gạch ngang + % giảm (-20%, -40%) | Minh bạch giảm giá | Lưu `listPrice` và `salePrice`; tính % ở server |
| OBS-10 | Card | "23 colors", badge (New, Best Seller, Award Winning, Best selling gift), "Sold out" | Tín hiệu xã hội, khan hiếm | Badge là dữ liệu; "Sold out" tính từ tồn kho |
| OBS-11 | Card | Sao đánh giá + số review (1177) | Tin cậy | Lưu `avgRating`, `reviewCount` (denormalized) |
| OBS-12 | Card | Nút "Add to Wishlist" ngay trên card | Lưu nhanh | Wishlist toggle không rời trang |
| OBS-13 | PLP | Nhiều card cùng tên (Samba OG) nhưng khác màu/giới tính | Mỗi **colorway** là một card riêng | Product ↔ Colorway (article) ↔ Size (SKU) |
| OBS-14 | PDP | Breadcrumb Home / Men / Shoes | Điều hướng + SEO | Danh mục dạng cây |
| OBS-15 | PDP | Tên, tagline, giá, chọn màu (tên màu "Core Black / Cloud White / Utility Black") | — | Colorway có tên màu |
| OBS-16 | PDP | "Popular! This item is trending now" | Tín hiệu hành vi | (Could) Đánh dấu trending theo lượt xem/mua 24h |
| OBS-17 | PDP | "This item is excluded from most promotions" | Một số sản phẩm không áp khuyến mãi | Cờ `promotionExcluded` trên sản phẩm |
| OBS-18 | PDP | Chọn size bắt buộc; "Only a few sizes left"; "True to size" + Size guide | Tránh đặt sai size | Tồn kho theo SKU; ngưỡng low-stock; trang size chart |
| OBS-19 | PDP | "Order by 12/17 for delivery by 12/24" | Ước lượng ngày giao | (Could) Ước lượng ngày giao từ cut-off time |
| OBS-20 | PDP | "Members earn 1500 points" | Khuyến khích đăng ký | Tính điểm = f(giá) |
| OBS-21 | PDP | Thông số "Best for: Road running, Distance, Pronation" | Thuộc tính theo loại sản phẩm | Thuộc tính động theo category (EAV/JSONB) |
| OBS-22 | PDP | Tab Reviews (4.5, 4 reviews), Size and fit, Description, Details, Technology | Thông tin đầy đủ | Review + rating fit; mô tả rich text |
| OBS-23 | PDP | "Complete the look", "You may also like" | Cross-sell, up-sell | API related products |
| OBS-24 | PDP | Title trang chứa "Free Shipping with adiClub" | SEO + marketing | Metadata động mỗi PDP |
| OBS-25 | Global | Giỏ hàng gọi API riêng (micro-frontend header/bag) | Header là phần độc lập | Mini-cart tách thành component client riêng |
| OBS-26 | Footer | Order Tracker, Returns & Exchanges, Gift Cards, Size Charts | Dịch vụ sau bán | Tra cứu đơn bằng mã đơn + email (guest) |
| OBS-27 | Global | Banner cookie / "Your Privacy Choices" | Tuân thủ quyền riêng tư | Consent banner, không tracking khi chưa đồng ý |
| OBS-28 | Home | "Shop the latest drops", sản phẩm giới hạn (collab) | Mở bán giới hạn | Module Drop (mốc M8+) |

> **Mẹo**: khi khảo sát, mở DevTools → Network để xem trang gọi những API nào và trả về dạng gì. Không dùng để sao chép, mà để học cách một hệ thống thật chia nhỏ dữ liệu (ví dụ header/giỏ hàng tải riêng, ảnh qua CDN, có tham số kích thước ảnh).

---

## 4. Gom nhóm và ưu tiên (MoSCoW)

| Module | Must (MVP) | Should | Could | Won't (lần này) |
|---|---|---|---|---|
| Catalog | Category tree, Product/Colorway/SKU, ảnh, giá, badge | Related products | Trending, Complete the look | Video sản phẩm, 3D |
| Search & Filter | Lọc gender/category/size/color/price, 4 kiểu sort, phân trang | Full-text search, facet count | Autocomplete, landing page lọc sẵn | Visual search |
| Cart | CRUD, guest cart, kiểm tra tồn kho | Gộp giỏ khi login | Nhắc giỏ bị bỏ | — |
| Checkout | Địa chỉ, ship cố định, Stripe test/COD, tạo đơn idempotent | Mã giảm giá | Ước lượng ngày giao | Thanh toán thật, trả góp |
| Order | Trạng thái, lịch sử, hủy | Tra cứu đơn cho guest | Đổi trả | Tích hợp vận chuyển thật |
| Account | Đăng ký/đăng nhập/quên mật khẩu, địa chỉ | OAuth2 Google | Xác thực 2 lớp | — |
| Wishlist | Toggle, xem danh sách | — | Thông báo giảm giá | — |
| Review | Xem rating | Viết review (đã mua) | Review có ảnh, Size & fit | — |
| Promotion | Sale price theo SKU | Rule engine | Loại trừ khuyến mãi | — |
| Loyalty | — | Tích điểm | Hạng thành viên | Đổi điểm lấy quà |
| Admin | CRUD catalog, tồn kho, đơn | Khuyến mãi | Dashboard | — |
| Drop | — | — | Hàng đợi ảo, giới hạn mua | Raffle |

---

## 5. Câu hỏi mở (cần tự trả lời trước khi code)

Đây là những câu hỏi mà một PO thật sẽ phải quyết. Với project cá nhân, **bạn** quyết và ghi lại ở [02-srs.md](02-srs.md) mục "Quyết định nghiệp vụ".

1. Giữ hàng trong giỏ bao lâu? → **Không giữ** khi ở giỏ; chỉ **reserve** khi bắt đầu thanh toán, 15 phút.
2. Guest checkout có cho không? → **Có** (đúng hành vi adidas), bắt buộc email.
3. Một đơn có nhiều phương thức thanh toán không? → **Không**.
4. Giá sale và mã giảm giá có cộng dồn không? → **Có**, trừ sản phẩm `promotionExcluded`.
5. Hủy đơn khi nào được? → Khi trạng thái là `PENDING_PAYMENT`, `PAID` hoặc `CONFIRMED_COD` (trước khi kho bắt đầu xử lý — `PROCESSING`).
6. Hết hàng khi đang thanh toán? → Reserve thất bại → báo lỗi rõ size nào hết, không tạo đơn.

---

## 6. Bài tập tự làm (khuyến nghị)

- [ ] Tự đi lại hành trình "mua giày chạy bộ size 42" trên mobile, bổ sung ít nhất 5 OBS mới.
- [ ] Mở trang Cart và Checkout (không cần đặt hàng), ghi các bước và trường dữ liệu bắt buộc.
- [ ] So sánh với 1 website khác (Nike, Puma…) để thấy cái gì là "chuẩn ngành", cái gì là đặc thù.
- [ ] Chụp ảnh màn hình lưu vào `docs/assets/discovery/` (chỉ dùng nội bộ để tham khảo, không đưa lên public repo).
