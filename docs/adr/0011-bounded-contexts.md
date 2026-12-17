# ADR-0011: Bản đồ bounded context và cách đặt module

- Trạng thái: Accepted (2026-12-12)
- Ngày: 2026-12-12
- Liên quan: NFR-MAINT-01, ARCH-01, [ADR-0001](0001-modular-monolith.md), [ADR-0007](0007-lean-hexagonal-style.md), [ADR-0008](0008-search-read-model.md), [ADR-0012](0012-payment-module.md), docs/03 §1, docs/04 §4.1

## Bối cảnh

- ADR-0001 chọn modular monolith, mỗi module một bounded context, nhưng danh sách context ban đầu (docs/03 §1, docs/04 §4.1, viết trước M0) chưa qua bước xác định có phương pháp:
  - Bảng "Bounded Context" thực chất chia theo loại **subdomain** (core/supporting/generic) và xếp Stripe, một hệ thống bên ngoài, vào đó như một context.
  - `Customer / Identity` là một context, trong khi staff và admin cũng đăng nhập (docs/08: vai trò `CUSTOMER`, `STAFF`, `ADMIN`).
  - Thanh toán nằm trong `ordering` (docs/04: "không có module `payment` riêng").
  - Cây module có `wishlist/`, `admin/` ngang hàng các context, cạnh `search/`, `devseed/`, `common/` mà không nói cái nào là context, cái nào không.
- Lộ trình sẽ thêm: hủy đơn đã trả và hoàn tiền (M4), trả hàng và màn hình staff (M5), cổng thanh toán thứ hai MoMo (TD-12), đối soát giao dịch, kiểm kê kho, giao vận GHN. Ranh giới sai thì mỗi tính năng này đều phải sửa vào lõi của module khác.

## Các lựa chọn đã cân nhắc

1. **Giữ danh sách cũ**: không tốn gì bây giờ; thanh toán và staff tiếp tục dồn vào `ordering`, mỗi cổng mới sửa vào tầng application của đơn hàng.
2. **Chia theo người dùng hoặc màn hình** (module `admin`, `storefront`…): dễ hình dung theo giao diện, nhưng một quy tắc nghiệp vụ (hủy đơn, hoàn tiền) bị chẻ ra theo ai bấm nút.
3. **Xác định theo DDD chiến lược**: subdomain (bài toán) → bounded context (ngôn ngữ và quy tắc) → context map (quan hệ), rồi mỗi bounded context một module.

## Quyết định

Chọn (3). Phép thử cho một bounded context: **cùng một từ mang nghĩa khác nhau thì là hai context**, và context phải có quy tắc nghiệp vụ riêng, thay đổi vì lý do riêng. Chi tiết ở docs/03 §1; tóm tắt:

| Bounded context | Module | Ghi chú |
|---|---|---|
| Catalog | `catalog` | |
| Pricing & Promotion | `pricing` | |
| Inventory | `inventory` | Gồm kiểm kê, đối soát kho |
| Shopping | `cart` | Giỏ hàng **và** wishlist (một aggregate thêm, không phải module riêng). Tên package giữ `cart` |
| Ordering | `ordering` | Đơn, trạng thái, giữ hàng hết hạn, thay đơn. Không còn thanh toán |
| Payment | `payment` | Tách ở ARCH-01 ([ADR-0012](0012-payment-module.md)). Gồm hoàn tiền, đối soát giao dịch |
| Identity & Access | `identity` (M4) | Tài khoản, đăng nhập, vai trò cho **mọi** người dùng, kể cả staff |
| Customer | `customer` (khi có dữ liệu) | Hồ sơ người mua, sổ địa chỉ. Chưa làm tới khi có tính năng cần |
| Fulfillment | `fulfillment` (khi tích hợp GHN) | M3–M5 tạm để trạng thái giao hàng trong `Order` (TD-13) |
| Review | `review` (M6) | |
| Loyalty, Drop | `loyalty`, `drop` (M8) | |

Không phải bounded context:

- **Admin / Staff** là người dùng (vai trò trong Identity), không phải nghiệp vụ. Không có module `admin`: use case của staff nằm trong context sở hữu nghiệp vụ, controller đặt ở `restapi` của module đó dưới tiền tố `/api/v1/admin/**` (ví dụ `ordering/infrastructure/restapi/AdminOrderController`).
- `search`: read model của Catalog + Inventory ([ADR-0008](0008-search-read-model.md)).
- `notification`: năng lực kỹ thuật (subdomain generic), không có mô hình nghiệp vụ.
- `common`: shared kernel (`Money`, lỗi, phân trang). `devseed`: công cụ.
- Stripe, MoMo, GHN: hệ thống bên ngoài, đứng sau adapter (anticorruption layer) của Payment và Fulfillment.

Quan hệ giữa các context theo luật sẵn có (docs/03 §1): gọi đồng bộ qua `application` của module kia, phản ứng phụ qua domain event, không phụ thuộc vòng (`ArchitectureTest`).

## Hệ quả

- (+) Mỗi tính năng trong lộ trình có sẵn chỗ ở: đối soát giao dịch ở `payment`, kiểm kê ở `inventory`, màn hình staff ở module sở hữu.
- (+) Thêm cổng thanh toán hay đơn vị giao hàng chỉ thêm adapter trong context của nó.
- (−) Phải tách `payment` khỏi `ordering` ngay (ARCH-01, khoảng 8–13 SP) và sửa docs 03, 04, 13, 14.
- (−) Package `cart` mang tên khác context Shopping; chấp nhận để không đổi tên package chỉ vì thuật ngữ.
- Xem lại khi: một context mới xuất hiện mà không hợp bảng trên, hoặc khi tách service (M9) cần ranh giới khác.
