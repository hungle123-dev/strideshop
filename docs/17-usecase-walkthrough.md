# 17. Một câu chuyện, toàn bộ hệ thống

Tài liệu này kể **một câu chuyện từ đầu tới cuối**. Bình mở bán một đôi giày, An mua, đổi ý, hủy, nhận lại tiền. Mọi luồng của StrideShop xuất hiện đúng lúc câu chuyện cần tới nó.

Đọc xong bạn trả lời được ba câu cho mỗi nút bấm:

1. **Code nào chạy**, theo thứ tự nào.
2. **Vì sao code viết như vậy**: viết cách "bình thường" thì hỏng ở đâu, hỏng lúc nào.
3. **Học được gì** để dùng lại ở dự án khác.

Tài liệu viết theo code sau REV-08. Quyết định lớn nhất định hình câu chuyện là [ADR-0016](adr/0016-cart-leaves-at-order.md): hàng rời giỏ ngay lúc đặt đơn.

## Cách đọc

**Mỗi chương có cùng bố cục:**

| Mục | Trả lời câu hỏi |
|---|---|
| **Chuyện gì xảy ra** | An hoặc Bình làm gì, trình duyệt gửi request nào |
| **Code** | Đoạn quan trọng nhất, đánh số ①②③, giải thích ngay bên dưới |
| **Vì sao làm thế** | Cách khác dễ nghĩ ra hơn, và nó hỏng ở đâu |
| **Học từ đoạn code này** | Kỹ thuật mang sang dự án khác được |

Ký hiệu dùng trong tài liệu:

| Ký hiệu | Nghĩa |
|---|---|
| 📄 | Link tới file đầy đủ. Mở file rồi tìm tên method được nhắc |
| `…` | Code đã lược bớt (log, import, phần không liên quan) |
| `10 \| 2` | Kho: `on_hand \| reserved` (xem chương 0) |
| ✔ / ✘ | Điều kiện đúng / sai |
| **G4.06** | Bài học liên quan trong bộ bài `LearningSE` (G4 là backend, G3 là thiết kế) |

**Nếu chỉ có một giờ:** đọc chương 0, 5, 6, 12, 14. Đó là xương sống. Các chương khác dễ hơn nhiều và dùng lại ý của năm chương này.

| Phần | Chương |
|---|---|
| **Chuẩn bị** | [0. Những điều cần biết trước](#chương-0-những-điều-cần-biết-trước) |
| **Tuần 1: đôi giày đầu tiên** | [1. Bình đưa giày ra bán](#chương-1-bình-đưa-giày-ra-bán) · [2. An xem hàng](#chương-2-an-xem-hàng) · [3. An bỏ vào giỏ](#chương-3-an-bỏ-vào-giỏ) · [4. Tính tiền](#chương-4-tính-tiền) · [5. An đặt đơn COD](#chương-5-an-đặt-đơn-cod) · [6. Việc chạy sau khi đặt](#chương-6-việc-chạy-sau-khi-đặt) · [7. An xem lại đơn](#chương-7-an-xem-lại-đơn) · [8. Bình giao hàng](#chương-8-bình-giao-hàng) |
| **Tuần 2: An thành khách quen** | [9. An tạo tài khoản](#chương-9-an-tạo-tài-khoản) · [10. Giỏ đi theo An](#chương-10-giỏ-đi-theo-an) · [11. Sổ địa chỉ](#chương-11-sổ-địa-chỉ) · [12. An trả bằng thẻ](#chương-12-an-trả-bằng-thẻ) · [13. Khi việc trả tiền trục trặc](#chương-13-khi-việc-trả-tiền-trục-trặc) · [14. An hủy đơn](#chương-14-an-hủy-đơn) · [15. An quên mật khẩu](#chương-15-an-quên-mật-khẩu) |
| **Hậu trường** | [16. Công việc của admin](#chương-16-công-việc-của-admin) · [17. Ban đêm, hệ thống tự dọn](#chương-17-ban-đêm-hệ-thống-tự-dọn) |
| **Tổng kết** | [18. Nhìn lại cả câu chuyện](#chương-18-nhìn-lại-cả-câu-chuyện) · [19. Tự kiểm tra](#chương-19-tự-kiểm-tra) |

## Từ điển nhỏ

Những từ dưới đây lặp lại khắp tài liệu. Đọc lướt một lần, quên thì quay lại.

| Từ | Nghĩa ngắn | Gặp ở |
|---|---|---|
| **SKU** | Thứ bán được: một màu + một size. Giỏ, đơn, kho đều nói chuyện bằng `skuId` | Chương 1 |
| **Transaction** | Một nhóm câu ghi cùng thành công hoặc cùng bị hủy | Chương 0 |
| **Commit / rollback** | Chốt transaction / hủy mọi thứ nó đã ghi | Chương 0 |
| **Khóa dòng** | Transaction đang sửa một dòng thì transaction khác muốn sửa dòng đó phải chờ | Chương 0, 5 |
| **Optimistic lock** | Không khóa trước; lúc ghi mới kiểm cột `version` xem có ai sửa chen vào không | Chương 3, 13, 14 |
| **Idempotency** | Gửi một yêu cầu nhiều lần cũng chỉ ra kết quả như gửi một lần | Chương 5 |
| **Reservation** | Lượt giữ hàng cho một đơn: hứa "2 đôi này dành cho đơn kia" | Chương 5, 12 |
| **Domain event** | Một dòng "đã có chuyện X" do aggregate ghi lại, ví dụ `OrderPlacedEvent` | Chương 5, 6 |
| **Outbox** | Bảng chứa các event chờ gửi đi, ghi cùng transaction với dữ liệu chính | Chương 6 |
| **At-least-once** | Tin chắc chắn tới, nhưng có thể tới hơn một lần | Chương 6 |
| **Webhook** | Hệ thống bên ngoài (Stripe) gọi ngược vào server mình để báo tin | Chương 12 |
| **PaymentIntent** | "Một lần định thu tiền" bên Stripe | Chương 12 |
| **Aggregate** | Một cụm object có chung một cửa vào và tự giữ luật của cả cụm (`Order`, `Cart`, `AddressBook`) | Chương 11 |
| **Deadlock** | Hai transaction mỗi bên giữ một khóa và chờ khóa của bên kia | Chương 5, 13 |

---

## Chương 0. Những điều cần biết trước

Chương này không kể chuyện. Nó trang bị năm ý mà mọi chương sau đều dùng. Đừng bỏ qua: hiểu chương 0 thì chương 5 chỉ còn là ghép các mảnh lại.

### Nhân vật

| Ai | Là gì |
|---|---|
| **An** | Khách. Lúc đầu chưa có tài khoản |
| **Bình** | Admin của shop, kiêm đóng gói và giao hàng |
| **Cường** | Admin thứ hai, xuất hiện khi cần hai người làm cùng lúc |
| **Evo Runner** | Đôi giày trong chuyện, size 42, giá **1.200.000 ₫** |

### Bản đồ câu chuyện

```
Bình đưa giày ra bán ─► An xem ─► bỏ giỏ ─► tính tiền ─► đặt đơn (hàng rời giỏ ngay)
                                                           │
                     ┌──────────── COD ────────────────────┴───────── Thẻ ─────────┐
                     ▼                                                             ▼
              đơn chắc chắn ngay                                    giữ hàng 15 phút, chờ tiền
                     │                                                │                    │
                     │◄───────────────── Stripe báo đã thu ───────────┘   không trả, đổi ý │
                     ▼                                                                     ▼
          gửi xác nhận, cộng số bán                           hết hạn hoặc hủy: nhả hàng, hàng về giỏ
                     │
        ┌────────────┴─────────────┐
        ▼                          ▼
 Bình đóng gói, giao        An hủy: hàng về kho, hoàn tiền
```

Hai nhánh COD và thẻ khác nhau ở một điểm: **COD chắc chắn ngay lúc đặt** (An trả khi nhận hàng), còn **thẻ thì chưa biết tiền có về không**. Gần như toàn bộ độ khó của chương 12–14 sinh ra từ câu "chưa biết" đó.

### Ý 1. Một request đi qua những đâu

```
Trình duyệt ─► Controller ─► Service ─► Domain ─► Service ─► Adapter ─► PostgreSQL
               HTTP → lệnh   thứ tự     luật                 SQL / JPA
                             các bước   nghiệp vụ
```

| Lớp | Nhiệm vụ | Nằm ở | Ví dụ |
|---|---|---|---|
| **Controller** | Đổi HTTP thành lệnh. Không có luật nghiệp vụ | `infrastructure/restapi` | `CartController` |
| **Service** | Quyết định thứ tự các bước, và chỗ nào là một transaction | `application/service` | `AddCartItemService` |
| **Domain** | Giữ luật: "mỗi dòng giỏ tối đa 5 đôi", "đơn đã hủy không thể giao" | `domain/model` | `Cart`, `Order` |
| **Adapter** | Nói chuyện với thế giới ngoài: database, Stripe, kho ảnh | `infrastructure/adapter` | `CartPersistenceAdapter` |

**Vì sao chia lớp như vậy?** Mỗi lớp đổi vì một lý do khác nhau. Đổi từ JSON sang form không được chạm tới luật giỏ. Đổi từ JPA sang SQL tay không được chạm tới luật giỏ. Luật giỏ đổi (5 đôi thành 10 đôi) thì chỉ sửa một chỗ trong `Cart`. Cách chia này là "hexagonal gọn" của dự án ([ADR-0007](adr/0007-lean-hexagonal-style.md), bài G3.07).

Service không gọi thẳng adapter mà gọi một **interface**, gọi là *port* (`CartRepositoryPort`). Nhờ vậy:

- Unit test thay database bằng bản giả (Mockito), chạy trong mili giây.
- Domain không biết JPA tồn tại. Mở `Cart.java` sẽ không thấy một annotation nào của Spring hay Hibernate.

Hệ quả cần nhớ: `Cart` (luật) và `CartJpaEntity` (hình dạng của bảng) là **hai class khác nhau**. Adapter tự chép qua lại giữa hai bên. Vì Hibernate không theo dõi `Cart`, **sửa `cart` xong phải gọi `carts.save(cart)`**. Quên `save` là mất thay đổi, không có lỗi nào báo.

Các module (`catalog`, `inventory`, `cart`, `ordering`, `payment`, …) chỉ được gọi nhau qua `application` (use case), không đọc bảng của nhau. `ArchitectureTest` kiểm luật này mỗi lần build. Lý do: muốn sau này tách một module ra service riêng thì ranh giới phải có sẵn từ hôm nay ([ADR-0011](adr/0011-bounded-contexts.md)).

### Ý 2. Transaction: cùng có hoặc cùng không

`@Transactional` trên một method nghĩa là mọi câu ghi bên trong **hoặc cùng thành công (commit), hoặc cùng bị hủy (rollback)**. Method ném `RuntimeException` ra ngoài là rollback.

Ví dụ: đặt đơn ghi 5 bảng (đơn, dòng đơn, kho, giỏ, outbox). Câu thứ 4 lỗi thì 3 câu trước **tự biến mất**. Không cần viết code "nếu lỗi thì xóa đơn vừa tạo, trả lại kho vừa giữ". Code dọn dẹp bằng tay luôn sót trường hợp; database thì không.

| Viết trong code | Nghĩa |
|---|---|
| `@Transactional` | Có sẵn transaction thì dùng chung, chưa có thì mở mới |
| `propagation = MANDATORY` | Bắt buộc **đã có** transaction, không thì báo lỗi. Dùng cho việc không được phép chạy lẻ, ví dụ "giữ hàng" chỉ có nghĩa khi đi cùng "tạo đơn" |
| `propagation = REQUIRES_NEW` | Luôn mở transaction riêng, độc lập với bên gọi |

Transaction cũng có giá. Trong lúc nó mở, nó **giữ một kết nối database** (cả app chỉ có vài chục) và **giữ khóa** trên các dòng đã sửa. Vì thế dự án có một luật xuyên suốt: **không gọi mạng (Stripe, kho ảnh, mail) khi đang mở transaction**. Stripe chậm 3 giây thì kết nối và khóa bị giữ 3 giây; vài chục khách cùng lúc là cả shop đứng (bài G4.06).

### Ý 3. Ba con số của kho

| Cột | Nghĩa |
|---|---|
| `on_hand` | Số đôi chưa chốt bán. Đơn COD chốt bán ngay lúc đặt nên `on_hand` giảm luôn, dù đôi giày còn nằm trên kệ tới khi Bình đóng gói |
| `reserved` | Số đôi đã hứa cho một đơn đang chờ (đơn thẻ chưa trả) |
| `on_hand - reserved` | Số đôi **còn bán được** cho người khác |

Từ đây viết kho là `on_hand | reserved`. Kho chỉ đổi qua bốn thao tác. Ví dụ với đơn 2 đôi:

| Thao tác | Khi nào | Kho đổi |
|---|---|---|
| **reserve** (giữ) | Đặt đơn | `10\|0` → `10\|2` |
| **commit** (bán thật) | COD: ngay lúc đặt. Thẻ: khi tiền về | `10\|2` → `8\|0` |
| **release** (nhả) | Đơn thẻ chưa trả mà hết hạn hoặc bị hủy | `10\|2` → `10\|0` |
| **restock** (nhập lại) | Hủy đơn đã bán | `8\|0` → `10\|0` |

**Vì sao cần tới hai cột, không chỉ một cột "còn lại"?** Với đơn thẻ, shop chưa biết An có trả hay không. Trừ thẳng vào "còn lại" thì lúc An bỏ đi, shop phải nhớ cộng lại bao nhiêu, cho ai. Tách `reserved` ra thì "đang hứa" và "đã bán" là hai chuyện riêng: hết hạn chỉ cần trừ `reserved`, `on_hand` không bao giờ bị đụng sai.

### Ý 4. Khóa dòng

Khi một transaction `UPDATE` một dòng, PostgreSQL **khóa dòng đó** tới khi transaction kết thúc. Transaction khác muốn `UPDATE` cùng dòng phải **đứng chờ**. Khi được đi tiếp, nó **kiểm lại điều kiện `WHERE` trên dữ liệu mới nhất**, không phải dữ liệu lúc nó bắt đầu.

Vế in đậm là thứ chặn bán quá số hàng ở chương 5. Ghi nhớ nó: chương 5 sẽ chạy từng bước một ví dụ.

Có **ba cách** chống hai người ghi đè nhau. Dự án dùng cả ba, mỗi cách cho một kiểu bài toán:

| Cách | Ý tưởng | Dùng khi | Ví dụ |
|---|---|---|---|
| **Điều kiện trong câu ghi** | `UPDATE … WHERE còn đủ`; trúng 0 dòng là thua | Luật gói được trong một câu SQL | Giữ hàng (chương 5) |
| **Optimistic lock** (cột `version`) | Không khóa trước; lúc ghi kiểm `version` còn như lúc đọc không | Hiếm khi đụng nhau, đụng thì báo người dùng | Giỏ (chương 3, 13), đơn (chương 14) |
| **Pessimistic lock** (`SELECT … FOR UPDATE`) | Khóa trước rồi mới đọc | Phải đọc, tính trong Java, rồi mới ghi | Sổ địa chỉ (chương 11), phiếu đăng nhập (chương 9) |

Bài G4.07 có so sánh chi tiết.

### Ý 5. Việc nào chạy kiểu nào

Code có việc chạy ngay, có việc `@Async`, có outbox + RabbitMQ, có cron. Không phải sở thích: mỗi việc được xếp chỗ bằng **hai câu hỏi**.

1. **Việc này hỏng hoặc chậm thì đơn của An có được phép sai không?**
2. **Ngay sau khi bấm, An có nhìn thấy kết quả của việc này không?**

| Trả lời | Cách làm | Ví dụ |
|---|---|---|
| Không được sai, hoặc An thấy kết quả ngay | **Đồng bộ**, chung transaction | Lưu đơn, giữ hàng, bỏ hàng khỏi giỏ (chương 5), ghi đã trả tiền (chương 12), hàng của đơn chưa trả về giỏ (chương 13) |
| Được trễ vài giây, **không được mất**, không ai đứng chờ | **Outbox + RabbitMQ** | Gửi xác nhận, cộng số bán (chương 6) |
| Được trễ, **mất cũng chịu được** vì người dùng tự làm lại | **`@Async`** | Email quên mật khẩu: không thấy thư thì An xin lại (chương 15) |
| **Không ai bấm gì**, tới giờ thì làm | **Cron** (`@Scheduled`) | Đơn thẻ quá 15 phút (chương 13), hoàn tiền còn nợ (chương 14), dọn dữ liệu cũ (chương 17) |

Bảng này là chìa khóa để hiểu vì sao REV-07 đưa "bỏ hàng khỏi giỏ" từ outbox vào transaction đặt đơn: câu 2 trả lời "có", An nhìn mini-cart ngay sau khi bấm.

---

# Tuần 1: đôi giày đầu tiên

## Chương 1. Bình đưa giày ra bán

### Chuyện gì xảy ra

Sáng thứ Hai, Bình nhập mẫu Evo Runner. Việc này mất cả buổi: gõ thông tin, thêm màu, chờ ảnh, thêm size, nhập 10 đôi vào kho. Trong lúc đó khách **không được thấy** một sản phẩm dở dang (không ảnh, không size, không giá).

Vì vậy sản phẩm có vòng đời ba trạng thái:

```
DRAFT (nháp) ──publish──► PUBLISHED (đang bán) ──archive──► ARCHIVED (ngừng bán)
                               ▲                                  │
                               └────────────publish───────────────┘
```

| Bước | Request (dưới `/api/v1/admin`) | Kết quả |
|---|---|---|
| 1 | `POST /products` | Sản phẩm `DRAFT` |
| 2 | `POST /products/{id}/colorways` | Thêm màu, giá |
| 3 | `POST /media/presigned-upload`, rồi `PUT /colorways/{id}/images` | Tải và gắn ảnh |
| 4 | `POST /colorways/{id}/skus` | Thêm size 42, kho `0\|0` |
| 5 | `POST /skus/{id}/stock-adjustments` | Nhập 10 đôi, kho `10\|0` |
| 6 | `POST /products/{id}/publish` | Khách thấy |

Cấu trúc dữ liệu: **Sản phẩm** (Evo Runner) có nhiều **màu** (colorway, mỗi màu một giá, một bộ ảnh), mỗi màu có nhiều **size**. Một màu + một size là một **SKU**: thứ thật sự bán được, có kho riêng.

### Code: tạo bản nháp

📄 [Product.java](../backend/src/main/java/com/strideshop/catalog/domain/model/Product.java), method `draft`

```java
String slug = StringUtils.toSlug(name);        // ① "Evo Runner" → "evo-runner"
return Product.builder()
        .id(UUID.randomUUID())                 // ②
        .slug(slug)
        .status(ProductStatus.DRAFT)           // ③
        …
        .build();
```

- ① `slug` là phần nằm trong URL. Nó được **đặt một lần rồi giữ nguyên**, kể cả khi Bình đổi tên sản phẩm sau này. Lý do: khách đã lưu link, Google đã đánh chỉ mục link; đổi slug là mọi link cũ thành 404. Trùng slug thì 409 `PRODUCT_SLUG_TAKEN`.
- ② Id do **code** sinh, không chờ database cấp số tự tăng. Nhờ vậy tạo được cả sản phẩm, màu, size trong bộ nhớ, biết trước id của từng thứ, rồi mới lưu một lần. Id tự tăng còn để lộ "shop có bao nhiêu sản phẩm"; UUID thì không.
- ③ Mọi câu đọc của khách đều lọc `PUBLISHED`, nên bản nháp tự ẩn mà không cần nhớ "ẩn" ở từng chỗ.

### Code: tải ảnh mà backend không phải ôm file

Ảnh nặng tới 5 MB. Cách dễ nghĩ nhất là trình duyệt gửi ảnh lên backend, backend gửi tiếp lên kho ảnh. Vấn đề: suốt lúc tải, backend giữ một kết nối và giữ cả file trong bộ nhớ. Mười admin tải cùng lúc là 50 MB bộ nhớ và mười luồng bị chiếm.

Nên trình duyệt gửi **thẳng lên kho ảnh**, backend chỉ cấp giấy phép:

```
trình duyệt ──① xin phép───────────► backend
            ◄─② địa chỉ có chữ ký──
            ──③ PUT file───────────► kho ảnh
            ──④ gắn ảnh vào màu────► backend ──⑤ kiểm file──► kho ảnh
```

"Địa chỉ có chữ ký" (presigned URL) là một URL kèm chữ ký số, hết hạn sau 10 phút, chỉ cho phép `PUT` đúng một file vào đúng một chỗ. Ai có URL đó trong 10 phút đó thì tải lên được; hết hạn hay đổi tên file thì chữ ký không còn khớp.

📄 [ChangeColorwayImagesService.java](../backend/src/main/java/com/strideshop/catalog/application/service/ChangeColorwayImagesService.java), bước ④⑤:

```java
command.images().stream().filter(url -> !attached.contains(url))
        .forEach(this::requireUploadedImage);                                  // ①
return transaction.execute(status -> editor.edit(…, command.version(), …));    // ②
```

- ① Hỏi kho ảnh ba điều: file có ở đó không, có quá 5 MB không, và **vài byte đầu có đúng là ảnh không**. Trình duyệt khai `image/png` nhưng gửi một file khác thì lộ ở đây. Không kiểm thì kho ảnh có thể chứa file HTML chạy script, phục vụ từ chính domain của shop.
- ② Kiểm xong mới mở transaction (bằng `TransactionTemplate`, không bằng `@Transactional` trên cả method). Hỏi kho ảnh là gọi mạng; theo luật ở chương 0, không được giữ transaction trong lúc đó.

Backend chỉ nhận URL dạng `/media/products/<uuid>.<đuôi>` của chính nó. **Vì sao không nhận URL bất kỳ rồi tải về kiểm?** Vì người gửi có thể gửi `http://10.0.0.5/admin` và bắt backend gọi vào máy nội bộ mà từ internet không tới được. Lỗ hổng đó tên là **SSRF** (Server-Side Request Forgery).

### Code: thêm size và mở sổ kho cùng lúc

📄 [AddSkuService.java](../backend/src/main/java/com/strideshop/catalog/application/service/AddSkuService.java)

```java
product -> openStock.open(product.addSku(colorwayId, command.size()).getId())
```

Size thuộc module `catalog`, kho thuộc module `inventory`. Hai việc phải cùng có: size có mà kho không có thì đặt đơn lỗi; kho có mà size không có thì kho chứa dòng mồ côi.

`OpenStockUseCase` tạo dòng kho `0|0` và đòi phải có sẵn transaction (`MANDATORY`). Nó chạy **trong** transaction của `catalog`. Trùng size bị từ chối (409) thì transaction rollback, dòng kho vừa tạo cũng biến mất. `MANDATORY` còn là lời nhắc cho người viết code sau: gọi `open` một mình là lỗi ngay khi chạy, không thể "quên" transaction.

### Code: đưa ra bán

```java
public void publish(Instant now) {
    List<Colorway> visible = colorways.stream().filter(c -> !c.isHidden()).toList();
    if (visible.stream().noneMatch(Colorway::isPublishable))          // ①
        throw new ProductNotPublishableException(slug);
    visible.stream().filter(c -> !c.isPublishable()).findFirst()
            .ifPresent(c -> { throw new ColorwayNotReadyException(c.getCode()); });  // ②
    status = ProductStatus.PUBLISHED;
    if (releasedAt == null) releasedAt = now;                         // ③
}
```

Một màu `isPublishable` khi có ảnh **và** có ít nhất một size đang hiện.

- ① Không màu nào đủ: 409 `PRODUCT_NOT_PUBLISHABLE`.
- ② Có màu đủ, nhưng một màu khác đang hiện mà thiếu: 409 `COLORWAY_NOT_READY`, kèm mã màu để Bình biết sửa chỗ nào. Không chặn thì khách thấy một thẻ trống không ảnh.
- ③ Ngày ra mắt chỉ ghi **một lần**. Ngừng bán rồi bán lại thì hàng cũ không được gắn nhãn "Mới" lần nữa.

Cùng lý do đó, thêm màu mới vào sản phẩm **đang bán** thì màu đó bắt đầu ở trạng thái ẩn. Đủ ảnh, đủ size rồi Bình mới bật lên.

Trang của khách nằm trong cache của Next.js (render một lần, phục vụ nhiều lần). Lưu xong, trang admin gọi `/admin/products/{id}/refresh-shop` để bỏ bản cũ trong cache, nên khách thấy ngay, không phải chờ cache hết hạn.

### Vì sao luật nằm trong `publish()` mà không nằm trong service?

Hãy thử cách khác: service kiểm điều kiện rồi gọi `product.setStatus(PUBLISHED)`. Hôm nay chỉ có một service gọi, nên đúng. Ba tháng sau có thêm "đưa ra bán theo lịch" và "nhập hàng loạt bằng CSV". Mỗi chỗ phải nhớ chép đủ ba điều kiện. Quên một chỗ là có sản phẩm thiếu ảnh trên trang chủ.

Đặt luật trong `publish()` và **không có `setStatus()` công khai** thì không còn đường nào đi vòng. Gọi từ đâu cũng phải qua cùng một cửa kiểm.

### Học từ đoạn code này

- **Luật nằm trong domain, không nằm trong service.** Object tự bảo vệ trạng thái của nó.
- **Presigned URL** là cách chuẩn để nhận file lớn: server ký giấy phép, client tải thẳng lên kho.
- **Kiểm nội dung file, không tin `Content-Type`** client khai.
- `Optional.ifPresent`, `stream().noneMatch(…)`: đọc như câu tiếng Anh, thay cho vòng `for` kèm biến cờ.

> **Kho sau chương 1:** `10 | 0`

---

## Chương 2. An xem hàng

### An tìm giày và lưu một màu

Gõ từ hai ký tự, An thấy tối đa tám gợi ý từ /search/suggestions. Nhấn Enter với “giay chay bo”, web giữ từ khóa trong URL rồi gọi /products và /products/facets song song. Chọn màu đen vẫn thấy số lượng màu trắng vì mỗi nhóm đếm bỏ điều kiện của chính nó. Các nhóm khác vẫn tính điều kiện màu đen.

[ADR-0017](adr/0017-search-in-postgresql.md) mô tả chỉ mục PostgreSQL. Dữ liệu tìm kiếm có thể chậm một lượt lập chỉ mục nên kho được kiểm tra lại khi mua. Nhấn tim lưu mã phối màu vào trình duyệt. Khi đăng nhập, server gộp theo tài khoản và mã. Xem [ca kiểm thử](../e2e/tests/search.spec.ts).

### Chuyện gì xảy ra

Thứ Ba, An mở web, bấm menu "Giày nam", lọc màu đen, size 42, rồi bấm vào Evo Runner.

| An làm | Request |
|---|---|
| Mở menu | `GET /api/v1/categories/tree` |
| Xem danh sách có lọc | `GET /api/v1/products?…` |
| Mở một đôi | `GET /api/v1/products/EVO1` (mã màu) |

Đây là phần **chỉ đọc**. Không có tiền, không có kho bị đổi. Độ khó ở đây là **nhanh** và **đúng thứ cần hiện**.

### Code: dựng cây menu

Bảng `catalog.category` lưu phẳng, mỗi dòng có `parent_id` trỏ tới cha. Menu cần dạng cây.

📄 [CategoryQueryService.java](../backend/src/main/java/com/strideshop/catalog/application/service/CategoryQueryService.java), method `getTree`

```java
List<Category> all = categories.findAll().stream()
        .filter(category -> !category.isHidden()).toList();          // ①
Map<UUID, List<Category>> childrenByParent = all.stream()
        .filter(category -> !category.isRoot())
        .collect(Collectors.groupingBy(Category::getParentId));      // ②
return all.stream().filter(Category::isRoot)
        .sorted(SIBLING_ORDER)
        .map(root -> toNode(root, childrenByParent))                 // ③
        .toList();
```

- ① **Một** câu SQL lấy tất cả danh mục, bỏ cái đang ẩn.
- ② Nhóm theo cha, thành một map: `{Nam → [Giày, Áo], Giày → [Chạy bộ, Leo núi]}`.
- ③ `toNode` tìm con trong map rồi tự gọi lại chính nó cho từng con (đệ quy). Mọi việc còn lại diễn ra trong bộ nhớ.

**Cách dễ nghĩ hơn:** lấy danh mục gốc, rồi với mỗi danh mục thì hỏi database "con của mày là ai". 200 danh mục là 201 câu SQL. Mỗi câu chỉ 1 ms nhưng cộng lại là 200 ms cho một cái menu. Lỗi này tên là **N+1** (một câu lấy danh sách + N câu lấy chi tiết). Cách chữa chung: lấy hết một lần, ghép trong bộ nhớ.

### Code: danh sách có lọc

📄 [ProductListingJdbcAdapter.java](../backend/src/main/java/com/strideshop/search/infrastructure/adapter/ProductListingJdbcAdapter.java)

```java
conditions.add("p.status = 'PUBLISHED'");                              // ①
if (!criteria.colors().isEmpty()) {
    conditions.add("c.color_families && CAST(:colors AS text[])");     // ②
    params.put("colors", criteria.colors().toArray(String[]::new));    // ③
}
```

- ① Luôn có mặt, không phụ thuộc bộ lọc: khách không bao giờ thấy bản nháp.
- ② `&&` trong PostgreSQL là "hai mảng có phần tử chung". Chọn đen và trắng thì ra giày có đen **hoặc** trắng (trong cùng một nhóm lọc là `OR`). Các nhóm khác nhau (màu, size, giá) nối bằng `AND`. Đây cũng là cách mọi shop lớn lọc.
- ③ Giá trị khách gửi đi qua **tham số** `:colors`, không nối vào chuỗi SQL. Nối chuỗi thì khách gửi `colors=x'); DROP TABLE …` là xong. Lỗi đó tên là **SQL injection**. Tham số được database coi là dữ liệu, không bao giờ là lệnh.

Câu SQL chia hai tầng. Tầng trong chỉ chọn 24 id của trang hiện tại. Tầng ngoài mới tính ảnh, nhãn, "hết hàng" cho **đúng 24 dòng đó**. Viết một tầng thì phải tính "hết hàng" cho mọi SKU khớp bộ lọc rồi mới cắt trang. Tách ra giảm từ 17 ms còn 2,6 ms ([số đo](perf/plp-query.md)).

`ORDER BY` luôn kết thúc bằng `c.id`. **Vì sao?** Mười đôi cùng giá 1.200.000 ₫ mà chỉ sắp theo giá thì PostgreSQL được phép trả chúng theo bất kỳ thứ tự nào, và hai lần hỏi có thể ra hai thứ tự khác nhau. Trang 1 và trang 2 khi đó chồng lên nhau: An thấy một đôi hai lần và không bao giờ thấy một đôi khác. Thêm một tiêu chí duy nhất ở cuối thì thứ tự luôn cố định.

Danh sách nằm ở module `search`, đọc từ một **read model** riêng ghép sẵn dữ liệu của `catalog` và `inventory`. Đây là ngoại lệ duy nhất cho luật "module không JOIN bảng của nhau", có lý do ghi ở [ADR-0008](adr/0008-search-read-model.md): trang danh sách là trang nóng nhất, và nó cần dữ liệu của hai module trong một câu.

### Code: trang chi tiết

📄 [ProductQueryService.java](../backend/src/main/java/com/strideshop/catalog/application/service/ProductQueryService.java)

```java
Product product = products.findByColorwayCode(colorwayCode)
        .filter(p -> p.getStatus() == ProductStatus.PUBLISHED)                        // ①
        .orElseThrow(() -> new ProductNotFoundException(colorwayCode));
…
Map<UUID, Availability> levels = availability.levelsOf(skuIds);                       // ②
```

- ① Bản nháp trả **404 giống hệt mã không tồn tại**. Trả "403 chưa bán" là để lộ "shop sắp bán mẫu này", thông tin đối thủ rất muốn biết.
- ② `catalog` không đọc bảng của `inventory` mà **hỏi qua use case**, gửi một lượt cả danh sách SKU (không hỏi từng SKU, lại để tránh N+1). Câu trả lời là enum `Availability` (`IN_STOCK`, `LOW`, `OUT`), không phải số tồn kho thật và không phải chuỗi:
  - Không phải số thật: khách chỉ cần biết "còn / sắp hết / hết", đối thủ thì muốn biết shop còn bao nhiêu.
  - Không phải chuỗi: so `== Availability.OUT` mà gõ sai thì **không biên dịch**; so `"OUT".equals(…)` mà gõ `"0UT"` thì im lặng ra `false` mãi mãi.

An chọn size 42 rồi bấm sang màu khác: size vẫn được chọn. Size nằm trên URL (`?size=42`), ghi bằng `history.replaceState` nên không tải lại trang và không thêm một bước vào nút "Back"; link của các màu mang theo nó. 📄 [purchase-panel.tsx](../frontend/src/features/catalog/components/purchase-panel.tsx), hàm `rememberSize`. Để trên URL còn có lợi: An gửi link cho bạn thì bạn mở ra đúng size đó.

### Học từ đoạn code này

- **Ghi bằng JPA, đọc phức tạp bằng SQL viết tay.** Danh sách chỉ để hiển thị, ghép nhiều bảng, cần vài cột. Dựng cả object `Product` với mọi màu, mọi size cho việc đó là thừa và chậm.
- **`Optional` nối chuỗi**: `find → filter → orElseThrow` gói ba trường hợp (không có, bị ẩn, có) vào ba dòng, không có `if (x == null)`.
- **Phân trang phải có thứ tự toàn phần** (luôn kết thúc bằng một cột duy nhất).
- **Đừng trả nhiều hơn mức người xem cần**: enum mức tồn thay cho số tồn.

---

## Chương 3. An bỏ vào giỏ

### Chuyện gì xảy ra

An chọn size 42, số lượng 2, bấm "Thêm vào giỏ". Request: `POST /api/v1/cart/items` với `{"skuId": "…", "quantity": 2}`. An chưa có tài khoản, nên server phải nhận ra "giỏ của An" mà không có đăng nhập.

### Code: trình duyệt cộng số trước khi server trả lời

Nếu đợi server trả lời mới đổi số trên biểu tượng giỏ, An bấm xong phải chờ vài trăm mili giây mới thấy gì đó xảy ra. Nên trình duyệt **đoán trước**: cộng ngay, sai thì sửa.

📄 [use-cart.ts](../frontend/src/features/cart/hooks/use-cart.ts), hook `useAddToCart`

```ts
scope: CART_WRITES,                                                              // ⓪ { id: 'cart' }
onMutate: async ({ quantity = 1 }) => {
  await queryClient.cancelQueries({ queryKey: cartKeys.count });                 // ①
  queryClient.setQueryData<number>(cartKeys.count, (n) => (n ?? 0) + quantity);  // ②
},
onError: (error, { quantity = 1 }) => {
  queryClient.setQueryData<number>(cartKeys.count, (n) => Math.max(0, (n ?? 0) - quantity));  // ③
},
onSuccess: (cart) => storeCart(cart),                                            // ④
```

- ⓪ Mọi lượt sửa giỏ của một tab (thêm, đổi số lượng, xóa) **xếp hàng**: lượt sau chờ lượt trước xong mới gửi. Hai lợi ích:
  - Câu trả lời không bao giờ về lộn thứ tự, nên câu về sau cùng luôn là giỏ mới nhất.
  - Khách chưa có giỏ bấm đúp: lượt thứ hai đi **sau khi** lượt đầu đã nhận cookie `cart_id`, nên dùng chung giỏ. Không xếp hàng thì cả hai cùng đi khi chưa có cookie, server tạo hai giỏ, trình duyệt giữ cookie của giỏ về sau, mất một món (TD-22).
- ① Dừng lần tải số đếm đang dở, kẻo nó về sau và ghi đè số vừa cộng bằng số cũ.
- ② Cộng ngay: An thấy biểu tượng giỏ nhảy từ 0 lên 2.
- ③ Server từ chối (hết hàng, quá 5 đôi) thì **trừ lại đúng phần mình đã cộng**. Vì sao không "nhớ số cũ rồi trả lại"? Trong lúc chờ, một lượt khác có thể đã đổi số; trả về "số cũ" là xóa luôn thay đổi đó.
- ④ Server đồng ý thì lấy giỏ của server làm sự thật (thay cho con số đoán), và báo cho các tab khác (xem "hai tab" ở dưới).

### Code: server xử lý

📄 [AddCartItemService.java](../backend/src/main/java/com/strideshop/cart/application/service/AddCartItemService.java)

```java
@Transactional
public CartView execute(AddCartItemCommand command) {
    Cart cart = finder.find(owner).orElse(null);
    if (cart == null) cart = owner.isSignedIn() ? Cart.forCustomer(…) : Cart.forGuest(now);   // ①
    Map<UUID, SkuSummaryView> skus = skuSummaries.findPublished(skusOf(cart, command.skuId()));
    if (!skus.containsKey(command.skuId())) throw new SkuNotFoundException(…);                 // ②
    if (availability.levelsOf(…).get(command.skuId()) == Availability.OUT)
        throw new SkuOutOfStockException(…);                                                   // ③
    cart.addItem(command.skuId(), command.quantity(), now);                                    // ④
    Cart saved = carts.save(cart);                                                             // ⑤
    return assembler.toView(saved, skus);                                                      // ⑥
}
```

- ① An chưa có giỏ nên tạo mới. Lúc này giỏ mới nằm **trong bộ nhớ**. Giỏ chỉ vào database khi thêm thành công, nên người chỉ xem hàng (và bot) không sinh hàng nghìn dòng giỏ rỗng.
- ② Đôi này có đang bán không? Không thì 404. Không tin `skuId` trình duyệt gửi: nó có thể là của sản phẩm đã ngừng bán, hoặc bịa ra.
- ③ Hết sạch thì 409 ngay. Báo ở đây thì An biết ngay, không phải đợi tới bước thanh toán.
- ④ Luật nằm ở domain, xem ngay dưới.
- ⑤ Lưu. Như chương 0 đã nói, không có dòng này là mất thay đổi.
- ⑥ Ghép tên, ảnh, **giá hiện tại** để trả về. Giỏ trong database **không lưu giá**: giá đổi thì giỏ tự hiện giá mới, không có hai nguồn giá lệch nhau.

📄 [Cart.java](../backend/src/main/java/com/strideshop/cart/domain/model/Cart.java)

```java
public void addItem(UUID skuId, int quantity, Instant now) {
    if (quantity < 1) throw new IllegalArgumentException(…);
    put(new CartLine(skuId, Math.addExact(quantityOf(skuId), quantity)), now);
}
```

Đã có 2 đôi, thêm 2 đôi nữa thì thành **một dòng 4 đôi**, không phải hai dòng. Constructor của `CartLine` tự kiểm giới hạn 5, nên **không có cách nào tạo ra một dòng giỏ 6 đôi**, dù gọi từ đâu: thêm, gộp giỏ, hay đưa hàng của đơn hết hạn về giỏ.

Server trả về cookie `cart_id`, loại `HttpOnly` (JavaScript không đọc được), sống 30 ngày. Từ giờ trình duyệt tự gửi kèm; đó là cách server nhận ra giỏ của An. `HttpOnly` vì nếu trang bị chèn script lạ (XSS), script đó không lấy được cookie để mở giỏ của An từ máy khác.

### Vì sao thêm vào giỏ mà không giữ hàng?

Nếu giữ hàng từ lúc bỏ giỏ, ai đó bỏ 5 đôi vào rồi đi ngủ là chặn người khác mua. Bot bỏ giỏ hàng loạt là "hết hàng" cả shop. Nên chỉ **đặt đơn** mới giữ, và chỉ giữ 15 phút.

Cái giá phải trả: hôm sau mở lại giỏ, hàng có thể đã vơi. Nên mỗi lần đọc giỏ, server so từng dòng với kho. 📄 [StockItem.java](../backend/src/main/java/com/strideshop/inventory/domain/model/StockItem.java), method `coverage`:

```java
int a = available();                                                  // on_hand - reserved
if (a == 0) return StockCoverage.OUT;
return a < quantity ? StockCoverage.SHORT : StockCoverage.IN_STOCK;
```

Có dòng `SHORT` hoặc `OUT` thì web khóa nút thanh toán và nói rõ dòng nào. Mỗi dòng giỏ còn có `maxQuantity = min(5, số còn bán)`: ô số lượng chỉ cho chọn tới đó, và dòng `SHORT` ghi "Chỉ còn N" để An biết sửa thành mấy.

Con số bị **kẹp ở 5**: còn 3 thì nói 3 (An cần biết để sửa), còn 300 thì vẫn chỉ nói 5. An không cần biết 300; bot của đối thủ thì rất muốn. 📄 [CartLineView.java](../backend/src/main/java/com/strideshop/cart/application/dto/CartLineView.java)

### Sửa và xóa dòng

`PATCH /cart/items/{skuId}` là **đặt thành**, `POST /cart/items` là **cộng thêm**. Gửi `PATCH quantity=2` hai lần vẫn là 2; gửi `POST quantity=2` hai lần là 4. Vì vậy trang giỏ (nơi An chọn số lượng) dùng `PATCH`: mạng chập chờn, trình duyệt gửi lại, kết quả vẫn đúng.

### An sửa giỏ ở hai tab cùng lúc thì sao?

Có hai lớp, mỗi lớp lo một việc:

**Lớp 1: hai lần ghi chồng nhau không đè nhau.** Bảng `cart.cart` có cột `version`. Hibernate lưu bằng:

```sql
UPDATE cart.cart SET …, version = 8 WHERE id = ? AND version = 7
```

| # | Tab A | Tab B |
|---|---|---|
| 1 | đọc giỏ, version 7 | đọc giỏ, version 7 |
| 2 | ghi `WHERE version = 7`: trúng 1 dòng, version thành 8 | |
| 3 | commit | ghi `WHERE version = 7`: **0 dòng** (đã là 8) → 409 |

Lưu ý: request sửa giỏ **không gửi kèm** version mà màn hình đang thấy. Nên nếu tab B gửi `PATCH quantity=3` *sau khi* tab A đã commit, B đọc version 8 và ghi đè 4 thành 3. Với sửa số lượng, xóa dòng, **người bấm sau cùng thắng**. Đây là lựa chọn có chủ ý: sửa giỏ không có hại gì, An nhìn thấy kết quả ngay và sửa lại được. Chỉ lúc **đặt đơn** (có tiền) mới so version màn hình đã thấy (`expectedCartVersion`, chương 5).

**Lớp 2: màn hình không giữ giỏ cũ.** Sửa giỏ xong, tab báo cho các tab khác qua `BroadcastChannel` (kênh nói chuyện giữa các tab cùng trang web); tab đang mở giỏ hay checkout đọc lại ngay. 📄 [cart-sync.ts](../frontend/src/features/cart/lib/cart-sync.ts), [CartSync](../frontend/src/features/cart/components/cart-sync.tsx). Giỏ và báo giá cũng không bao giờ được coi là "còn mới" trong cache (`staleTime: 0`): mở trang, quay lại tab là hỏi lại server.

Cột `version` này còn làm thêm một việc quan trọng ở chương 5 và chương 13: nó là thứ duy nhất chặn hai tab đặt cùng một giỏ.

### Học từ đoạn code này

- **Optimistic update** (ở trình duyệt): đoán trước cho nhanh, sai thì sửa lại. Chỉ dùng khi đoán sai không gây hại. Trang giỏ đổi số lượng thì *không* đoán, vì kéo theo tổng tiền.
- **Optimistic lock** (ở database): không khóa trước, chỉ kiểm `version` lúc ghi. Hai khái niệm khác nhau, chỉ giống tên.
- **Kiểm trong constructor**: object đã tạo ra được thì luôn hợp lệ.
- **`PUT`/`PATCH` "đặt thành" an toàn khi gửi lại; `POST` "cộng thêm" thì không.**
- `Math.addExact` ném lỗi khi tràn số, thay vì âm thầm ra số âm.

> **Sau chương 3:** `cart_line` có (size 42, **2**). Kho **không đổi**: `10 | 0`

---

## Chương 4. Tính tiền

### Chuyện gì xảy ra

An vào `/checkout`, thấy tóm tắt: 2 × 1.200.000 = 2.400.000 ₫, phí giao 0 ₫. Request: `POST /api/v1/checkout/quote` với `{"shippingMethod": "STANDARD"}`.

**Trong body không có giá, không có danh sách hàng.** Server tự lấy giỏ từ cookie, tự tra giá, tự tính.

### Code

📄 [QuoteCheckoutService.java](../backend/src/main/java/com/strideshop/ordering/application/service/QuoteCheckoutService.java)

```java
CartContentsView cart = cartQuery.contents(command.cartId());        // ① hỏi module cart
if (cart.items().isEmpty()) throw new CartEmptyException();
Map<UUID, SkuSummaryView> skus = skuSummaries.findPublished(…);      // ② hỏi module catalog
if (!unavailable.isEmpty()) throw new CartItemUnavailableException(unavailable);
stock.requireOrderable(quantities);                                  // ③ hỏi module inventory
PriceQuoteView price = pricing.quote(new QuotePriceCommand(…));      // ④ hỏi module pricing
```

`ordering` là **người điều phối**: hỏi bốn module qua use case của họ, không đụng bảng của họ.

| Bước | Hỏi ai | Câu hỏi | Sai thì |
|---|---|---|---|
| ① | `cart` | Giỏ có gì, ở phiên bản nào? | Giỏ trống: 409 `CART_EMPTY` |
| ② | `catalog` | Giá **lúc này** là bao nhiêu, món nào đã ngừng bán? | Có món ngừng bán: 409 `CART_ITEM_UNAVAILABLE`, kèm danh sách |
| ③ | `inventory` | Kho có đủ cho từng dòng không? | 409 `INSUFFICIENT_STOCK`, kèm dòng thiếu |
| ④ | `pricing` | Cộng tiền hàng, giảm giá, phí giao | — |

**Vì sao kiểm kho ở ③ (REV-08)?** Trước đó An phải gõ xong địa chỉ, sang bước thanh toán, bấm "Đặt hàng" mới biết "size 42 chỉ còn 1". Cảm giác rất tệ: mất công rồi mới bị từ chối. Giờ thiếu thì web báo ngay ở bước đầu và mời về giỏ sửa.

Nhưng nhớ: báo giá **không giữ hàng**. Đủ lúc này vẫn có thể thiếu lúc đặt (người khác vừa mua). Bước ③ chỉ để **báo sớm** cho dễ chịu. Chốt chặn thật nằm ở chương 5, trong câu `UPDATE` có khóa dòng.

📄 [PriceCalculator.java](../backend/src/main/java/com/strideshop/pricing/domain/service/PriceCalculator.java)

```java
List.of(new SubtotalRule(), new PromoCodeRule(), new ShippingRule(shipping))
//      2.400.000           − 0 (chưa có mã)     2.400.000 ≥ 2.000.000 → miễn phí

for (PricingRule rule : rules) rule.apply(context, breakdown);
```

Mỗi luật là một class, chạy lần lượt trên cùng một bảng tính (`breakdown`). Thứ tự quan trọng: phí giao (30.000 ₫, miễn từ 2.000.000 ₫) xét trên số tiền **sau giảm giá**, nên đứng cuối. Đặt nó trước mã giảm giá thì An mua 2.100.000, dùng mã giảm 200.000, vẫn được miễn phí giao dù chỉ trả 1.900.000.

Báo giá trả thêm `cartVersion`: phiên bản của giỏ đã ra các dòng trên. Web giữ con số này và gửi lại lúc đặt đơn. Chương 5 giải thích vì sao nó quan trọng.

Hai con số 30.000 và 2.000.000 còn hiện ở dải thông báo, chân trang, trang chi tiết. Web **không ghi cứng** chúng mà hỏi `GET /api/v1/checkout/shipping-policy` (cache 5 phút). Ghi cứng ở frontend thì hôm nào shop đổi mức miễn phí, web nói "miễn phí từ 2 triệu" trong khi server tính phí: khách thấy bị lừa. Một nguồn sự thật, mọi chỗ đọc từ đó. 📄 [GetShippingPolicyService.java](../backend/src/main/java/com/strideshop/pricing/application/service/GetShippingPolicyService.java)

### Vì sao server tự tính?

Ai cũng sửa được request bằng công cụ của trình duyệt (F12 → Network → sửa và gửi lại). Nhận giá từ trình duyệt là cho khách tự đặt giá: gửi `"price": 1` là mua giày 1 đồng.

Nên số An thấy ở đây chỉ để **xem**. Lúc đặt đơn, server **tính lại từ đầu**, không dùng lại kết quả báo giá. Trình duyệt chỉ gửi kèm tổng tiền nó đang hiện, và server chỉ dùng con số đó để **so** (chương 13, chuyện A).

### Học từ đoạn code này

- **Không tin client** về giá, quyền, trạng thái. Client chỉ được nói *muốn gì*, server quyết *được gì*.
- **Chuỗi luật** (`List<PricingRule>`): thêm luật mới là thêm một class và một phần tử, không sửa một hàm `if` dài. Mỗi luật là một chiến lược nhỏ, xếp thành chuỗi (bài G3.05, các mẫu hành vi).
- **Tiền là số nguyên** theo đơn vị nhỏ nhất (`Money`). Dùng `double` thì `0.1 + 0.2` ra `0.30000000000000004`.
- **Báo sớm để dễ chịu, chốt muộn để chắc chắn**: kiểm kho ở báo giá, giữ kho ở đặt đơn.

---

## Chương 5. An đặt đơn COD

**Đây là chương quan trọng nhất.** Đặt đơn là lúc tiền, hàng và lời hứa với khách gặp nhau. Ba câu hỏi phải trả lời được:

1. An bấm hai lần (hoặc mạng rớt, trình duyệt gửi lại) thì sao?
2. Hai người mua cùng đôi cuối cùng thì sao?
3. Lỗi giữa chừng thì sao?

### Chuyện gì xảy ra

An nhập địa chỉ, chọn "Trả khi nhận hàng", bấm "Đặt hàng". Request:

```http
POST /api/v1/checkout/orders
Idempotency-Key: 7d4f1c1e-0b5a-4a0e-9a53-6a7c2b0f2d11

{ "email": "an@example.com", "shippingAddress": { … }, "shippingMethod": "STANDARD",
  "paymentMethod": "COD",
  "expectedTotal": { "amount": 2400000, "currency": "VND" },
  "expectedCartVersion": 7 }
```

Ba thứ đáng chú ý trong request:

| Thứ | Là gì | Để làm gì |
|---|---|---|
| `Idempotency-Key` | Một UUID trình duyệt sinh cho **lượt đặt** này | Câu hỏi 1: bấm hai lần chỉ ra một đơn |
| `expectedTotal` | Tổng tiền An đang thấy trên màn hình | So với tổng server tính lại: giá đổi thì hỏi lại An |
| `expectedCartVersion` | `cartVersion` của báo giá An đang thấy | So với giỏ hiện tại: giỏ đổi ở tab khác thì hỏi lại An |

Toàn bộ đường đi:

```
IdempotencyFilter                  chặn bấm hai lần (câu hỏi 1)
 └► CheckoutController
     └► PlaceOrderService          ══ TRANSACTION BẮT ĐẦU ══
             1. tính lại tiền; so giỏ và tổng với thứ An đã thấy
             2. khóa dòng kho
             3. chép lại tên, giá
             4. tạo đơn
             5. giữ hàng           kho 10 | 2       (câu hỏi 2)
             6. lưu đơn
             7. bỏ 2 đôi khỏi giỏ  giỏ 2 → 0
             8. bán thật           kho  8 | 0
             9. ghi giấy nhớ cho việc phụ (chương 6)
            10. cất câu trả lời cho Idempotency-Key
                                   ══ COMMIT ══     (câu hỏi 3: tất cả hoặc không gì cả)
```

Mười bước, **một** transaction. Đọc chậm sơ đồ này một lần nữa: phần còn lại của chương chỉ giải thích từng mũi tên.

### Câu hỏi 1: An bấm hai lần thì sao?

Kịch bản thật: An bấm, server tạo đơn xong, nhưng wifi rớt **trước khi câu trả lời về tới**. Trình duyệt báo lỗi mạng. An không biết đơn đã có hay chưa, nên bấm lại. Không có gì chặn thì thành **hai đơn, hai lần trừ kho**, và An nhận hai đôi giày ở cửa.

Vấn đề cốt lõi: với server, lần bấm thứ hai trông **y hệt** một lần mua mới. Phải có cách nói "đây vẫn là lần mua lúc nãy".

**Ý tưởng:** mỗi *lượt đặt* có một mã. Server nhớ mã nào đã xử lý và đã trả lời gì. Gặp lại mã cũ thì trả lại câu trả lời cũ, không làm lại.

**Trình duyệt sinh mã.** 📄 [idempotency-key.ts](../frontend/src/features/ordering/lib/idempotency-key.ts)

```ts
const print = fingerprint(body);                                   // ①
if (current?.fingerprint === print) return current.key;            // ② vẫn lượt cũ → mã cũ
const attempt = { key: crypto.randomUUID(), fingerprint: print };  // ③ lượt mới → mã mới
```

"Cùng một lượt" nghĩa là **cùng body**. Body đã mang `expectedCartVersion`, nên:

| An làm | Body | Mã |
|---|---|---|
| Bấm lại sau khi mất mạng | Giống hệt | **Mã cũ**: server trả đơn đã tạo |
| Sửa địa chỉ rồi bấm | Khác | Mã mới: một lượt đặt mới |
| Sửa giỏ rồi bấm | Khác (`expectedCartVersion` đổi) | Mã mới |

Không cần cơ chế riêng nào để "nhớ giỏ": body tự mang dấu vết đó.

**Server giành mã.** Một filter đứng trước controller, chạy trước mọi thứ. 📄 [IdempotencyStore.java](../backend/src/main/java/com/strideshop/common/web/idempotency/IdempotencyStore.java), method `claim`:

```sql
INSERT INTO common.idempotency_key (idempotency_key, endpoint, request_hash, status, created_at)
VALUES (?, ?, ?, 'IN_PROGRESS', ?) ON CONFLICT DO NOTHING
```

Thêm được **1 dòng**: mình là người đầu tiên, xử lý tiếp. Thêm được **0 dòng**: đã có người dùng mã này, đọc dòng đó xem tình trạng. Hai request tới cùng một mili giây thì khóa chính của bảng vẫn chỉ cho **một** bên thêm được.

| Người đến sau | Nhận được |
|---|---|
| Cùng mã, lần đầu **đã xong** | **Đúng câu trả lời cũ** (cùng status, cùng body, cùng mã đơn), kèm header `Idempotent-Replayed: true` |
| Cùng mã, lần đầu **đang chạy** | 409 `REQUEST_IN_PROGRESS`; web giữ nguyên mã, báo An chờ vài giây rồi bấm lại (bấm lại vẫn an toàn) |
| Cùng mã, lần đầu **bỏ dở** quá 2 phút | Lấy lại mã, xử lý như lần đầu |
| Cùng mã, nội dung **khác** | 422 `IDEMPOTENCY_KEY_REUSED`: mã này đã dùng cho việc khác |

Câu trả lời 4xx cũng được cất (ví dụ "hết hàng"): gửi lại mã cũ thì nhận lại đúng câu "hết hàng" đó. Muốn thử lại sau khi sửa giỏ thì body đổi, mã cũng đổi theo. Riêng 5xx (lỗi của server) thì mã bị xóa, gửi lại được xử lý lại: lỗi của server không nên bị "ghi nhớ" như một câu trả lời.

**Vì sao không `SELECT` xem có chưa rồi mới `INSERT`?**

| # | Request A | Request B |
|---|---|---|
| 1 | `SELECT`: chưa có | |
| 2 | | `SELECT`: chưa có |
| 3 | `INSERT`, xử lý, tạo đơn | |
| 4 | | `INSERT`, xử lý, tạo đơn **thứ hai** |

Cả hai cùng hỏi, cùng thấy "chưa có", rồi cùng làm. Lỗi này tên là **check-then-act** (kiểm rồi làm): giữa lúc kiểm và lúc làm, thế giới đã đổi. Cách chữa: để database quyết bằng **một câu** duy nhất, vì database đảm bảo một câu không bị chen ngang (bài G4.12).

**Vì sao cất câu trả lời (bước 10) chung transaction với đơn?** Nếu cất **sau** commit, app chết đúng giữa hai việc thì: đơn có rồi, mà mã vẫn kẹt ở `IN_PROGRESS`. An gửi lại chỉ nhận 409 "đang xử lý" mãi, không bao giờ biết mã đơn của mình. Cất trong cùng transaction thì hai việc cùng có hoặc cùng không (TD-14). 📄 `IdempotentResponseRecorder`.

**Còn app chết giữa chừng, trước khi đơn kịp commit?** Transaction rollback: không có đơn, không có câu trả lời nào để cất. Nhưng câu giành mã đã tự commit từ trước (nó phải commit ngay, để request trùng chạy song song thấy được), nên mã nằm lại ở `IN_PROGRESS`. Trước REV-08 nó kẹt tới khi hết 24 giờ. Giờ câu giành mã xóa luôn mã `IN_PROGRESS` quá 2 phút:

```sql
DELETE FROM common.idempotency_key
WHERE idempotency_key = ? AND endpoint = ?
  AND (created_at < ? OR (status = 'IN_PROGRESS' AND created_at < ?))   -- quá 24 giờ, hoặc bỏ dở quá 2 phút
```

Vì sao 2 phút? Đặt đơn bình thường xong trong vài trăm mili giây, chậm nhất vài giây. Một mã `IN_PROGRESS` quá 2 phút chắc chắn là của một request đã chết. Mã đã `DONE` thì **không bao giờ** bị lấy lại trước 24 giờ: đơn đã có, gửi lại phải nhận đúng đơn đó.

**Sao không gộp câu giành mã vào luôn transaction của đơn?** Khi đó app chết thì dòng `IN_PROGRESS` rollback theo đơn, khỏi cần mốc 2 phút. PostgreSQL cũng cho làm vậy: dòng mã chưa commit thì request trùng không thấy, nhưng `INSERT … ON CONFLICT` của nó sẽ **đứng chờ** lần đầu xong rồi mới chạy tiếp:

| # | Request A (lần đầu) | Request B (gửi lại cùng mã) |
|---|---|---|
| 1 | Giành mã (chưa commit), bắt đầu đặt đơn | |
| 2 | … giữ hàng, tạo đơn … | Giành cùng mã → **đứng chờ** A |
| 3a | Commit: mã `DONE` kèm câu trả lời | Chạy tiếp: trùng → đọc `DONE` → trả đúng đơn cũ |
| 3b | *hoặc* app chết → rollback, mã biến mất | Chạy tiếp: giành được → đặt đơn như lần đầu |

Cách này không sai. Dự án không chọn nó vì ba cái giá:

1. **Request trùng phải chờ, và giữ tài nguyên trong lúc chờ.** B giữ một luồng HTTP và một kết nối database suốt lúc A chạy. Mạng chập chờn thì người ta bấm lại nhiều lần: mười lần bấm là mười kết nối đứng chờ một đơn, trong khi pool chỉ có vài chục. Tách ra thì B nhận 409 ngay, không giữ gì: **từ chối nhanh** thay vì chờ.
2. **Mất khả năng lưu câu trả lời 4xx.** Lỗi nghiệp vụ (`INSUFFICIENT_STOCK`, `PRICE_CHANGED`) là exception, mà exception thì rollback, kéo theo cả dòng mã. Gửi lại cùng mã sẽ không còn nhận được đúng câu "hết hàng" cũ như hợp đồng ở [docs/06](06-api-design.md). Muốn giữ hợp đồng đó thì phải thêm một transaction riêng để lưu 4xx, tức là lại thành hai transaction.
3. **Filter là cơ chế dùng chung, đứng ngoài service.** `IdempotencyFilter` chạy trước controller cho mọi URL đã đăng ký (đặt đơn, chỉnh kho). Transaction của đơn thì mở và đóng bên trong `PlaceOrderService`, trước khi filter thấy response. Gộp thì phải chọn một trong hai cách, cách nào cũng tệ hơn:
   - Mở transaction từ filter, bao cả request (ghi JSON, exception handler…). Rất dễ vô tình gọi mạng trong lúc đang mở transaction, trái luật ở chương 0.
   - Chuyển việc giành mã vào từng service: mỗi endpoint tự làm idempotency, dễ quên ở endpoint mới.

| | Tách (hiện tại) | Gộp |
|---|---|---|
| App chết giữa chừng | Mã kẹt tối đa 2 phút, rồi tự được lấy lại | Tự rollback, không kẹt |
| Request trùng khi lần đầu đang chạy | 409 ngay, không giữ tài nguyên | Đứng chờ, giữ một luồng và một kết nối |
| Lưu câu trả lời 4xx | Có | Không, trừ khi thêm transaction thứ hai |
| Dùng chung cho mọi endpoint | Có, một filter | Phải mở transaction từ filter, hoặc làm riêng từng service |

Mốc 2 phút chỉ tốn một vế `OR` trong câu `DELETE`, và chỉ có tác dụng khi app chết đúng lúc đang đặt đơn. Đổi cái giá nhỏ đó lấy ba lợi ích trên là đáng.

### Bước 1–4: tính lại, chép lại, tạo đơn

📄 [PlaceOrderService.java](../backend/src/main/java/com/strideshop/ordering/application/service/PlaceOrderService.java), method `place`

```java
@Transactional
public PlacedOrderView place(PlaceOrderCommand command) {
    CheckoutQuoteView quote = quoteCheckout.quote(…);                           // ① tính lại từ đầu
    if (quote.cartVersion() != command.expectedCartVersion())                   // ② giỏ khác giỏ An thấy
        throw new CartChangedException(command.cartId());
    if (!total.equals(command.expectedTotal()))                                 //    tổng khác số An thấy
        throw new PriceChangedException(command.expectedTotal(), total);
    lockStock.lock(skusOf(quote));                                              // ③ khóa kho
    …
    List<OrderLine> lines = quote.lines().stream().map(…toOrderLine…).toList(); // ④ chép lại
    Order order = Order.place(orderNumbers.next(), …, lines, charges, …, now);  // ⑤
```

- ① Gọi lại đúng service của chương 4. Không có đường tắt "dùng lại báo giá cũ": báo giá cũ có thể đã sai.
- ② **Hai điều kiện cho hai bài toán khác nhau:**

  | Kiểm | Bắt được | Không bắt được |
  |---|---|---|
  | `expectedCartVersion` | Tab khác vừa thêm, xóa, đổi size (kể cả đổi size **cùng giá**) | Giá đổi: giỏ không lưu giá, nên giá đổi không làm đổi phiên bản giỏ |
  | `expectedTotal` | Giá, khuyến mãi, phí giao vừa đổi | Đổi size cùng giá: tổng vẫn khớp |

  Thiếu một trong hai là sót một bài toán. Hỏng thì dừng ở đây và hỏi lại An (chương 13, chuyện A, B). Chưa ghi gì nên không phải dọn gì.
- ③ Khóa dòng kho **trước** khi lấy mã đơn và trước mọi câu ghi khác. Mọi đường đặt và đóng đơn đều khóa theo cùng thứ tự "kho trước", nên không có chuyện hai transaction chờ nhau vòng tròn (deadlock, xem chương 13 chuyện D).
- ④ `OrderLine` chép **tên, màu, size, ảnh, đơn giá** vào đơn, không chỉ lưu `skuId`. Tháng sau giá lên 1.500.000 thì đơn của An vẫn phải hiện 1.200.000; Bình đổi tên mẫu thì hóa đơn cũ vẫn ghi đúng tên lúc mua. Đơn là **bằng chứng của một lần mua**, không phải một cái link trỏ tới catalog đang thay đổi.

📄 [Order.java](../backend/src/main/java/com/strideshop/ordering/domain/model/Order.java), method `place`

```java
if (!linesTotal.equals(charges.subtotal())) throw new OrderTotalMismatchException(…);  // ①
Order order = Order.builder()….status(OrderStatus.PENDING_PAYMENT).build();            // ②
order.registerEvent(OrderPlacedEvent.of(…));                                           // ③
if (paymentMethod == PaymentMethod.COD)
    order.transitionTo(OrderStatus.CONFIRMED_COD, now, "cash on delivery", customerId);// ④
```

- ① Đơn tự kiểm: tổng các dòng phải bằng tiền hàng. Sai nghĩa là có lỗi lập trình ở đâu đó; thà không tạo đơn còn hơn tạo một đơn tính sai tiền.
- ② Đơn nào cũng bắt đầu ở "chờ trả tiền"…
- ④ …và COD chuyển tiếp ngay sang "đã xác nhận". Đi qua `transitionTo` để lịch sử đơn ghi đủ hai bước.
- ③ Ghi vào sổ của đơn: "đã có chuyện đặt đơn". **Chưa ai biết**; đây mới là một danh sách trong bộ nhớ của object `Order`. Bước 9 mới đem nó đi (chương 6).

`transitionTo` là **cửa duy nhất** để đổi trạng thái đơn. Nó hỏi bảng chuyển trạng thái (chương 8) trước khi đổi, nên đơn đã hủy không thể thành "đã giao", dù code bên ngoài viết sai.

### Câu hỏi 2: hai người mua cùng đôi cuối thì sao?

📄 [ReserveStockService.java](../backend/src/main/java/com/strideshop/inventory/application/service/ReserveStockService.java)

```java
Reservation hold = Reservation.create(orderId, lines, now, DEFAULT_TTL);          // ① hạn 15 phút
for (ReservationLine line : hold.getLines()) {                                    // ②
    if (!reservations.tryReserve(line.skuId(), line.quantity(), orderId))         // ③
        shortages.add(new Shortage(line.skuId(), line.quantity(), available));
}
if (!shortages.isEmpty()) throw new StockShortageException(shortages);            // ④
reservationRepository.save(hold);
```

③ `tryReserve` chạy câu SQL này. 📄 [StockReservationJdbcAdapter.java](../backend/src/main/java/com/strideshop/inventory/infrastructure/adapter/StockReservationJdbcAdapter.java)

```sql
UPDATE inventory.stock_item
SET reserved = reserved + :qty, version = version + 1
WHERE sku_id = :skuId AND on_hand - reserved >= :qty
```

**Kiểm và giữ nằm trong một câu.** Câu này trúng 1 dòng là giữ được, trúng 0 dòng là thiếu hàng. Không có bước "đọc số còn lại" riêng.

Giả sử kho chỉ còn `1 | 0`. An và một khách khác bấm cùng lúc:

| Thời điểm | An | Khách kia |
|---|---|---|
| 1 | `UPDATE`: 1 − 0 ≥ 1 ✔, **khóa dòng**, kho `1\|1` | |
| 2 | | `UPDATE` cùng dòng: **đứng chờ** An |
| 3 | commit, nhả khóa | |
| 4 | | chạy tiếp, **kiểm lại `WHERE` trên dữ liệu mới**: 1 − 1 ≥ 1 ✘ → 0 dòng → hết hàng |

Đây chính là "ý 4" của chương 0: bên chờ không dùng dữ liệu lúc nó bắt đầu, mà kiểm lại trên dữ liệu bên kia vừa commit.

Nếu viết kiểu quen tay:

```java
int left = stock.available();        // cả hai cùng đọc được 1
if (left >= 1) stock.reserve(1);     // cả hai cùng thấy đủ, cùng giữ
```

thì shop bán 2 đôi trong khi chỉ có 1. Lỗi này chỉ xảy ra khi hai request chen nhau trong vài mili giây, nên test bình thường không bao giờ bắt được, và nó chỉ lộ ra vào ngày mở bán mẫu hot. `CheckoutConcurrencyIT` cố tình bắn nhiều request cùng lúc để bắt đúng chuyện này.

Bảng `stock_item` còn có ràng buộc `ck_stock_item_available` (`CHECK (on_hand - reserved >= 0)`). Nó là **lưới an toàn cuối**: lỡ có câu SQL nào viết sai thì database từ chối, không bán quá. Nhưng lúc đó khách nhận lỗi 500 thay vì "hết hàng". Điều kiện trong câu `UPDATE` mới là đường chính.

Các chi tiết còn lại:

- ② `Reservation` **sắp SKU theo một thứ tự cố định**. Khách X mua {A, B}, khách Y mua {B, A}. Không sắp thì X khóa A rồi chờ B, Y khóa B rồi chờ A: chờ nhau mãi. PostgreSQL phát hiện và giết một bên (deadlock). Ai cũng khóa A trước thì Y chỉ phải xếp hàng sau X.
- ④ Thiếu một dòng vẫn thử hết các dòng còn lại, để báo **mọi** dòng thiếu một lượt. An sửa một lần là xong, không phải sửa, bấm, bị báo dòng tiếp theo, sửa tiếp.
- ① Hạn 15 phút chỉ có nghĩa với đơn thẻ. Đơn COD bán luôn ở bước 8.

**Một người đặt liên tục để giữ hết hàng thì sao?** Đơn thẻ giữ hàng 15 phút mà không cần trả. Đặt 5 đôi một lần, vài chục lần, là size 42 "hết hàng" với mọi người khác, rồi 15 phút sau đặt tiếp. Database không chặn được chuyện này, vì **từng đơn đều hợp lệ**. Phải chặn ở cửa vào: nginx của staging cho mỗi IP đặt **1 đơn mỗi phút** (dồn được 3), vượt thì 429 `TOO_MANY_REQUESTS` kèm `Retry-After: 60` (REV-08). Đăng nhập, đăng ký, quên mật khẩu cũng có giới hạn riêng (10 lần mỗi phút) để không dò được mật khẩu. 📄 [staging.conf.template](../infra/staging/nginx/templates/staging.conf.template).

Vì sao chặn ở nginx mà không ở Spring? nginx đứng trước mọi thứ, request bị chặn không tốn một luồng Java hay một kết nối database nào. Giới hạn theo IP thì người đổi IP vẫn lọt; giới hạn theo tài khoản, thiết bị là việc của M7.

### Câu hỏi 3: lỗi giữa chừng thì sao?

Phần sau của `place`:

```java
    reserveStock.reserve(…);                                      // 5
    Order saved = orders.save(order);                             // 6
    try {
        purchasedItems.remove(cartId, quote.cartVersion(), quantitiesOf(lines));   // 7
    } catch (OptimisticLockingFailureException e) {
        throw new CartChangedException(cartId);                   //    giỏ vừa đổi: 409
    }
    if (cashOnDelivery) commitReservation.commit(saved.getId());  // 8
    else openPayment.open(…);                                     //    thẻ: chương 12
    events.publishAll(order.pullDomainEvents());                  // 9
    receipts.keep(placed);                                        // 10
    return placed;
}
```

Tất cả nằm trong **một** `@Transactional`. Thử vài kiểu lỗi:

| Lỗi ở | Chuyện xảy ra |
|---|---|
| Bước 5: thiếu một món | `StockShortageException` bay ra. Phần đã giữ của các món khác **tự hủy** khi rollback |
| Bước 7: giỏ vừa bị sửa ở tab khác | `CartChangedException`. Đơn, lượt giữ hàng, tất cả hủy. An nhận 409 và xem lại |
| Bước 9: database lỗi khi ghi outbox | Cả đơn hủy. Không có đơn nào "thiếu email xác nhận" |
| App chết ở bước 8 | Transaction chưa commit, PostgreSQL hủy hết khi kết nối đứt |

Vì vậy trong code **không có** đoạn "nếu lỗi thì trả lại hàng". Không phải quên: database làm việc đó, và làm đúng hơn.

**Bước 7: bỏ hàng khỏi giỏ.** Bỏ **đúng số đã đặt**, không xóa cả giỏ: tab khác vừa thêm đôi khác thì đôi đó còn nguyên. 📄 [RemovePurchasedItemsService.java](../backend/src/main/java/com/strideshop/cart/application/service/RemovePurchasedItemsService.java) kiểm hai lần:

1. Giỏ còn ở đúng phiên bản lúc báo giá không?
2. Lưu bằng `UPDATE … WHERE version = …`: có ai sửa chen vào giữa lúc đọc và lúc ghi không?

Hỏng một trong hai thì **cả đơn** rollback, An nhận `CART_CHANGED` (chương 13, chuyện B). Lợi ích cho An: response về tới trình duyệt là giỏ **đã đúng**. Mini-cart về 0 ngay, không phải "đoán xem lúc nào dọn xong".

**Vì sao bước 7 nằm trong transaction mà không qua outbox như email?** Dùng hai câu hỏi của chương 0. An có nhìn thấy kết quả ngay không? Có: mini-cart nằm ngay trên đầu trang. Và bước 7 còn là thứ chặn hai tab đặt cùng một giỏ (chương 13). Đưa ra ngoài thì mất cả hai. Trước REV-07, dọn giỏ chạy sau commit, và dự án phải thêm hai ràng buộc database cùng một bộ máy "thay đơn cũ" để vá lại ([ADR-0016](adr/0016-cart-leaves-at-order.md)).

Mỗi lần giữ, bán, nhả đều thêm một dòng ở `inventory.inventory_movement`. Sau này có ai hỏi "vì sao kho còn 8", sổ này trả lời được từng đôi đi đâu, lúc nào, cho đơn nào.

### Học từ đoạn code này

- **Điều kiện nằm trong câu ghi** (`UPDATE … WHERE còn đủ`) thay cho "đọc, so, rồi ghi". Dùng được cho vé, ghế ngồi, số dư ví, lượt dùng mã giảm giá.
- **Idempotency key**: mọi thao tác "cộng thêm" hoặc "tạo mới" gọi qua mạng đều nên có. Mạng không bao giờ đảm bảo "đúng một lần".
- **Để database quyết**: khóa chính, `ON CONFLICT`, `UPDATE … WHERE`. Database đảm bảo một câu không bị chen ngang; Java thì không.
- **Khóa theo thứ tự cố định** để tránh deadlock.
- **Chép dữ liệu vào đơn**: đơn là bằng chứng của quá khứ, không trỏ vào hiện tại.
- `@Transactional` của Spring chỉ có tác dụng khi gọi **từ bean khác vào** (Spring bọc bean bằng proxy, gọi nội bộ thì đi vòng qua proxy). Trước REV-07, đặt đơn phải hỏi Stripe về đơn cũ của giỏ (gọi mạng, không được trong transaction) nên phải tách hai class. Bỏ được việc đó thì gộp lại: lớp chỉ để chuyển tiếp là thừa.

> **Database sau chương 5**
>
> | Bảng | Trước | Sau |
> |---|---|---|
> | `ordering.orders` | chưa có | `SS-2026-000123`, `CONFIRMED_COD`, 2.400.000 |
> | `ordering.order_line` | chưa có | Evo Runner 42 × 2, giá 1.200.000 (bản chép) |
> | `inventory.stock_item` | `10 \| 0` | **`8 \| 0`** |
> | `inventory.reservation` | chưa có | `COMMITTED` |
> | `inventory.inventory_movement` | chưa có | `RESERVE` (0, +2), `COMMIT` (−2, −2) |
> | `common.idempotency_key` | chưa có | `DONE`, kèm câu trả lời |
> | `common.outbox_event` | chưa có | `OrderPlacedEvent`, **chưa gửi** |
> | `cart.cart_line` | 2 đôi | **trống**, cùng commit với đơn |
> | `cart.cart.version` | 7 | 8 |

---

## Chương 6. Việc chạy sau khi đặt

### Chuyện gì xảy ra

An đã thấy "Đặt hàng thành công". Hai đôi giày **đã rời giỏ** ngay trong transaction đặt đơn (chương 5). Còn hai việc phụ:

- **Gửi email xác nhận** cho An (NOTI-01).
- **Cộng số đã bán** cho Evo Runner, để sắp xếp "Bán chạy" đúng.

### Vì sao hai việc này không làm luôn trong transaction của đơn?

Dùng hai câu hỏi của chương 0:

| Việc | An thấy kết quả ngay? | Hỏng thì đơn được phép sai? | Kết luận |
|---|---|---|---|
| Bỏ hàng khỏi giỏ | **Có**: mini-cart | Không | Trong transaction (chương 5) |
| Gửi xác nhận | Không: thư tới sau vài giây cũng được | **Được**: mail server sập không được làm hỏng đơn | Sau commit |
| Cộng số bán | Không | **Được**: "Bán chạy" lệch vài giây chẳng sao | Sau commit |

Thử đặt email vào trong transaction: mail server chậm 10 giây thì An chờ 10 giây, giữ khóa kho 10 giây; mail server sập thì **không ai đặt được đơn**. Một việc phụ làm sập việc chính.

(Trước REV-07, dọn giỏ cũng chạy sau commit. Hệ quả: web phải đoán lúc nào dọn xong, và mini-cart hiện số cũ một nhịp sau khi đặt.)

**Vậy cứ `@Async` sau commit là xong?** Dự án từng làm thế. `@Async` nghĩa là "chạy ở thread khác, ngay bây giờ". Vấn đề: việc đó chỉ nằm trong **bộ nhớ**. App bị tắt (deploy, hết RAM, `kill -9`) đúng lúc đó là việc **mất**, không ai biết, không có dấu vết để làm lại. An không nhận thư; "Bán chạy" thiếu 2 đôi mãi mãi.

Nên việc phải được **ghi xuống database** trước đã, cùng lúc với đơn.

### Toàn bộ đường đi

```
① Lưu đơn + ghi giấy nhớ (cùng transaction) ──► An thấy "thành công"
   │
② OutboxRelay đọc giấy, gửi lên RabbitMQ, chờ "đã giữ", rồi đánh dấu
   │
③ RabbitMQ chép tin vào queue của từng bên nhận
   ├► events.order-email
   └► events.sales-count
   │
④ EventReceiver lấy tin; EventDelivery xem sổ "đã làm chưa", rồi làm
   │
⑤ Lỗi thì chờ 5 giây, 30 giây, 5 phút, 30 phút; hỏng lần 5 thì vào queue .failed
```

Hình dung như gửi thư: giấy nhớ là lá thư bỏ sẵn trong hồ sơ đơn (cùng lúc lập đơn), RabbitMQ là bưu điện, mỗi bên nhận có một hòm thư riêng. Mỗi khâu chỉ làm một việc, và mỗi khâu chịu được việc khâu trước hoặc sau bị hỏng.

### Code ①: để lại giấy nhớ

Dòng `events.publishAll(…)` ở bước 9 chương 5 **chưa làm** việc phụ nào. Nó chỉ thêm một dòng vào bảng `common.outbox_event`. 📄 [OutboxWriter.java](../backend/src/main/java/com/strideshop/common/messaging/outbox/OutboxWriter.java)

```java
@Transactional(propagation = Propagation.MANDATORY)      // phải nằm trong transaction của đơn
public void append(DomainEvent event) {
    if (!subscriptions.wants(event)) return;             // không ai cần thì khỏi ghi
    store.append(event.eventId(), event.eventType(), json.writeValueAsString(event), …);
    spring.publishEvent(new Appended());                 // báo "có thư mới", chỉ tới nơi sau commit
}
```

Đơn và giấy nhớ **cùng có hoặc cùng không**: đơn rollback thì giấy cũng mất (không có thư cho một đơn không tồn tại), đơn commit thì giấy chắc chắn có. Mẫu này tên là **transactional outbox** (bài G4.11).

`MANDATORY` để không ai lỡ gọi `append` ngoài transaction: khi đó giấy nhớ và dữ liệu chính không còn đi cùng nhau, và cả mẫu mất ý nghĩa.

### Code ②: mang thư ra bưu điện

📄 [OutboxRelay.java](../backend/src/main/java/com/strideshop/common/messaging/outbox/OutboxRelay.java)

```java
try {
    broker.publish(row);                      // gửi, và CHỜ RabbitMQ báo "đã giữ"
} catch (AmqpException e) {
    return false;                             // RabbitMQ tắt: dừng, giấy vẫn còn nguyên
}
store.markPublished(row.id(), now);           // chắc chắn rồi mới đánh dấu
```

Relay chạy ngay sau commit trên thread khác (nhờ tín hiệu `Appended` ở trên), nên bình thường thư đi trong vài mili giây. Thêm một job quét mỗi giây để nhặt giấy còn sót: app chết sau commit nhưng trước khi relay kịp chạy, bật lại thì job thấy giấy chưa đánh dấu và gửi.

"CHỜ RabbitMQ báo đã giữ" (publisher confirm): hàm `send()` trả về chỉ nghĩa là tin đã vào bộ đệm mạng của máy mình, chưa chắc RabbitMQ đã nhận. Phải chờ RabbitMQ trả lời "đã ghi" mới được đánh dấu.

**Vì sao gửi trước, đánh dấu sau?** Hãy nghĩ app chết đúng giữa hai dòng:

| Thứ tự | Chết ở giữa thì |
|---|---|
| Đánh dấu trước, gửi sau | Ghi là "xong" mà chưa gửi: **mất việc**, không ai biết |
| Gửi trước, đánh dấu sau | Lần sau gửi lại: **có thể trùng** |

Không có thứ tự nào cho "đúng một lần". Phải chọn giữa "có thể mất" và "có thể trùng". Trùng thì chữa được ở bước ④; mất thì không chữa được. Nên chọn trùng. Cách này gọi là **ít nhất một lần** (at-least-once).

### Code ③: ai nhận việc gì

📄 [SalesCountConsumer.java](../backend/src/main/java/com/strideshop/ordering/infrastructure/event/SalesCountConsumer.java)

```java
public String name() { return "sales-count"; }            // thành queue events.sales-count

public void subscribe(EventSubscriptions on) {
    on.event(OrderPlacedEvent.class, this::onPlaced);
    on.event(OrderPaidEvent.class, this::onPaid);
    on.event(OrderCancelledEvent.class, this::onCancelled);
}

void onPlaced(OrderPlacedEvent event) {
    if (event.isCashOnDelivery())                          // thẻ thì chờ trả tiền đã
        sales.sold(event.quantities());
}
```

Số bán được cộng khi đơn **chắc chắn**: COD lúc đặt, thẻ lúc tiền về (`OrderPaidEvent`). Hủy thì trừ lại. Đơn thẻ bỏ dở không bao giờ được tính là "bán".

Mỗi bên nhận có queue và luồng xử lý riêng. **Vì sao không một queue chung?** Một queue chung thì cộng số bán lỗi mãi sẽ chặn luôn email xác nhận đứng sau nó. Tách ra thì bên này lỗi hay chậm, bên kia vẫn chạy. Bên nhận còn lại: 📄 [OrderEmailConsumer](../backend/src/main/java/com/strideshop/notification/infrastructure/event/OrderEmailConsumer.java) (module `notification`, NOTI-01): COD thì gửi "đã xác nhận" ngay lúc đặt, thẻ thì chờ `OrderPaidEvent`.

Bỏ một bên nhận thì phải xóa queue của nó trên RabbitMQ: queue là bền (sống qua khởi động lại), code không khai báo nữa thì nó vẫn nhận tin mà không ai đọc, và đầy dần. 📄 [RetiredQueues.java](../backend/src/main/java/com/strideshop/common/messaging/outbox/RetiredQueues.java) xóa các queue đã nghỉ mỗi lần nối broker (REV-07 bỏ `cart-cleanup`, NOTI-01 bỏ `order-confirmation`).

### Code ④: không làm hai lần

Bước ② có thể gửi trùng. Nên bên nhận phải tự nhận ra tin đã làm rồi. 📄 [EventDelivery.java](../backend/src/main/java/com/strideshop/common/messaging/outbox/EventDelivery.java)

```java
public void deliver(Subscription to, DomainEvent event) {
    if (to.outsideDatabase()) {                 // gửi email: xem bên dưới
        if (store.isProcessed(to.consumer(), event.eventId())) return;
        to.handler().accept(event);
        newTransaction.executeWithoutResult(tx -> store.markProcessed(to.consumer(), event.eventId(), now));
        return;
    }
    newTransaction.executeWithoutResult(tx -> {
        if (store.markProcessed(to.consumer(), event.eventId(), now)) {  // INSERT … ON CONFLICT DO NOTHING
            to.handler().accept(event);
        }
    });
}
```

| Tin tới lần | Ghi sổ `(sales-count, sự kiện của An)` | Số đã bán |
|---|---|---|
| 1 | Thêm được dòng | +2 |
| 2 | Đã có, trả về `false` | Không đổi |

Lại là mẫu "để database quyết bằng một câu" của chương 5. Điểm tinh tế: **dòng sổ và việc nằm chung một transaction**. Cộng số bán lỗi thì dòng sổ cũng bị hủy, lần giao sau vẫn làm lại được. Ghi sổ ở transaction riêng thì: sổ ghi "đã làm", việc thì lỗi, và không bao giờ được làm lại.

Giới hạn cần biết: cuốn sổ chỉ bảo vệ thay đổi **trong database**. Email đã gửi thì không rút lại được. Nên bên gửi email đi nhánh thứ hai: **không** mở transaction, xem sổ, gửi, xong mới ghi sổ bằng một transaction ngắn. Mở transaction rồi mới gửi thì mỗi thư chậm giữ một kết nối database suốt lúc chờ máy chủ mail: 10 thư chậm 10 giây là hết pool, An không đặt được đơn (review A-2). Nếu app chết đúng sau khi gửi mà trước khi ghi sổ, tin được giao lại và An nhận thư thứ hai. Hiếm, và chấp nhận được (một thư trùng tốt hơn không có thư).

`(ít nhất một lần) + (bên nhận bỏ qua lần lặp) = kết quả như đúng một lần`. Gần như mọi hệ thống message thật đều dựa trên cặp này.

### Code ⑤: khi một việc cứ lỗi

📄 [EventReceiver.java](../backend/src/main/java/com/strideshop/common/messaging/outbox/EventReceiver.java)

```java
if (failures <= delays.size()) {                                     // lần 1 đến 4
    broker.retryLater(consumer, message, failures, delays.get(failures - 1));
    return;
}
broker.giveUp(consumer, message, error.getClass().getSimpleName());  // lần 5
```

Lỗi thì tin không được thử lại ngay. Nó vào một queue chờ, hết giờ RabbitMQ tự đưa về queue cũ: 5 giây, 30 giây, 5 phút, 30 phút. **Vì sao giãn dần?** Lỗi thường là tạm thời (database bận, mail server khởi động lại). Thử lại ngay lập tức hàng nghìn lần chỉ làm hệ thống đang ốm ốm thêm.

Hỏng lần 5 thì tin nằm ở `events.sales-count.failed`, log có `ERROR event.delivery.gave-up`. Tới đây máy không tự sửa được nữa, cần người. Sửa xong nguyên nhân, người vận hành chuyển tin về bằng một lệnh ([runbook](runbooks/staging.md#sự-kiện-giao-không-được)). Trong lúc đó các bên nhận khác vẫn chạy bình thường.

### Hỏng ở đâu thì sao

| Sự cố | Chuyện xảy ra với đơn của An |
|---|---|
| RabbitMQ tắt | **Vẫn đặt được.** Giấy nhớ chờ trong bảng, RabbitMQ lên thì gửi |
| App chết ngay sau khi lưu đơn | Bật lại, job quét thấy giấy chưa đánh dấu, gửi |
| App chết sau khi gửi, chưa đánh dấu | Gửi lần hai, cuốn sổ ở ④ chặn |
| App chết khi đang cộng số bán | Transaction của bên nhận bị hủy, RabbitMQ giao lại |
| Cộng số bán lỗi mãi | Vào queue `.failed`, email xác nhận vẫn đi |
| Listener ném lỗi lạ (không phải lỗi đã tính) | Broker chuyển tin sang queue `.failed` (dead-letter), không giao lại liên tục thành vòng lặp nóng |

Dòng đầu là lý do chính để có outbox: **một hệ thống phụ (RabbitMQ) sập không làm sập việc chính (bán hàng)**.

### Học từ đoạn code này

- **Transactional outbox**: cách chuẩn để "ghi database **và** báo cho hệ thống khác" mà không mất tin. Không có transaction nào bao được cả PostgreSQL lẫn RabbitMQ, nên ghi ý định vào cùng database trước, gửi sau.
- **Ít nhất một lần + bên nhận bỏ qua lần lặp** = kết quả như đúng một lần.
- **Publisher confirm**: chờ broker xác nhận rồi mới coi là đã gửi.
- **Mỗi bên nhận một queue**: lỗi của bên này không chặn bên kia.
- **Thử lại giãn dần, có điểm dừng, có chỗ cho người xem.**
- Lý do thiết kế: [ADR-0014](adr/0014-transactional-outbox.md), [ADR-0015](adr/0015-rabbitmq-after-outbox.md).

> **Sau chương 6:** `sold_count` +2, `processed_event` có 2 dòng (`order-email`, `sales-count`), An có thư "đã xác nhận". Giỏ đã trống từ chương 5. Kho vẫn `8 | 0`

---

### Từ sự kiện đến hộp thư

Sau commit, relay chuyển event đã lưu sang RabbitMQ. OrderEmailConsumer gửi xác nhận ngay cho COD, còn đơn thẻ đợi OrderPaidEvent. Nếu tiến trình chết, đối chiếu outbox, dấu xử lý và hộp thư như [bài thử staging](perf/m6-staging.md). Một lần nhận đúng một thư không chứng minh SMTP luôn gửi đúng một lần.

## Chương 7. An xem lại đơn

Khách mở đường dẫn trong thư, chỉ mã đơn được điền sẵn. Web gửi mã và email trong body POST. Dữ liệu trả về đã che địa chỉ và số điện thoại. QA-05 mở thư trong trình duyệt độc lập với phiên mua hàng.

### Chuyện gì xảy ra

An mở lại trang xác nhận `/checkout/confirmation/SS-2026-000123`. Vấn đề: mã đơn **đoán được**. Nó tăng dần (`…000123`, `…000124`), nên ai cũng thử được mã kề bên. Chỉ cần mã là xem được đơn thì người lạ đọc được tên, số điện thoại, địa chỉ nhà của An.

An lại chưa có tài khoản, nên không thể hỏi "bạn có phải chủ đơn không" bằng đăng nhập. Phải có một bằng chứng khác.

### Code

Lúc đặt, đơn của khách vãng lai được cấp một chìa khóa:

```java
String token = SecretTokens.newToken();              // ngẫu nhiên → cookie order_access
order.grantGuestAccess(SecretTokens.hash(token));    // database chỉ lưu bản băm
```

Chìa khóa là một chuỗi ngẫu nhiên đủ dài để không đoán được, gửi về trình duyệt của An dưới dạng cookie `order_access` (`HttpOnly`). Chỉ trình duyệt đã đặt đơn mới có nó.

Lúc xem, 📄 [OrderAccess.java](../backend/src/main/java/com/strideshop/ordering/application/service/OrderAccess.java):

```java
return parse(orderNumber)
        .flatMap(orders::findByNumber)
        .filter(order -> mayOpen(order, viewer))     // chủ đơn, hoặc đúng chìa khóa trong 1 giờ
        .orElseThrow(() -> new OrderNotFoundException(orderNumber));
```

`mayOpen` cho xem khi một trong hai đúng: người xem đang đăng nhập và là chủ đơn, hoặc trình duyệt gửi đúng chìa khóa của đơn và chưa quá 1 giờ kể từ lúc đặt.

- Không có đơn, sai chìa khóa, quá giờ: **cùng một câu 404**. Trả 403 "bạn không có quyền" là thừa nhận "đơn này có thật", và kẻ dò có thể liệt kê shop có bao nhiêu đơn.
- Chìa khóa chỉ sống 1 giờ: đủ để An xem lại trang xác nhận, trả tiền, đổi cách trả. Sau đó tra cứu đơn của khách vãng lai là việc của ORD-13 (mã đơn + email).
- Đơn đặt **khi đã đăng nhập** thì không cấp cookie. Lý do: cookie sống 1 giờ kể cả sau khi An đăng xuất. Trên máy dùng chung, người ngồi sau sẽ mở được đơn. Với thành viên, quyền xét theo tài khoản là đủ.

Khách có tài khoản xem danh sách ở `GET /api/v1/orders`, mới nhất trước. Đơn đặt từ trước khi có tài khoản **không tự nhập vào** dù cùng email (BD-15): email trên đơn là gõ tay, chưa ai xác nhận đó là email của mình. Tự nhập thì ai cũng đăng ký bằng email của người khác để đọc đơn cũ của họ.

### Vì sao lưu bản băm?

Nếu database bị lộ (backup để nhầm chỗ, SQL injection ở đâu đó), kẻ có database có cả bảng `orders`. Lưu chìa khóa gốc thì kẻ đó mở được mọi đơn qua API. Lưu bản băm (SHA-256) thì từ bản băm không tính ngược ra được chìa khóa, và API chỉ nhận chìa khóa gốc.

Băm ở đây dùng SHA-256 (nhanh), khác với mật khẩu ở chương 9 dùng BCrypt (chậm). Vì sao khác? Chìa khóa là chuỗi ngẫu nhiên dài, có quá nhiều khả năng để dò dù băm nhanh. Mật khẩu do người đặt thì ngắn và dễ đoán, nên phải băm chậm để mỗi lần dò tốn thời gian.

### Học từ đoạn code này

- **Lưu bản băm của mọi chìa khóa** (token, refresh token, link đặt lại mật khẩu). Lộ database thì kẻ xấu vẫn không dùng được.
- **So chìa khóa bằng `MessageDigest.isEqual`**, không bằng `equals`. `equals` dừng ở ký tự sai đầu tiên, nên chênh lệch thời gian trả lời để lộ dần chìa khóa đúng có bao nhiêu ký tự đầu khớp.
- **404 thay 403** khi chính sự tồn tại cũng là thông tin cần giấu.
- **Mã định danh dễ đọc ≠ bằng chứng quyền.** `SS-2026-000123` để đọc qua điện thoại; quyền xem đến từ chìa khóa hoặc tài khoản.

---

## Chương 8. Bình giao hàng

### Chuyện gì xảy ra

Bình vào `/admin/orders`, thấy đơn của An, lần lượt bấm: chuẩn bị hàng, giao cho bên vận chuyển (nhập mã vận đơn), xác nhận đã giao. Mỗi lần là một request `POST /api/v1/admin/orders/SS-2026-000123/transitions`:

```json
{ "to": "PROCESSING" }
{ "to": "SHIPPED", "trackingNo": "GHN123456" }
{ "to": "DELIVERED" }
```

Request chỉ nói "muốn chuyển **tới** đâu". Có được chuyển hay không là việc của đơn.

### Code: bảng chuyển trạng thái

📄 [OrderStatus.java](../backend/src/main/java/com/strideshop/ordering/domain/model/OrderStatus.java)

```java
PENDING_PAYMENT, EnumSet.of(PAID, CONFIRMED_COD, EXPIRED, CANCELLED),
CONFIRMED_COD,   EnumSet.of(PROCESSING, CANCELLED),
PAID,            EnumSet.of(PROCESSING, CANCELLED),
PROCESSING,      EnumSet.of(SHIPPED, CANCELLED),
SHIPPED,         EnumSet.of(DELIVERED, CANCELLED),
DELIVERED,       EnumSet.of(RETURN_REQUESTED),
```

Vẽ ra thành sơ đồ:

```
                ┌──► CONFIRMED_COD ──┐
PENDING_PAYMENT ┤                    ├──► PROCESSING ──► SHIPPED ──► DELIVERED ──► RETURN_REQUESTED
                └──► PAID ───────────┘        │              │
                │                             ▼              ▼
                └──► EXPIRED          (mọi trạng thái trước DELIVERED) ──► CANCELLED
```

Mọi đường đi hợp lệ nằm trong **một** bảng. Nhảy cóc, ví dụ `PAID → DELIVERED` (quên bước giao), là 409 `ORDER_INVALID_TRANSITION`. Và đây là cửa duy nhất đọc bảng đó, trong `Order`:

```java
private void transitionTo(OrderStatus target, Instant now, String note, UUID by) {
    if (!status.canTransitionTo(target)) throw new InvalidOrderTransitionException(status, target);
    history.add(new StatusChange(status, target, now, note, by));   // ai, lúc nào, vì sao
    status = target;
}
```

Ba dòng, ba việc: kiểm đường đi, ghi lịch sử, đổi trạng thái. Vì cả ba ở cùng một chỗ nên không thể đổi trạng thái mà quên ghi lịch sử.

### Vì sao…

- **Tên người làm lấy từ access token, không lấy từ body.** Lấy từ body thì nhân viên gửi `"by": "<id của Cường>"` là ghi được tên Cường vào lịch sử. Token do server ký (chương 9), không giả được.
- **Giao hàng không đụng kho.** Hàng đã trừ từ lúc đặt (COD) hoặc lúc tiền về (thẻ). Đóng gói và giao chỉ là việc vật lý; trừ thêm lần nữa là trừ hai lần.
- **Hủy phải gửi kèm `from`**, trạng thái Bình đang thấy trên màn hình. Kịch bản: Bình mở trang lúc 9:00, thấy `PROCESSING`. 9:05 Cường đã gửi hàng đi (`SHIPPED`). 9:10 Bình bấm hủy trên màn hình cũ. Không có `from` thì server hủy đơn đã nằm trên xe tải và **cộng lại 2 đôi vào kho** trong khi giày đang trên đường tới nhà An. Có `from: PROCESSING` thì server thấy đơn đã khác, trả 409 `CONCURRENT_MODIFICATION`, Bình tải lại và thấy sự thật.

### Tìm đơn

Khách gọi điện: "tôi là An, số 0901 234 567". Bình gõ vào ô tìm ở `/admin/orders` (`?q=`). 📄 [StaffOrderFilter.java](../backend/src/main/java/com/strideshop/ordering/application/dto/StaffOrderFilter.java), method `of`:

```java
try { return …(OrderNumber.parse(q.toUpperCase(Locale.ROOT)).value(), …); }  // ① là mã đơn?
catch (IllegalArgumentException notAnOrderNumber) { }
if (q.contains("@")) return …(q.toLowerCase(Locale.ROOT), …);                  // ② là email?
try { return …(new PhoneNumber(q).value(), …); }                               // ③ là số điện thoại?
catch (IllegalArgumentException notAPhone) { return …(unmatched = true); }    // ④ không là gì cả
```

Một ô tìm cho ba loại, nhưng server **đoán loại** rồi so **bằng** (`=`) với cột đã chuẩn hóa.

- ③ dùng chính class `PhoneNumber` lúc lưu đơn, nên gõ `0901 234 567`, `0901234567` hay `+84901234567` đều ra cùng một số chuẩn. Hai nơi chuẩn hóa khác nhau thì không bao giờ tìm thấy nhau.
- ④ không khớp loại nào thì trả danh sách rỗng, không lùi về `LIKE '%…%'`. Vì sao? Tìm chuỗi con trên email, số điện thoại là quét cả bảng (không dùng được index), và gõ "0901" là ra đơn của hàng trăm người khác. Nhân viên chỉ nên thấy đúng đơn khách hỏi.

Đơn khách tự hủy hiện "Khách tự hủy" trong lịch sử, để Bình khỏi phải đoán ai bấm.

### Nhân viên hủy đơn

| Đơn đang ở | Nhân viên hủy được? |
|---|---|
| `CONFIRMED_COD`, `PAID`, `PROCESSING` | Được. Hàng về kho; đã trả thẻ thì hoàn tiền (chương 14) |
| `SHIPPED` | Được, khi hàng **đã về tới kho** (khách từ chối nhận). Màn hình nhắc điều này trước khi bấm, vì hủy là cộng lại kho |
| `PENDING_PAYMENT` | Không: tiền có thể đang về. Đơn này tự kết thúc theo đường của chương 13 |

### Học từ đoạn code này

- **State machine**: gom mọi chuyển trạng thái vào một bảng thay vì rải `if (status == …)` khắp nơi. Nhìn bảng là biết đơn sống thế nào; thêm trạng thái mới là sửa một chỗ.
- **`EnumSet`** gọn và nhanh hơn `HashSet` cho tập các giá trị enum.
- **Lịch sử chỉ thêm, không sửa** (append-only). Có tranh cãi thì xem lại được ai làm gì, lúc nào.
- **Gửi kèm thứ màn hình đã thấy** (`from`) cho thao tác không đảo ngược được.

> **Hết tuần 1:** đơn `DELIVERED`, An có giày. Kho `8 | 0`

---

# Tuần 2: An thành khách quen

## Chương 9. An tạo tài khoản

### Chuyện gì xảy ra

An thích đôi giày, quay lại bằng điện thoại và tạo tài khoản. Sau khi đăng nhập, An giữ hai thứ:

| Tên dễ nhớ | Tên thật | Dùng để | Sống | Nằm ở đâu |
|---|---|---|---|---|
| **Vòng tay** | access token (JWT) | Gọi API | 15 phút | Bộ nhớ của trang web |
| **Phiếu đổi** | refresh token | Đổi lấy vòng tay mới, **dùng một lần** | 7 ngày | Cookie `HttpOnly` |

**Vì sao cần tới hai thứ?** Hai đòi hỏi kéo ngược nhau:

- Kiểm quyền phải **nhanh**: mỗi trang gọi vài API, hỏi database "người này là ai" cho mỗi request thì tốn. Vòng tay tự chứa thông tin và chữ ký, server kiểm chữ ký là đủ, không hỏi database.
- Bị trộm thì phải **thu hồi được**. Nhưng vòng tay không hỏi database, nên không thu hồi được. Chỉ còn cách cho nó sống ngắn (15 phút).

Phiếu đổi lấp chỗ trống: sống lâu để An khỏi đăng nhập lại mỗi 15 phút, nhưng mỗi lần dùng **phải hỏi database**, nên thu hồi được và phát hiện được kẻ trộm.

### Code: đăng ký

📄 [RegisterAccountService.java](../backend/src/main/java/com/strideshop/identity/application/service/RegisterAccountService.java)

```java
// KHÔNG có @Transactional
if (commonPasswords.contains(command.password())) throw new PasswordTooCommonException(); // ①
if (accounts.existsByEmail(command.email()))      throw new EmailTakenException();        // ②
String hash = passwordHasher.hash(command.password());                                     // ③
Account saved = accounts.save(Account.registerCustomer(command.email(), hash));           // ④
```

- ① Chặn mật khẩu nằm trong danh sách phổ biến (`123456`, `password`…). Không bắt chữ hoa hay ký tự đặc biệt: luật đó chỉ đẩy người ta tới "Matkhau1!", vừa khó nhớ vừa dễ đoán. Một câu dài dễ nhớ ("giay chay bo 42") mạnh hơn nhiều.
- ② Chỉ để **khỏi băm vô ích** và báo lỗi đẹp. Nó không chống trùng được: hai người đăng ký cùng email cùng lúc đều thấy "chưa có" (lại là check-then-act).
- ③ BCrypt **cố ý chậm**, khoảng 250 ms. Kẻ trộm database muốn dò mật khẩu thì mỗi lần thử tốn 250 ms thay vì vài nano giây. Vì chậm nên **không được nằm trong transaction**: giữ kết nối database suốt 250 ms thì vài chục người đăng ký cùng lúc là cạn kết nối, cả shop đứng. Đó là lý do dòng đầu tiên viết rõ "KHÔNG có `@Transactional`".
- ④ Ràng buộc `uk_account_email` trong database mới là chỗ chống trùng **thật**. Hai người cùng tới đây thì một người lưu được, người kia nhận lỗi ràng buộc và được đổi thành 409 `EMAIL_TAKEN`.

### Code: đăng nhập

📄 [LoginService.java](../backend/src/main/java/com/strideshop/identity/application/service/LoginService.java)

```java
Account account = accounts.findByEmail(command.email()).orElse(null);
String hash = account == null ? null : account.getPasswordHash();
if (!passwordHasher.matches(command.password(), hash))            // ①
    throw new InvalidCredentialsException();
String refreshToken = sessions.open(account.getId());             // ②
return new SignedInView(accessTokens.issue(account), refreshToken, …);  // ③
```

- ① Email không có tài khoản **vẫn kiểm mật khẩu một lần** với một bản băm giả. Vì sao phí 250 ms cho một email không tồn tại? Nếu bỏ qua thì email lạ trả lời trong 5 ms, email có thật trả lời trong 255 ms. Chỉ cần bấm giờ là biết email nào là khách của shop, rồi đem danh sách đó đi lừa đảo. Hai trường hợp cùng một câu lỗi **và** cùng một thời gian.
- ② Mở một **phiên** và phát phiếu đầu tiên. Database chỉ giữ bản băm của phiếu (như chương 7).
- ③ Vòng tay ghi "id của An, quyền CUSTOMER, hết hạn 8:15" rồi được **ký** bằng khóa riêng của server. Mỗi lần gọi API, server kiểm chữ ký bằng khóa công khai, **không hỏi database**. Sửa `CUSTOMER` thành `ADMIN` thì chữ ký không còn khớp, server từ chối.

### Code: đổi phiếu khi vòng tay hết hạn

15 phút sau, API trả 401. Trình duyệt tự gọi `POST /auth/refresh`, gửi kèm phiếu. Toàn bộ luật nằm ở 📄 [Session.java](../backend/src/main/java/com/strideshop/identity/domain/model/Session.java), method `use`:

```java
if (!isActive(now)) return TokenUse.SESSION_ENDED;               // ①
if (!token.isUsed()) {                                            // ②
    token.markUsed(now);
    expiresAt = now.plus(LIFETIME);
    return TokenUse.ACCEPTED;
}
if (token.usedWithin(RACE_WINDOW, now)) return TokenUse.RACED;    // ③ dưới 10 giây
revoke(now);                                                      // ④
return TokenUse.REUSED;
```

- ① Phiên đã kết thúc (đăng xuất, đổi mật khẩu, hết 7 ngày): từ chối.
- ② Phiếu chưa dùng: đánh dấu đã dùng, gia hạn phiên. An nhận **cả vòng tay mới lẫn phiếu mới**. Phiếu cũ từ giờ là vô hiệu.
- ③ Phiếu vừa dùng chưa tới 10 giây: An mở hai tab, cả hai cùng hết hạn và cùng gửi một phiếu. Đây là chuyện bình thường, không phải kẻ trộm. Tab chậm nhận 409 "thử lại"; lúc đó tab nhanh đã có phiếu mới.
- ④ Phiếu đã dùng **từ lâu** mà quay lại: chỉ có một cách giải thích, là **có hai người cùng giữ nó**. Server không biết ai là An thật, nên hủy cả phiên, bắt cả hai đăng nhập lại. An thật mất vài giây gõ mật khẩu; kẻ trộm thì mất quyền vào.

Dòng thời gian khi phiếu bị trộm:

| Giờ | An | Kẻ trộm | Phiên |
|---|---|---|---|
| 8:00 | Đăng nhập, nhận phiếu P1 | Chép được P1 | Sống |
| 8:15 | Đổi P1 → nhận P2 | | Sống, P1 đã dùng |
| 9:00 | | Gửi P1 | **Bị hủy** (④) |
| 9:01 | Gửi P2 → 401 | | Phải đăng nhập lại |

📄 [SessionLifecycle.java](../backend/src/main/java/com/strideshop/identity/application/service/SessionLifecycle.java), method `exchange`:

```java
@Transactional
public Exchange exchange(String rawToken) {
    RefreshToken token = sessions.findTokenForUpdate(hash)…;          // ① khóa dòng phiếu
    Session session = sessions.findForUpdate(token.getSessionId())…;  //   rồi khóa dòng phiên
    TokenUse use = session.use(token, now);
    switch (use) {
        case ACCEPTED -> { …; return new Exchange(use, accountId, issueToken(session)); }
        case REUSED   -> sessions.save(session);                      // ② lưu việc hủy phiên
        …
    }
    return Exchange.refused(use);                                     // ③ TRẢ VỀ, không ném lỗi
}
```

- ① Không khóa thì hai tab cùng đọc "chưa dùng" và cùng được cấp phiếu mới: một phiếu đổi được hai lần. Ở đây phải đọc rồi tính trong Java (`session.use`), nên dùng `FOR UPDATE` (cách thứ ba trong chương 0).
- ③ Chỗ tinh tế nhất chương. Theo thói quen, phiếu bị dùng lại thì `throw new InvalidRefreshTokenException()`. Nhưng ném lỗi ra khỏi `@Transactional` là **rollback**, kể cả việc hủy phiên ở ②. Kẻ trộm bị chặn đúng một lần rồi dùng tiếp được. Nên method trả kết quả, transaction commit (lưu việc hủy phiên), rồi service bên ngoài mới đổi kết quả thành 401.

### Trình duyệt lo phần còn lại

📄 [session.ts](../frontend/src/shared/lib/session.ts), hàm `renewToken`

```ts
if (accessToken !== null && accessToken !== rejected) return accessToken;  // request khác vừa đổi xong
if (!hasSessionCookie()) return becomeGuest();
renewing ??= exclusively(exchange).finally(() => { renewing = null; });    // một lần đổi cho mọi request
return renewing;
```

Trang giỏ gọi 5 API cùng lúc, cả 5 nhận 401. Không phối hợp thì 5 request cùng đổi một phiếu: request đầu được, 4 cái sau là "dùng lại phiếu". Nên chỉ **một** lần đổi, 4 cái kia chờ chung kết quả (`renewing ??=`). `exclusively` dùng `navigator.locks` để các **tab** cũng xếp hàng với nhau, không chỉ các request trong một tab.

Vòng tay để trong bộ nhớ của trang (không `localStorage`): script lạ chèn vào trang không đọc được nó từ ổ đĩa, và đóng tab là mất. Mở tab mới thì trang đổi phiếu lấy vòng tay mới.

### Ai gọi được gì

📄 [SecurityConfig.java](../backend/src/main/java/com/strideshop/identity/infrastructure/security/SecurityConfig.java)

| API | Vãng lai | CUSTOMER | STAFF | ADMIN |
|---|---|---|---|---|
| Xem hàng, giỏ, đặt đơn | ✅ | ✅ | ✅ | ✅ |
| `/me/**`, `/orders/**`, `/cart/merge` | 401 | ✅ | ✅ | ✅ |
| `/admin/orders/**` | 401 | 403 | ✅ | ✅ |
| `/admin/**` còn lại | 401 | 403 | 403 | ✅ |

**401** là "bạn là ai?" (chưa đăng nhập hoặc vòng tay hết hạn: đi đổi phiếu). **403** là "biết bạn rồi, nhưng không được phép" (đổi phiếu cũng vô ích). URL không khai báo trong bảng thì **mặc định phải đăng nhập**: lập trình viên quên khai báo là API bị chặn, không phải bị hở.

### Học từ đoạn code này

- **Access token ngắn + refresh token dùng một lần**: nhanh vì không hỏi database mỗi request, mà vẫn phát hiện được kẻ trộm. Cái giá: đăng xuất rồi thì vòng tay cũ còn sống tối đa 15 phút (chấp nhận ở M4).
- **Ném lỗi là rollback.** Muốn giữ lại một thay đổi (hủy phiên) dù kết quả là "từ chối" thì phải trả kết quả, không ném.
- **Kiểm trong code để báo lỗi đẹp, ràng buộc trong database để chắc chắn.** Luôn cần cả hai.
- **Trả lời giống nhau, nhanh như nhau** cho email có và không có.
- **Mặc định là chặn** (deny by default).

---

## Chương 10. Giỏ đi theo An

### Chuyện gì xảy ra

Trên điện thoại (đã đăng nhập), An bỏ **1 đôi** vào giỏ. Tối về mở laptop, chưa đăng nhập, An bỏ thêm **1 đôi** cùng size. Giờ có hai giỏ: giỏ tài khoản (1 đôi, trên server, gắn với An) và giỏ vãng lai (1 đôi, gắn với cookie trên laptop). An đăng nhập trên laptop. Phải thấy **2 đôi**.

Cộng 1 + 1 thì dễ. Khó là: mạng chậm khiến trình duyệt gửi lại lệnh gộp, hoặc An đăng nhập ở hai tab cùng lúc. Vẫn phải ra **2, không phải 3**.

Ngay sau khi đăng nhập, web gọi `POST /api/v1/cart/merge` (không có body; cookie `cart_id` cho biết giỏ vãng lai nào).

### Code

📄 [CartMerger.java](../backend/src/main/java/com/strideshop/cart/application/service/CartMerger.java)

```java
@Transactional
public MergedCartView merge(MergeCartCommand command) {
    Cart guest = finder.find(CartOwner.guest(command.guestCartId())).orElse(null);
    Cart mine = carts.findByCustomerId(command.customerId()).orElse(null);
    if (guest == null) return view(mine, List.of());          // ① không có gì để cộng
    if (mine == null) {                                       // ② tài khoản chưa có giỏ
        guest.claimBy(command.customerId(), now);             //    ghi tên An lên giỏ vãng lai
        return view(carts.save(guest), List.of());
    }
    List<UUID> capped = mine.mergeFrom(guest, now);           // ③ cộng, tối đa 5 mỗi dòng
    carts.delete(guest);                                      // ④ xóa giỏ vãng lai
    mergedCarts.record(guest.getId(), command.customerId(), now);   // ⑤ nhớ: giỏ này đã vào tài khoản An
    return view(carts.save(mine), capped);
}
```

- ① Không có giỏ vãng lai (hoặc đã gộp rồi): không làm gì.
- ② Tài khoản chưa có giỏ: không cần cộng, chỉ ghi tên An lên giỏ vãng lai. Giỏ giữ nguyên id.
- ③ Cộng từng dòng. Dòng nào vượt 5 thì cắt về 5, và trả danh sách các dòng bị cắt để web báo "Giỏ hàng nhận tối đa 5 sản phẩm mỗi size". Âm thầm cắt thì An tưởng mình có 6 đôi.
- ④ **Chìa khóa của cả chương.** Giỏ vãng lai giống **phiếu dùng một lần**: cộng xong là xé, cùng một transaction. Gửi lại lệnh gộp thì rơi vào ①, không còn gì để cộng.
- ⑤ (REV-08) Ghi vào `cart.merged_cart`: giỏ vãng lai này đã vào giỏ tài khoản nào. Chương 13 cần nó: An có thể đã đặt một đơn thẻ bằng giỏ vãng lai này trước khi đăng nhập; đơn đó hết hạn thì hàng phải về đúng giỏ của An, mà giỏ cũ đã bị xóa ở ④.

**Hai tab cùng gộp một lúc:**

| # | Tab A | Tab B |
|---|---|---|
| 1 | đọc: giỏ vãng lai còn, giỏ An 1 đôi | đọc: giỏ vãng lai còn, giỏ An 1 đôi |
| 2 | cộng → 2 đôi, xóa giỏ vãng lai | |
| 3 | commit | cộng → 2 đôi, xóa giỏ vãng lai: **không còn dòng để xóa** → lỗi |
| 4 | | **rollback hết**, kể cả phép cộng |

Tab B không thể "cộng mà không xóa": hai việc trong một transaction. 📄 [MergeCartService.java](../backend/src/main/java/com/strideshop/cart/application/service/MergeCartService.java) thử lại từ đầu:

```java
// KHÔNG có @Transactional
for (int attempt = 1; ; attempt++) {
    try {
        return merger.merge(command);              // mỗi lần thử là một transaction mới
    } catch (ConcurrencyFailureException e) {
        if (attempt == MAX_ATTEMPTS) throw e;
    }
}
```

Lần thử thứ hai của tab B đọc lại từ đầu: không thấy giỏ vãng lai, rơi vào ①, trả giỏ 2 đôi. Kết quả vẫn là 2.

### Vì sao…

- **Vòng thử lại nằm ngoài transaction** (một class riêng, không có `@Transactional`). Nằm trong thì lần thử sau vẫn ở trong transaction đã bị đánh dấu hỏng, và vẫn thấy dữ liệu cũ.
- **Giỏ đã có chủ thì cookie không mở được nữa** (📄 [CartFinder.java](../backend/src/main/java/com/strideshop/cart/application/service/CartFinder.java)). Nếu không: An đăng xuất ở máy chung, cookie `cart_id` cũ vẫn nằm trong trình duyệt, người ngồi sau thấy giỏ của An. `CartFinder` là chỗ duy nhất quyết định ai mở được giỏ nào.
- **Response gộp giỏ xóa cookie `cart_id`**: từ giờ giỏ của An tìm theo tài khoản.

### Học từ đoạn code này

- **Cộng và xóa nguồn trong cùng transaction** biến phép cộng thành thao tác gọi lại an toàn, không cần idempotency key.
- **Thử lại chỉ an toàn khi lần thất bại không để lại gì.** Transaction bảo đảm điều đó; vòng thử lại phải nằm ngoài nó.
- **Một chỗ duy nhất quyết định quyền truy cập** (`CartFinder`).

---

## Chương 11. Sổ địa chỉ

### Chuyện gì xảy ra

An lưu địa chỉ nhà để khỏi gõ lại. Sổ có hai luật:

1. Chứa tối đa **10** địa chỉ.
2. Sổ không rỗng thì luôn có **đúng một** địa chỉ mặc định.

### Code: luật nằm trong sổ

📄 [AddressBook.java](../backend/src/main/java/com/strideshop/customer/domain/model/AddressBook.java)

```java
public Address add(AddressDetails details, boolean makeDefault, Instant now) {
    if (addresses.size() >= MAX_ADDRESSES) throw new AddressBookFullException(MAX_ADDRESSES);
    Address address = Address.create(details, now);
    addresses.add(address);
    if (makeDefault || defaultAddressId == null) defaultAddressId = address.getId();   // cái đầu tiên tự thành mặc định
    …
}
```

"Tối đa 10" là luật trên **cả sổ**, không phải trên một địa chỉ. Một `Address` đứng riêng không biết anh em nó có bao nhiêu. Nên phải có một object đại diện cho cả sổ, đứng ra đếm và giữ luật. Object như `AddressBook` gọi là **aggregate** (bài G3.09): một cụm object có một cửa vào, mọi thay đổi bên trong đi qua cửa đó, nên luật của cả cụm luôn đúng.

Mặc định là **một cột trên sổ** (`default_address_id`), không phải cờ `is_default` trên từng địa chỉ. **Vì sao?** Với cờ trên từng dòng, đổi mặc định là hai câu ghi (bỏ cờ cũ, đặt cờ mới); lỗi ở giữa hoặc hai tab chen nhau là có hai mặc định, hoặc không có cái nào. Với một cột, "có hai mặc định" là điều **không biểu diễn được**. Cách hay nhất để chặn dữ liệu sai là làm cho nó không thể tồn tại.

Xóa địa chỉ mặc định thì sổ tự chọn cái khác làm mặc định (luật 2), cũng trong `AddressBook`.

### Code: hai tab cùng thêm địa chỉ thứ 10

📄 [AddressBookPersistenceAdapter.java](../backend/src/main/java/com/strideshop/customer/infrastructure/adapter/AddressBookPersistenceAdapter.java)

```java
public AddressBook lockOrOpen(UUID accountId, Instant now) {
    books.insertIfAbsent(accountId, now);    // ① chưa có sổ thì tạo; ON CONFLICT DO NOTHING
    books.lockRow(accountId);                // ② SELECT … FOR UPDATE
    return books.findById(accountId).map(this::toDomain).orElseThrow();   // ③ đọc SAU khi khóa
}
```

| # | Tab A | Tab B |
|---|---|---|
| 1 | khóa dòng sổ | muốn khóa: **đứng chờ** |
| 2 | đọc: có 9, thêm cái thứ 10, commit | |
| 3 | | được khóa, đọc: **có 10** → 409 `ADDRESS_BOOK_FULL` |

Không khóa thì cả hai tab đọc "có 9", cùng thêm, sổ có 11. Đây là bài toán "phải đọc, tính trong Java, rồi mới ghi", nên dùng khóa trước (`FOR UPDATE`) thay vì điều kiện trong câu ghi.

- ① tồn tại vì không khóa được một dòng chưa có. Tài khoản mới chưa có sổ thì tạo một dòng trống trước (`ON CONFLICT DO NOTHING`: hai tab cùng tạo thì vẫn chỉ một dòng).
- ③ đọc **sau** khi khóa. Đọc trước rồi mới khóa thì dữ liệu đọc được có thể đã cũ.

Hai tài khoản khác nhau khóa hai dòng khác nhau, không chờ nhau. Khóa chỉ làm chậm đúng những ai đang tranh cùng một thứ.

Lúc đặt hàng, địa chỉ được **chép** vào đơn. An sửa sổ sau đó, đơn cũ không đổi. Cùng ý với chép giá ở chương 5: đơn là bằng chứng của lúc mua.

Phường/xã là ô bắt buộc, quận/huyện thì không: từ 01/07/2025 địa chỉ hành chính chỉ còn hai cấp (tỉnh, xã). Ô quận vẫn nhận để địa chỉ cũ không bị từ chối.

### Học từ đoạn code này

Giờ bạn đã gặp đủ **ba cách** chống hai người ghi cùng lúc:

| Cách | Ở đâu | Hợp khi |
|---|---|---|
| Điều kiện trong câu ghi | Giữ hàng (chương 5) | Luật gói được trong một câu SQL |
| Cột `version` | Sửa giỏ (chương 3), đơn (chương 14) | Ít khi đụng nhau; đụng thì báo lại người dùng |
| Khóa trước bằng `FOR UPDATE` | Sổ địa chỉ, phiếu đổi (chương 9) | Phải đọc, tính trong Java, rồi mới ghi |

Và một ý nữa: **thiết kế dữ liệu sao cho trạng thái sai không biểu diễn được** (một cột mặc định thay cho nhiều cờ).

---

## Chương 12. An trả bằng thẻ

### Chuyện gì xảy ra

An bỏ tiếp 2 đôi vào giỏ, lần này trả thẻ. Tổng 2.400.000 ₫. Cùng request, cùng `PlaceOrderService` như chương 5, chỉ khác vài chỗ:

| | COD (chương 5) | Thẻ |
|---|---|---|
| Trạng thái đơn | `CONFIRMED_COD` | `PENDING_PAYMENT` |
| Kho | Bán luôn, `8\|0` | **Chỉ giữ 15 phút**, `8\|2` |
| Thanh toán | Không có | Tạo `payment` ở trạng thái `AWAITING` |
| Giỏ | Hàng rời giỏ ngay | **Cũng rời giỏ ngay**: đặt đơn là đã chốt mua |
| Nút trên web | "Đặt hàng" | "Tiếp tục tới thanh toán" |

Lúc đặt đơn **chưa hề gọi Stripe**. Stripe sập thì An vẫn đặt được; tới trang nhập thẻ mới cần Stripe.

**Vì sao đơn thẻ chưa trả cũng lấy hàng ra khỏi giỏ?** Trước REV-07, hàng nằm lại giỏ tới khi trả xong. Hệ quả dây chuyền:

1. An quay lại giỏ thấy hàng vẫn còn, tưởng chưa đặt, đặt thêm lần nữa.
2. Shop phải có bộ máy "đơn mới thay đơn cũ của cùng giỏ" (BD-09), hai ràng buộc database, và một bước hỏi Stripe về đơn cũ trước khi đặt.
3. Bộ máy đó vẫn sót trường hợp (đổi size cùng giá) và từng gây deadlock.

Gốc của mọi rắc rối: một món nằm ở **hai chỗ cùng lúc**. Giỏ là "đang định mua", đơn là "đã chốt mua". Đặt đơn thì món đó rời giỏ; đơn không thành thì nó quay về giỏ (chương 13). REV-07 bỏ được cả ba cơ chế nhờ một thay đổi này ([ADR-0016](adr/0016-cart-leaves-at-order.md)).

Trang nhập thẻ có thêm hai nút cho đơn chưa trả: **Đổi cách thanh toán** và **Hủy đơn** (chương 13, chuyện C), và một **đồng hồ đếm ngược** thời gian giữ hàng.

### Toàn bộ đường đi

```
An bấm đặt ─► đơn SS-2026-000140, kho 8|2, payment AWAITING
     │
     ▼ mở trang nhập thẻ
Backend ──① tạo PaymentIntent──► Stripe
     ◄──── clientSecret ────────
     │
Trình duyệt ──② gửi số thẻ THẲNG cho Stripe──► Stripe trừ tiền
                                                  │
Backend ◄──③ webhook "đã thu 2.400.000"───────────┘
     │
     ▼ một transaction: thanh toán PAID + đơn PAID + kho 6|0
```

**PaymentIntent** là "một lần định thu tiền" bên Stripe: số tiền, loại tiền, trạng thái (chờ thẻ, đã thu, đã hủy). `clientSecret` là chìa khóa để trình duyệt gửi số thẻ thẳng cho Stripe, gắn vào đúng PaymentIntent đó.

Server của mình **không bao giờ thấy số thẻ**. Ô nhập thẻ là iframe của Stripe nằm trong trang của shop. Lợi ích: shop không phải chịu các yêu cầu bảo mật nặng của chuẩn PCI DSS cho việc lưu và truyền số thẻ, và lộ database của shop cũng không lộ thẻ.

### Code ①: mở ô nhập thẻ

Trang nhập thẻ gọi `POST /api/v1/checkout/orders/{n}/payment`. 📄 [StartPaymentAttemptService.java](../backend/src/main/java/com/strideshop/payment/application/service/StartPaymentAttemptService.java)

```java
// KHÔNG có @Transactional
List<PaymentAttempt> open = payment.openAttempts();
if (!open.isEmpty()) return …resumeAttempt(…);                              // ① tải lại trang: dùng lại lần cũ
ProviderAttemptView created = provider.createAttempt(new ProviderAttemptRequest(
        payment.getId() + "-" + payment.nextAttemptPosition(), …));         // ② gọi Stripe, kèm mã chống trùng
Recorded recorded = record(orderId, created);                               // ③ transaction ngắn
if (!recorded.accepting()) {                                                // ④
    cancelLateAttempt(…);
    throw new PaymentClosedException(…);
}
```

Mỗi PaymentIntent là một **lần thử** (`payment_attempt`) của thanh toán.

- ① An tải lại trang: không tạo PaymentIntent mới mà dùng lại cái đang mở. Tạo mới mỗi lần tải lại thì một đơn có hàng chục PaymentIntent, và An có thể trả hai cái.
- ② Stripe cũng nhận idempotency key. Mã là `<paymentId>-<số thứ tự lần thử>`. Hai tab cùng mở trang thì cùng gửi một mã, Stripe trả **cùng một** PaymentIntent.
- ③ Ghi lần thử vào database trong một transaction **ngắn**, sau khi Stripe đã trả lời.
- ④ Trong lúc chờ Stripe (vài trăm mili giây), đơn có thể vừa hết hạn. Khi đó hủy ngay PaymentIntent vừa tạo, để An không trả tiền cho một đơn đã chết.

Bốn bước này là khuôn mẫu của **mọi lần gọi mạng** trong dự án: **đọc → gọi mạng (ngoài transaction) → transaction ngắn để ghi → kiểm xem thế giới có đổi trong lúc chờ không**. Bước cuối hay bị quên nhất.

**Vì sao không mở transaction khi gọi Stripe?** Transaction giữ kết nối và khóa dòng. Stripe chậm 2 giây là mọi người đang cần dòng đó đứng chờ 2 giây; Stripe treo 30 giây là hết kết nối database, cả shop đứng, kể cả khách COD chẳng liên quan gì tới Stripe.

### Code ③: Stripe báo đã thu tiền

An nhập thẻ, Stripe trừ tiền, rồi Stripe gọi `POST /api/v1/webhooks/stripe`. Địa chỉ này **công khai**: ai cũng gửi được một request "đã thu 2.400.000" tới đó. Nên việc đầu tiên là kiểm chữ ký. 📄 [StripeWebhookVerifier.java](../backend/src/main/java/com/strideshop/payment/infrastructure/restapi/StripeWebhookVerifier.java)

```java
event = Webhook.constructEvent(payload, signatureHeader, secret, toleranceSeconds);  // sai → 400
```

Stripe ký nội dung bằng một bí mật chỉ Stripe và shop biết, kèm thời điểm ký. Sai chữ ký hoặc ký quá 5 phút trước (chống gửi lại một request cũ đã bắt được) thì 400, không đụng database.

📄 [PaymentRecorder.java](../backend/src/main/java/com/strideshop/payment/application/service/PaymentRecorder.java), method `confirm`

```java
@Transactional
public PaymentConfirmation confirm(String providerRef, ProviderEventCommand event) {
    Payment payment = byRef(providerRef);
    if (event != null && payment.isAcceptingAttempts()
            && !processedEvents.markProcessed(event.eventId(), …))         // ① Stripe gửi trùng thì bỏ qua
        return PaymentConfirmation.ALREADY_CONFIRMED;
    PaymentConfirmation confirmation = payment.confirm(providerRef, now);  // ② AWAITING → PAID
    if (confirmation != ALREADY_CONFIRMED) payments.save(payment);
    if (confirmation == REFUND_REQUIRED) lateRefunds.owe(providerRef, now); //    tiền tới muộn: chương 13, chuyện E
    events.publishAll(payment.pullDomainEvents());                         // ③ PaymentSucceededEvent
    return confirmation;
}
```

- ① Stripe gửi webhook theo kiểu at-least-once (như outbox ở chương 6): có thể gửi trùng. Bảng `payment.processed_provider_event` có khóa chính là id sự kiện của Stripe; thêm được thì xử lý, không thêm được thì bỏ qua.
- ② Domain quyết định: thanh toán đang chờ thì chuyển `PAID`; đã đóng (đơn hết hạn) thì trả `REFUND_REQUIRED`.
- ③ Phát `PaymentSucceededEvent`. Module `payment` không biết gì về đơn hàng; nó chỉ báo "tiền đã về".

③ được module `ordering` nghe **ngay trong transaction này**:

```java
@EventListener                                           // PaymentEventsListener
public void onSucceeded(PaymentSucceededEvent event) {
    markOrderPaid.markPaid(event.orderId(), event.providerRef());
}

@Transactional(propagation = Propagation.MANDATORY)      // MarkOrderPaidService
public void markPaid(UUID orderId, String paymentRef) {
    …
    order.markPaid(paymentRef, now);                     // PENDING_PAYMENT → PAID
    commitReservation.commit(order.getId());             // kho 8|2 → 6|0
    orders.save(order);
    events.publishAll(order.pullDomainEvents());         // OrderPaidEvent → outbox → chương 6
}
```

📄 [PaymentEventsListener.java](../backend/src/main/java/com/strideshop/ordering/infrastructure/event/PaymentEventsListener.java) · [MarkOrderPaidService.java](../backend/src/main/java/com/strideshop/ordering/application/service/MarkOrderPaidService.java)

Kết quả: thanh toán `PAID`, đơn `PAID`, kho bán thật, giấy nhớ cho email và số bán. **Bốn việc, một transaction.** Bất kỳ việc nào lỗi thì cả bốn hủy, webhook trả 5xx, Stripe gửi lại sau. Không bao giờ có "tiền đã ghi nhận mà đơn vẫn chờ trả".

### Hai cách nghe sự kiện, chỗ dễ lẫn nhất

| | `PaymentEventsListener` | `SalesCountConsumer` (chương 6) |
|---|---|---|
| Kiểu | `@EventListener` của Spring | `EventConsumer`, qua outbox và RabbitMQ |
| Chạy khi | **Ngay**, trong cùng transaction, cùng thread | Sau commit, thread khác, có thể máy khác |
| Nếu nó lỗi | **Hủy hết**, thanh toán cũng rollback | Đơn vẫn nguyên, việc này được giao lại |
| Dùng cho | Việc phải đúng **cùng nhau**: tiền, đơn, kho | Việc phụ, được trễ |

Câu hỏi để chọn: "nếu việc này không xảy ra, dữ liệu có sai không?" Thanh toán `PAID` mà đơn không `PAID` là sai. Email chưa gửi thì chỉ là chưa gửi.

### Vì sao…

- **Không để trình duyệt báo "em trả rồi".** Ai cũng giả được request đó. Và An có thể đóng tab ngay sau khi trả: trình duyệt không kịp báo gì cả. Webhook đi thẳng từ Stripe tới server, không qua tay An.
- **`payment` phát event thay vì gọi thẳng `ordering`.** `ordering` đã gọi `payment` (mở thanh toán lúc đặt đơn). Gọi ngược lại thì hai module phụ thuộc vòng tròn, không tách ra được nữa. `ArchitectureTest` chặn điều đó.

Sau khi An trả trên trang, Stripe báo cho trình duyệt là xong, web chuyển sang trang xác nhận. Trang này hỏi lại server mỗi 2 giây, tối đa 30 giây, tới khi thấy `PAID` (webhook thường tới sau vài giây). Thẻ bị từ chối thì server chỉ ghi log, An thử thẻ khác ngay trên trang đó, cùng PaymentIntent (BD-14). Trả xong thì bản nháp checkout mới bị xóa: tới lúc đó việc mua mới thật sự xong.

### Học từ đoạn code này

- **Webhook**: luôn kiểm chữ ký, luôn chịu được gửi trùng, luôn trả lỗi 5xx khi chưa xử lý xong để bên kia gửi lại.
- **Đừng gọi mạng trong transaction.** Chia thành: đọc → gọi mạng → transaction ngắn để ghi → kiểm xem thế giới có đổi trong lúc chờ không.
- **Idempotency key khi gọi ra ngoài** (Stripe), không chỉ khi nhận vào.
- **Event trong cùng transaction** cho việc phải đúng cùng nhau, **outbox** cho việc phụ.

> **Kho:** lúc chờ tiền `8 | 2`, tiền về `6 | 0`. Đơn `SS-2026-000140` là `PAID`

---

## Chương 13. Khi việc trả tiền trục trặc

Chương 12 là đường đẹp. Chương này kể năm chuyện **có thể đã xảy ra** với An. Mỗi chuyện là một nhánh riêng, bắt đầu từ trước khi An trả tiền.

| Chuyện | Lúc nào | Câu hỏi |
|---|---|---|
| A | Lúc bấm đặt | Giá đổi trong lúc An gõ địa chỉ? |
| B | Lúc bấm đặt | Hai tab cùng đặt một giỏ? |
| C | Đơn thẻ chưa trả | An đổi ý, muốn trả khi nhận hàng? |
| D | Đơn thẻ chưa trả | An bỏ đi, không trả? |
| E | Sau khi đơn đã kết thúc | Tiền vẫn về? |

### Chuyện A: giá đổi lúc An đang gõ địa chỉ

An thấy 2.400.000 ₫. Trong lúc An gõ địa chỉ (mất vài phút), Bình tăng giá lên 1.250.000 ₫/đôi. An bấm "Đặt hàng".

```java
if (!total.equals(command.expectedTotal()))                        // 2.500.000 ≠ 2.400.000
    throw new PriceChangedException(command.expectedTotal(), total);   // 409 PRICE_CHANGED
```

Trình duyệt gửi **con số đang hiện trên màn hình**. Server không dùng nó để tính, chỉ để **so** với số tự tính. Khác thì dừng. Web ở lại bước thanh toán, tải lại tóm tắt và nói rõ ngay dưới nút: giá đã đổi, tổng mới là bao nhiêu. An bấm lại là đồng ý giá mới (body mới nên `Idempotency-Key` cũng mới).

**Vì sao không âm thầm chọn một giá?**

| Chọn | Hỏng ở đâu |
|---|---|
| Giá mới, không hỏi | Thu số tiền An chưa đồng ý. Với thẻ, đó là trừ tiền sai |
| Giá cũ (số trình duyệt gửi) | Ai cũng gửi được số tùy ý để mua rẻ (chương 4) |
| Hỏi lại An | ✔ Chậm một nhịp, nhưng đúng và minh bạch |

### Chuyện B: hai tab cùng bấm "Đặt hàng"

An mở checkout ở hai tab (hoặc hai thiết bị cùng tài khoản), bấm "Đặt hàng" ở cả hai gần như cùng lúc. Mỗi tab có `Idempotency-Key` riêng, nên chương 5 câu hỏi 1 không chặn được: với server, đây là hai lượt đặt khác nhau. Cả hai đều đọc cùng một giỏ, ở cùng một phiên bản.

Chốt chặn là **khóa lạc quan của chính giỏ**, ở bước 7 của chương 5. 📄 [RemovePurchasedItemsService.java](../backend/src/main/java/com/strideshop/cart/application/service/RemovePurchasedItemsService.java)

```java
Long current = carts.findContents(cartId).map(c -> c.version()).orElse(null);
if (current == null || current != quotedVersion) {            // ① phiên bản lúc báo giá
    throw new OptimisticLockingFailureException(…);
}
cart.takeOut(skuId, quantity, now);                            // ② trừ đúng số đã đặt
carts.save(cart);                                              // ③ UPDATE … WHERE version = …
```

| # | Tab 1 | Tab 2 |
|---|---|---|
| 1 | giữ hàng, tạo đơn | giữ hàng, tạo đơn |
| 2 | bỏ hàng khỏi giỏ: `UPDATE cart … WHERE version = 7` → trúng, khóa dòng giỏ | |
| 3 | | bỏ hàng khỏi giỏ: `UPDATE … WHERE version = 7` → **đứng chờ** tab 1 |
| 4 | commit, giỏ version 8 | |
| 5 | | chạy tiếp, kiểm lại trên dữ liệu mới: version là 8 → **0 dòng** |
| 6 | | `CART_CHANGED` → **rollback cả đơn**, kể cả lượt giữ hàng ở bước 1 → 409 |

Một đơn, không bao giờ hai. `CheckoutConcurrencyIT` bắn 8 tab cùng lúc vào một giỏ, kiểm ra đúng một đơn.

Cùng cơ chế đó giải luôn một bài toán khác: **đơn phải đúng là giỏ An đang nhìn**. Kịch bản: An đang ở bước thanh toán ở tab 1; ở tab 2, An đổi size 42 thành 43 (cùng giá). Tổng tiền vẫn khớp, nên chuyện A không bắt được. Nhưng phiên bản giỏ đã đổi, nên `expectedCartVersion` không khớp: 409 `CART_CHANGED`, tóm tắt tải lại, An thấy size 43 rồi mới đặt (U-1).

**Trước REV-07**, chuyện B cần tới ba cơ chế: unique index `uk_orders_cart_version`, unique index `uk_orders_pending_cart`, và bộ máy "đơn mới thay đơn cũ". Lý do: hàng **vẫn ở trong giỏ** khi đơn thẻ chờ trả, nên giỏ không đổi phiên bản lúc đặt, nên không có gì để so. Đưa hàng ra khỏi giỏ cùng lúc với đơn thì phiên bản giỏ đổi ngay, và một cột `version` sẵn có làm được việc của cả ba.

### Chuyện C: An đổi ý, muốn trả khi nhận hàng

Đơn thẻ đang chờ, hàng đã rời giỏ. Trang nhập thẻ có nút **Đổi cách thanh toán**. Bấm vào:

1. Web gọi `POST /api/v1/checkout/orders/{n}/cancel`.
2. Server hỏi Stripe trước (như chuyện D): An có thể vừa trả xong ở tab khác. Đã trả thì 409, không hủy; muốn hủy đơn đã trả thì đi đường của chương 14 (có hoàn tiền).
3. Chưa trả: server hủy PaymentIntent, rồi trong **một transaction** hủy đơn, nhả hàng, đưa hàng về giỏ.
4. Web mở lại checkout. Địa chỉ An đã gõ vẫn còn; An chọn COD và đặt lại.

**Vì sao hàng về giỏ trong cùng transaction, không qua outbox?** Hai câu hỏi của chương 0: An có thấy kết quả ngay không? Có, và rất rõ: checkout mở ra **ngay sau đó**, và nó phải có hàng. Qua outbox thì checkout có thể mở ra lúc hàng chưa về, An thấy "Giỏ hàng trống" dù vừa bấm "đổi cách trả".

Có một ngoại lệ (REV-08): giỏ đã có thêm món **ngoài** đơn vừa bỏ (An thêm ở tab khác trong lúc chờ). Mở thẳng checkout thì tổng tiền tính cả những món đó, và An dễ không để ý mình sắp trả nhiều hơn. Nên web đọc lại giỏ; thấy có món, hay số lượng, mà đơn không có thì đưa An về **trang giỏ** để xem trước. 📄 [use-checkout.ts](../frontend/src/features/ordering/hooks/use-checkout.ts), hàm `hasMoreThan`.

Bản nháp checkout nằm ở `sessionStorage` của tab (📄 [checkout-draft.ts](../frontend/src/features/ordering/lib/checkout-draft.ts)), nên địa chỉ An vừa gõ vẫn còn. Bản nháp bị xóa khi:

- Đặt COD xong, hoặc trả thẻ xong: việc mua đã xong.
- Đăng xuất ở **bất kỳ** tab nào: máy có thể dùng chung, người sau không được thấy địa chỉ của An.

`sessionStorage` (không phải `localStorage`) vì nó chỉ sống trong tab đó: đóng tab là mất, tab khác không đọc được. E2E-10 đi đúng đường này.

Nút **Hủy đơn** đi cùng endpoint, chỉ khác là ở lại trang xác nhận ("Đơn hàng đã hủy… hàng đã về lại giỏ của bạn").

📄 [PendingOrderCloser.java](../backend/src/main/java/com/strideshop/ordering/application/service/PendingOrderCloser.java)

```java
lockStock.lock(skus);                     // ① kho trước, như đặt đơn
closePayment.close(order.getId());        // ② đóng thanh toán (đã hỏi cổng trước, ngoài transaction)
releaseReservation.release(order.getId());
transition.accept(order);                 // CANCELLED hoặc EXPIRED
orders.save(order);
cartItems.restore(order.getNumber().value(), customerId, cartId, quantities);   // ③ giỏ sau cùng: cùng thứ tự khóa với đặt đơn
```

`PendingOrderCloser` dùng chung cho chuyện C (khách bấm) và chuyện D (job). Chỉ khác `transition`: `CANCELLED` hay `EXPIRED`. Một đường đóng đơn, nên hai trường hợp không thể lệch nhau.

### Chuyện D: An bỏ đi, không trả

An mở trang nhập thẻ rồi đóng máy. 2 đôi đang bị giữ phải được nhả cho người khác mua. Không ai bấm gì, nên một job chạy mỗi phút. 📄 [ReservationExpiryJob.java](../backend/src/main/java/com/strideshop/ordering/infrastructure/scheduler/ReservationExpiryJob.java) · [ExpireOverdueOrdersService.java](../backend/src/main/java/com/strideshop/ordering/application/service/ExpireOverdueOrdersService.java)

```java
for (UUID orderId : overdueHolds.overdueOrderIds(now, limit)) {    // tối đa 50 đơn quá hạn
    try {
        switch (expireOne(orderId, now)) { … }
    } catch (RuntimeException e) {                                 // ① một đơn lỗi không chặn đơn khác
        failed++;
        deferQuietly(orderId, now);
    }
}

// expireOne:
return switch (settlePayment.settle(orderId)) {                    // ② hỏi Stripe trước
    case PAID      -> Result.PAID;
    case UNDECIDED -> Result.POSTPONED;                            // 5 phút sau xem lại
    case CLOSABLE  -> closer.expire(orderId, now) ? Result.EXPIRED : Result.POSTPONED;
};
```

- ① Mỗi đơn là một lần thử riêng. Một đơn lỗi (Stripe trả lỗi lạ cho đúng PaymentIntent đó) thì hoãn đơn đó, các đơn khác vẫn được xử lý. Không có `try` thì một đơn hỏng chặn cả hàng đợi mãi mãi.
- ② **Luật quan trọng nhất chương: chỉ cho đơn hết hạn khi chắc chắn tiền không thể về nữa.** An có thể vừa trả xong ở giây thứ 899 mà webhook chưa tới. Nếu job chỉ nhìn đồng hồ thì nó hủy một đơn đã trả tiền.

`settle` hỏi trạng thái PaymentIntent. Chưa trả thì **hủy nó** bên Stripe để không trả được nữa:

```java
status = provider.status(orderNumber, ref);
if (status == ProviderPaymentStatus.OPEN) status = provider.cancel(orderNumber, ref);
```

Ba câu trả lời có thể:

| Stripe nói | Nghĩa | Job làm |
|---|---|---|
| Đã thu | An vừa trả, webhook chưa tới | Ghi `PAID` ngay (như webhook), không hủy |
| Đã hủy | Chắc chắn không thu được nữa | Đóng đơn |
| Lỗi, không trả lời | **Chưa biết** | Hoãn 5 phút, hỏi lại |

Chắc chắn rồi mới đóng đơn. 📄 [PendingOrderCloser.java](../backend/src/main/java/com/strideshop/ordering/application/service/PendingOrderCloser.java), một transaction:

```java
if (order.getStatus() != OrderStatus.PENDING_PAYMENT) return …;   // ③ kiểm LẠI
lockStock.lock(…);                                                // ④ khóa kho trước
PaymentClosing payment = closePayment.close(order.getId());       //    rồi mới tới thanh toán
if (payment != PaymentClosing.CLOSED) return …;
releaseReservation.release(order.getId());                        // kho 8|2 → 8|0
transition.accept(order);                                         // đơn → EXPIRED
orders.save(order);
cartItems.restore(order.getNumber().value(), customerId, cartId, quantities);        // ⑤ hàng về giỏ, nhớ từ đơn nào
```

- ③ **Vì sao kiểm lại điều vừa biết?** Giữa lúc hỏi Stripe (ngoài transaction) và lúc mở transaction, webhook có thể chen vào và ghi `PAID`. **Mọi điều biết được ở ngoài transaction đều có thể đã cũ khi vào trong.** Kiểm lại trong transaction, trên dữ liệu đã khóa, mới là sự thật.
- ④ **Thứ tự khóa.** Từng có deadlock thật ở đây (REV-06): An hủy đơn chờ ở tab 1 đúng lúc đặt đơn mới ở tab 2. Tab 1 khóa thanh toán rồi chờ kho, tab 2 khóa kho rồi chờ thanh toán: chờ nhau vòng tròn. Giờ đóng đơn chưa trả khóa **cùng chiều** với đặt đơn: **kho → thanh toán → đơn → giỏ** (bảng đầy đủ ở [docs/05](05-database-design.md)).

  Không phải đường nào cũng theo chiều này: webhook tiền về khóa thanh toán → kho → đơn, hủy đơn đã trả khóa đơn → kho → thanh toán. Hai đường đó không bao giờ gặp đơn chưa trả đang đóng: đóng đơn chỉ chạy **sau khi** cổng đã hủy lần thử, nên không còn webhook "đã thu" nào cho lần thử đó. Lỡ PostgreSQL vẫn báo deadlock thì một bên rollback và chạy lại (webhook trả 500 để Stripe gửi lại, job chạy lượt sau). Không mất gì, chỉ chậm.
- ⑤ **Hàng về giỏ.** Đơn chưa từng trả mà kết thúc thì hàng về lại giỏ, tối đa 5 mỗi size. Về giỏ nào?

  | An là | Hàng về |
  |---|---|
  | Thành viên | Giỏ của tài khoản (chưa có thì tạo) |
  | Khách vãng lai | Đúng giỏ cũ |
  | Khách vãng lai đã đăng nhập sau khi đặt | Giỏ cũ đã bị gộp và xóa (chương 10). `cart.merged_cart` nhớ nó đã vào tài khoản nào, hàng về giỏ tài khoản đó (REV-08) |

  📄 [RestoreCartItemsService.java](../backend/src/main/java/com/strideshop/cart/application/service/RestoreCartItemsService.java). Đơn COD, hay đơn đã trả rồi hủy, thì **không** về giỏ: An đã mua xong rồi mới đổi ý, nhét lại vào giỏ là đoán thay An.

**Hàng về giỏ lúc An không xem** (REV-08). Job chạy khi 15 phút đã qua, có khi An đã tắt máy. Hôm sau An mở giỏ, thấy 2 đôi mà không hiểu từ đâu ra. Nên giỏ nhớ thêm hai cột:

| Cột | Nghĩa |
|---|---|
| `restored_from` | Mã đơn vừa đưa hàng về |
| `restored_capped` | Có size bị cắt về 5 (giỏ đã có 4 đôi, đơn trả về 2) |

`GET /cart` trả `restored`, trang giỏ báo: "Đơn SS-2026-000140 chưa được thanh toán nên đã hủy, hàng trong đơn đã về lại giỏ. Hãy kiểm tra giỏ trước khi đặt lại." An sửa giỏ (thêm, đổi, xóa) thì thông báo tự mất: nó đã làm xong việc. 📄 [Cart.java](../backend/src/main/java/com/strideshop/cart/domain/model/Cart.java), `restore` và `forgetRestore`.

Để An khỏi bị bất ngờ ngay từ đầu, trang nhập thẻ **đếm ngược** thời gian giữ hàng ("Còn 12:34 để thanh toán"), lấy từ `reservationExpiresAt` lúc đặt đơn.

Đơn hết hạn vẫn nằm trong lịch sử của An, ghi "Hết hạn thanh toán". Đó là một lần mua có thật; xóa đi thì An không hiểu vì sao có email đặt hàng mà không thấy đơn.

### Chuyện E: tiền về muộn

Đơn đã hết hạn, hàng có thể đã bán cho người khác, rồi Stripe mới báo thu được tiền. Gần như không xảy ra: chuyện D đã hủy PaymentIntent trước khi đóng đơn. Đây là **lưới an toàn** cho trường hợp còn sót, và cho một trường hợp anh em: đơn đã trả bằng một lần thử, rồi một lần thử khác của cùng đơn cũng thu được tiền (mỗi đơn chỉ được trả một lần, BD-16). Tiền của khách không được phép rơi vào khe hở, nên phải có đường xử lý.

Trong 📄 [Payment.java](../backend/src/main/java/com/strideshop/payment/domain/model/Payment.java):

```java
if (status != PaymentStatus.AWAITING) return PaymentConfirmation.REFUND_REQUIRED;
```

và 📄 [HandleProviderEventService.java](../backend/src/main/java/com/strideshop/payment/application/service/HandleProviderEventService.java):

```java
if (recorder.confirm(command.providerRef(), command) == PaymentConfirmation.REFUND_REQUIRED)
    refunder.refund(command.providerRef());          // hoàn toàn bộ, ngoài transaction
```

**Không mở lại đơn.** Hàng có thể không còn; mở lại là hứa điều chưa chắc làm được. Hoàn toàn bộ, đơn giữ nguyên `EXPIRED` (BD-11).

Hoàn tiền lỗi thì webhook trả 503, Stripe gửi lại sau. Vì vậy trường hợp này cố ý **không** ghi "đã xử lý sự kiện" ở bước ① của chương 12: ghi rồi thì lần gửi lại bị bỏ qua. Lý do đầy đủ ở [ADR-0010](adr/0010-late-payment.md).

Nhưng Stripe chỉ gửi lại trong khoảng 3 ngày. Stripe trục trặc lâu hơn thế thì khoản nợ chỉ còn nằm trong log, không ai đọc. Nên REV-08 ghi nợ vào database **ngay lúc biết**, cùng transaction với `confirm` (dòng `lateRefunds.owe` ở chương 12):

```java
if (confirmation == PaymentConfirmation.REFUND_REQUIRED) lateRefunds.owe(providerRef, now);   // payment.late_refund
```

Hoàn xong thì xóa dòng đó. Job hoàn tiền của chương 14 chạy cả danh sách này mỗi phút, nên webhook có thôi gửi thì nợ vẫn được trả. Cùng một ý với chương 14: **nợ nằm trong database, không nằm trong trí nhớ của ai**.

### Học từ đoạn code này

- **Một bài toán, một cơ chế.** Hai tab đặt trùng và "đơn đúng giỏ đang nhìn" là cùng một câu hỏi: giỏ có còn là giỏ lúc xem không? Một cột `version` trả lời cả hai.
- **Có ba câu trả lời, không phải hai**: được, không được, và **chưa biết**. Gọi mạng thì luôn phải tính tới câu thứ ba, và câu trả lời đúng cho "chưa biết" thường là "chờ rồi hỏi lại", không phải đoán.
- **Kiểm lại trong transaction** điều đã biết ngoài transaction.
- **Mọi đường cùng chạm hai thứ phải khóa cùng thứ tự.**
- **`switch` trên enum trả về giá trị** (Java 21): thêm một kết quả mới mà quên xử lý thì code **không biên dịch**.
- **Báo cho người dùng điều hệ thống tự làm** lúc họ không nhìn (thông báo ở giỏ, đếm ngược).

---

## Chương 14. An hủy đơn

### Chuyện gì xảy ra

Quay lại đường chính: đơn `SS-2026-000140` đã `PAID`, kho `6 | 0`. An đổi ý, bấm "Hủy đơn hàng". (Hủy đơn **chưa trả** đơn giản hơn nhiều, đã kể ở chương 13, chuyện C. Chương này là đơn đã thu tiền.)

Phải ra đúng ba điều, **mỗi điều đúng một lần**:

1. Đơn bị hủy.
2. 2 đôi về kho.
3. 2.400.000 ₫ về thẻ của An.

Kể cả khi Stripe đang lỗi, An bấm hai lần, hoặc Bình đúng lúc đó bấm "chuẩn bị hàng".

### Cái khó

Đơn và kho nằm trong database của mình. Tiền nằm ở Stripe. **Không có transaction nào bao được cả hai.** Thử ba chỗ đặt lệnh gọi Stripe hoàn tiền:

| Gọi Stripe hoàn tiền… | Hỏng ở đâu |
|---|---|
| **trong** transaction hủy | Stripe hoàn xong, rồi transaction rollback (lỗi sau đó): tiền đã trả mà đơn vẫn `PAID`, hàng không về kho. Và theo luật chương 0, giữ transaction trong lúc gọi mạng |
| **trước** transaction | Stripe lỗi thì không hủy được đơn. An bấm hủy mà bị từ chối vì một lỗi không phải của An |
| **sau** commit, không ghi lại gì | App tắt đúng lúc đó: đơn đã hủy, hàng đã về kho, mà **không ai nhớ còn nợ An tiền** |

Cách làm: **ghi nợ** trong transaction hủy, gọi Stripe **sau** commit, lỗi thì job trả nợ mỗi phút ([ADR-0013](adr/0013-refund-on-cancel.md)). Hủy đơn luôn thành công ngay; tiền về sau, và chắc chắn về.

### Code: ba khúc, không khúc nào giữ transaction khi gọi mạng

📄 [CancelOrderService.java](../backend/src/main/java/com/strideshop/ordering/application/service/CancelOrderService.java)

```java
// KHÔNG có @Transactional
Order order = access.open(orderNumber, viewer);                      // quyền xem như chương 7
if (!cancelledWhilePending(order)) {                                 // đơn chờ tiền: hỏi Stripe như chương 13
    boolean paid = canceller.cancelForCustomer(order.getId(), now);  // ① một transaction
    if (paid) refunds.refundAfterCommit(order);                      // ② gọi Stripe, sau commit
}
```

### Code ①: một transaction, đơn → kho → ghi nợ

📄 [OrderCanceller.java](../backend/src/main/java/com/strideshop/ordering/application/service/OrderCanceller.java)

```java
Order order = orders.findById(orderId)…;          // ⓐ đọc lại, trong transaction này
cancellation.accept(order);                       // ⓑ order.cancelByCustomer(now)
orders.save(order);                               // ⓒ ghi đơn TRƯỚC
restock.restock(orderId);                         // ⓓ kho 6|0 → 8|0
if (order.isRefundRequired())
    requestRefund.requestRefund(orderId);         // ⓔ chỉ GHI nợ, chưa gọi Stripe
events.publishAll(order.pullDomainEvents());      // outbox: trừ lại số đã bán
```

- ⓐ Đọc lại trong transaction, không dùng object đã đọc ở `CancelOrderService` (lại là "điều biết ngoài transaction có thể đã cũ").
- ⓑ Khách chỉ tự hủy được khi đơn **chưa vào kho xử lý** (`PAID`, `CONFIRMED_COD`). Đang đóng gói hay đang giao thì chỉ nhân viên hủy được (chương 8).
- ⓒ Lưu đơn là **bước ghi đầu tiên**, có chủ ý. Từ lúc này dòng đơn bị khóa; ai muốn đổi cùng đơn phải chờ, và bên thua dừng trước khi đụng kho hay tiền (xem "An hủy đúng lúc Bình bấm" ở dưới).
- ⓓ Lượt giữ hàng đổi `COMMITTED → RETURNED`. Đã `RETURNED` mà gọi lần nữa thì lỗi, nên kho **không bao giờ cộng hai lần**.
- ⓔ Ghi `payment.refund_requested_at`. Đó là **cuốn sổ nợ**: chừng nào thanh toán còn `PAID` mà có cột này, shop còn nợ An tiền.

Hàng của đơn đã trả **về kho, không về giỏ**: An đã mua xong rồi mới đổi ý.

### Code ②: trả nợ

📄 [RefundPaymentService.java](../backend/src/main/java/com/strideshop/payment/application/service/RefundPaymentService.java)

```java
if (!payment.isRefundPending()) return payment.getStatus() == PaymentStatus.REFUNDED;   // hết nợ thì thôi
RefundOutcome outcome = providers.forAttempt(attempt).refund(payment.getOrderNumber(), paidRef);
if (outcome != RefundOutcome.DONE) return false;                     // Stripe đang xử lý, hoặc đã hỏng: còn nợ
recorder.refunded(paidRef);                                          // transaction ngắn: REFUNDED
```

Method này được gọi ở hai nơi: ngay sau commit (②), và bởi job chạy mỗi phút cho các khoản còn nợ đã tới hẹn. Gọi bao nhiêu lần cũng an toàn: hết nợ thì dòng đầu dừng lại.

**Stripe nhận yêu cầu chưa phải là tiền đã về.** Một lần hoàn có vòng đời riêng: `pending` (có thể vài ngày), rồi `succeeded` hoặc `failed`. Trước REV-08, cứ gọi được là ghi "Đã hoàn tiền", kể cả khi sau đó nó hỏng: An thấy "đã hoàn" mà tiền không bao giờ tới. Giờ cổng trả một trong ba kết quả, và chỉ `DONE` mới xóa nợ.

📄 [StripePaymentProvider.java](../backend/src/main/java/com/strideshop/payment/infrastructure/adapter/StripePaymentProvider.java), method `refund`:

1. **Đọc mọi lần hoàn** của PaymentIntent này trước. Có lần `succeeded` → `DONE`. Có lần `pending`/`requires_action` → `PENDING`, không tạo thêm (tạo thêm là hoàn hai lần).
2. Chưa có lần nào → tạo với mã chống trùng `refund-<PaymentIntent>`.
3. Đã có lần hỏng → tạo lần mới với mã `refund-<PaymentIntent>-<số lần hỏng>`. Vì sao phải đổi mã? Mã chống trùng của Stripe chỉ **trả lại câu trả lời cũ** cho cùng mã (trong 24 giờ). Gửi lại mã cũ là nhận lại đúng lần hoàn đã hỏng, mãi mãi.
4. Hỏng 3 lần → `FAILED`, ghi log lỗi `payment.refund.gave-up`. Có gì đó sai mà máy không tự sửa được (thẻ đã đóng chẳng hạn), cần người vào Stripe Dashboard xem ([runbook](runbooks/staging.md#8-khi-có-sự-cố)). Đơn vẫn hiện "Đang hoàn tiền": không nói dối là đã xong.

Bước 1 cũng là thứ giúp "ngay sau commit" và "job mỗi phút" chạy chồng nhau mà vẫn chỉ hoàn một lần: bên sau thấy lần hoàn của bên trước.

| Giờ | Chuyện gì xảy ra | An thấy |
|---|---|---|
| 10:00:00 | Transaction hủy commit, nợ được ghi | |
| 10:00:01 | Gọi Stripe: lỗi mạng. Chỉ ghi log, vì đơn đã hủy thật | "Đã hủy · Đang hoàn tiền" |
| 10:01:00 | 📄 [RefundRetryJob](../backend/src/main/java/com/strideshop/payment/infrastructure/scheduler/RefundRetryJob.java) thấy còn nợ, gọi lại: Stripe nhận, đang `pending` | "Đã hủy · Đang hoàn tiền" |
| 10:02:00 | Job hỏi lại: Stripe báo `succeeded` | "Đã hoàn tiền" |

Stripe ngừng ba ngày cũng không mất khoản nào: nợ nằm trong database, job cứ hỏi lại. Nhưng không hỏi mỗi phút mãi (PAY-01): mỗi lần chưa xong, khoản đó được hẹn lâu hơn, 1 phút, 5 phút, 30 phút, 2 giờ, 6 giờ, rồi mỗi ngày một lần kèm log lỗi `payment.refund.stuck` để người xem. Nhờ vậy 60 khoản hỏng không chiếm hết lô 50 của job, khoản của An đứng sau vẫn tới lượt. Mỗi lời gọi Stripe cũng có hạn (chậm nhất khoảng 22,5 giây kể cả thử lại), và job tự dừng lô sau 4 phút, trước khi khóa 5 phút hết hạn.

### An hủy đúng lúc Bình bấm "chuẩn bị hàng"

| # | An | Bình |
|---|---|---|
| 1 | đọc đơn: `PAID`, version 3 | đọc đơn: `PAID`, version 3 |
| 2 | `UPDATE orders … WHERE version = 3`: khóa dòng | |
| 3 | nhập kho, ghi nợ | `UPDATE … WHERE version = 3`: **đứng chờ** |
| 4 | commit, version thành 4 | chạy tiếp: **0 dòng** → rollback → 409 |

Bình thấy "Đơn vừa đổi", tải lại, thấy `CANCELLED`. Vì lưu đơn là bước ghi đầu tiên (ⓒ), bên thua dừng **trước khi đụng tới kho hay tiền**. Nếu kho được cộng trước rồi mới lưu đơn, bên thua đã cộng kho xong mới biết mình thua, và phải hủy nhiều thứ hơn.

### Học từ đoạn code này

- **Ghi ý định vào database trước, gọi hệ thống ngoài sau, có job làm nốt.** Cùng ý với outbox ở chương 6; hoàn tiền làm trước khi có outbox nên đi đường riêng.
- **"Đã gửi yêu cầu" khác "đã xong".** Hỏi trạng thái thật trước khi ghi xong.
- **Mã chống trùng chỉ trả lại câu trả lời cũ.** Muốn thử lại sau khi hỏng thì phải là mã mới.
- **Xếp bước dễ thua lên đầu**: bên thua dừng sớm, ít phải hủy.
- **Nhiều lớp chống trùng cho tiền**: trạng thái đơn, trạng thái thanh toán, đọc các lần hoàn đã có, và mã chống trùng phía Stripe.

> **Sau chương 14:** đơn `CANCELLED`, thanh toán `REFUNDED`, kho về `8 | 0`

---

## Chương 15. An quên mật khẩu

### Chuyện gì xảy ra

An quên mật khẩu, và còn nghi có người đăng nhập được vào tài khoản mình trên một máy lạ. An cần ba điều:

1. Đặt mật khẩu mới **chỉ bằng email**.
2. Link **chỉ dùng một lần**, và hết hạn sau 30 phút.
3. Đổi xong thì **mọi máy đang đăng nhập bị đá ra**, kể cả máy lạ.

### Code: xin link

📄 [ForgotPasswordService.java](../backend/src/main/java/com/strideshop/identity/application/service/ForgotPasswordService.java)

```java
// KHÔNG có @Transactional
Optional<Account> found = accounts.findByEmail(email);
if (found.isEmpty()) return;                                             // ① vẫn trả 202
String token = SecretTokens.newToken();
resets.replace(PasswordReset.issue(id, SecretTokens.hash(token), now));  // ② tự commit
mail.sendResetLink(account.getEmail(), token);                           // ③ @Async
```

- ① Email không có tài khoản: vẫn trả 202 "nếu email có tài khoản, thư sẽ tới". Trả 404 "không có tài khoản" thì ai cũng dò được email nào là khách của shop.
- ② Mỗi tài khoản **một dòng** link: xin link mới thì link cũ chết. Kẻ xấu đã thấy một link cũ trong hộp thư cũng vô dụng. Commit **trước** khi gửi mail, kẻo An bấm link khi database chưa biết nó.
- ③ Gửi mail ở thread khác. Nếu chờ máy chủ mail (1–2 giây) thì email có tài khoản trả lời chậm hơn hẳn email không có, **bấm giờ** là dò ra, công sức ở ① thành vô ích.

**Vì sao ở đây `@Async` mà không dùng outbox như chương 6?** Bảng chương 0: mất cũng chịu được, vì An đang ngồi chờ thư; không thấy thư thì An tự bấm "gửi lại". Email xác nhận đơn thì khác: An không hề biết có thư đó để mà chờ, mất là mất luôn.

Link trong mail: `http://localhost:3000/reset-password#token=…`

- Địa chỉ web lấy từ **cấu hình**, không từ header `Host` của request. Lấy từ `Host` thì kẻ xấu gửi request với `Host: shop-gia.com`, và An nhận một email **thật** của shop, dẫn tới trang giả để lấy mật khẩu mới.
- Token nằm sau dấu `#`. Trình duyệt **không bao giờ** gửi phần sau `#` lên server, nên token không lọt vào log của nginx hay của bên phân tích truy cập.

### Code: đổi mật khẩu

📄 [PasswordResetLifecycle.java](../backend/src/main/java/com/strideshop/identity/application/service/PasswordResetLifecycle.java)

```java
@Transactional
public void complete(String tokenHash, String newPasswordHash) {
    PasswordReset reset = resets.findByTokenHashForUpdate(tokenHash)…;  // ① khóa dòng link
    reset.redeem(now);                                                  // ② đã dùng / hết 30 phút → lỗi
    resets.save(reset);
    account.changePassword(newPasswordHash);                            // ③
    accounts.save(account);
    sessions.revokeAll(account.getId(), now);                           // ④ đá mọi máy ra
}
```

Ba việc ②③④ phải cùng xong, nên nằm chung một transaction:

| Thiếu | Hỏng ở đâu |
|---|---|
| ② | Link dùng lại được: ai thấy link trong hộp thư lúc sau cũng đổi được mật khẩu |
| ③ | Không có gì xảy ra |
| ④ | Đổi mật khẩu vô ích: kẻ đang ở trong vẫn giữ phiếu đổi (chương 9), ở lại thêm 7 ngày |

Mật khẩu mới được băm **trước** khi gọi method này, ngoài transaction, vì băm mất khoảng 250 ms (như chương 9). Hai tab cùng gửi một link: tab sau chờ ở ①, đọc lại thấy đã dùng, nhận 400.

Sau khi đổi, trang **không** đăng nhập luôn: An phải tự gõ mật khẩu mới. Vì sao bất tiện vậy? Link có thể đã bị ai đó dùng thay An; tự đăng nhập luôn thì người đó có phiên ngay. Bắt gõ lại thì chỉ người biết mật khẩu mới vào được.

### Học từ đoạn code này

- **Trả lời giống nhau và nhanh như nhau** cho "có" và "không có", mỗi khi sự tồn tại là thông tin riêng tư.
- **Kiểm nhanh không khóa trước, kiểm thật có khóa sau.** Service xem trước link để khỏi băm vô ích; chốt thật là ①.
- **Đổi mật khẩu phải kèm thu hồi mọi phiên.**
- **Không xây URL từ dữ liệu của request** (`Host`).

---

# Hậu trường

## Chương 16. Công việc của admin

### Bình và Cường cùng sửa một sản phẩm

Cả hai mở trang Evo Runner lúc 9:00. Bình đổi giá thành 1.250.000, lưu lúc 9:02. Cường vẫn nhìn trang mở từ 9:00 (giá cũ), sửa tên rồi lưu lúc 9:05. Form của Cường gửi **cả form**, gồm giá cũ. Không xử lý thì **giá của Bình bị ghi đè** về 1.200.000, mà không ai biết. Lỗi này tên là **lost update**.

Cách chữa: màn hình gửi kèm số `version` nó đã đọc lúc mở. 📄 [ProductJpaRepository.java](../backend/src/main/java/com/strideshop/catalog/infrastructure/persistence/repository/ProductJpaRepository.java), method `claim`:

```java
@Query("UPDATE ProductJpaEntity e SET e.version = e.version + 1, …, e.updatedBy = :editorId"
        + " WHERE e.id = :id AND e.version = :version")
int claim(UUID id, long version, UUID editorId);      // 1: được sửa. 0: có người sửa trước
```

| Giờ | Bình | Cường | `version` trong DB |
|---|---|---|---|
| 9:00 | mở trang, thấy v5 | mở trang, thấy v5 | 5 |
| 9:02 | lưu với v5: trúng, thành v6 | | 6 |
| 9:05 | | lưu với v5: **0 dòng** → 409, "Bình vừa sửa sản phẩm này" | 6 |

`version` là số Cường **đã nhìn thấy**, không phải số vừa đọc lại từ database.

**Vì sao `@Version` của JPA chưa đủ?** `@Version` so số lúc *nạp* entity với số lúc *ghi*, cả hai trong **cùng một request**. Request của Cường lúc 9:05 nạp bản v6 (đã có giá của Bình), áp form của Cường lên, ghi với v6: `@Version` thấy khớp, cho qua. Nó bảo vệ hai request chạy chen nhau trong vài mili giây, không bảo vệ hai người mở màn hình cách nhau năm phút.

Mọi lần sửa đi qua một cửa. 📄 [ProductEditor.java](../backend/src/main/java/com/strideshop/catalog/application/service/ProductEditor.java)

```java
@Transactional(propagation = Propagation.MANDATORY)
public AdminProductView edit(UUID productId, long version, UUID adminId, String action, Consumer<Product> change) {
    Product product = products.claimForEdit(productId, version, adminId)…;   // giành trước
    change.accept(product);                                                  // sửa sau
    return AdminProductView.of(products.save(product));
}
```

Sửa tên, thêm màu, thêm size, đổi ảnh, đưa ra bán đều là một `change` khác nhau truyền vào. Phần chung (giành version, lưu, trả kết quả) viết một lần. Không có thao tác nào quên kiểm `version`, vì không có đường nào khác để sửa.

### Bình chỉnh kho trong lúc khách đang mua

Kho `8 | 3`: có 8 đôi, 3 đôi đang giữ cho đơn thẻ chờ trả. Bình phát hiện 6 đôi bị hỏng, bớt 6. Nếu cho, kho còn `2 | 3`: đã hứa 3 mà chỉ có 2.

📄 [StockAdjustmentJdbcAdapter.java](../backend/src/main/java/com/strideshop/inventory/infrastructure/adapter/StockAdjustmentJdbcAdapter.java)

```sql
UPDATE inventory.stock_item
SET on_hand = on_hand + :delta, version = version + 1     -- cộng thêm, không gán số mới
WHERE sku_id = :skuId AND on_hand + :delta >= reserved    -- 8 − 6 = 2 < 3 → 0 dòng → 409
RETURNING on_hand, reserved
```

Đúng mẫu của chương 5: điều kiện nằm trong câu ghi. Bình nhận 409 kèm số đang giữ, biết phải chờ đơn kia xong. Khách đang giữ hàng không bị ảnh hưởng.

**Vì sao "cộng thêm" chứ không "gán số mới"?** Bình nhìn thấy 8, muốn còn 2, nên gửi `on_hand = 2`? Trong lúc Bình nhìn và bấm, một khách COD vừa mua 1 đôi (kho thành 7). `SET on_hand = 2` thì đôi vừa bán biến mất khỏi sổ, kho lệch 1. `on_hand + (−6)` thì ra 1, đúng.

Cũng vì là cộng thêm, API này **bắt buộc** có `Idempotency-Key` (như đặt đơn): Bình bấm hai lần không thành bớt 12. Mỗi lần chỉnh ghi vào sổ kho: ai làm, bao nhiêu, vì sao.

### Ngừng bán

`archive()` chỉ đổi trạng thái, **không xóa gì**:

| Chỗ | Chuyện xảy ra |
|---|---|
| Danh sách, trang chi tiết | Biến mất, link cũ trả 404 |
| Giỏ đang có đôi đó | Dòng báo ngừng bán; phải bỏ đi mới tính tiền được (`CART_ITEM_UNAVAILABLE`, chương 4) |
| Đơn đã đặt | Không đổi, vì đơn giữ bản chép (chương 5) |

Xóa thật thì đơn cũ trỏ vào hư không, lịch sử kho mất dấu. Và Bình có thể muốn bán lại mẫu đó mùa sau (`publish` lại).

### Danh mục

Hiện chỉ có API, chưa có màn hình (TD-29). 📄 [Category.java](../backend/src/main/java/com/strideshop/catalog/domain/model/Category.java)

```java
.slug(parent.slug + "-" + segment)      // men-shoes-running, dùng trong URL
.path(parent.path + "/" + segment)      // men/shoes/running, dùng để lấy cả cây con
```

Lấy mọi sản phẩm trong "Giày nam" (kể cả "Chạy bộ", "Leo núi" bên dưới) là `path = 'men/shoes' OR path LIKE 'men/shoes/%'`: một câu, dùng được index, không cần đệ quy. Đổi tên danh mục thì `slug` và `path` **giữ nguyên**, vì chúng nằm trong URL đã chia sẻ (như slug sản phẩm ở chương 1). Ẩn danh mục thì cả cây con rời menu, sản phẩm bên trong vẫn bán.

### Học từ đoạn code này

- **Lost update** xảy ra ở mọi màn hình sửa. Cách chữa: gửi lại version đã **nhìn thấy**, không phải version vừa đọc.
- **Cộng dồn thay cho gán** khi giá trị có thể bị người khác đổi cùng lúc. Và cộng dồn thì cần idempotency key.
- **Nhận một hàm làm tham số** (`Consumer<Product> change`): phần chung viết một lần, phần khác nhau truyền vào.
- **Không xóa cứng** thứ mà đơn cũ còn nhắc tới.

---

## Chương 17. Ban đêm, hệ thống tự dọn

Bảng cứ lớn lên dù không ai bấm gì: mỗi khách ghé xem có thể để lại một giỏ, mỗi lần đổi phiếu thêm một dòng, mỗi đơn thêm vài sự kiện. Không dọn thì vài tháng sau bảng nặng gấp trăm lần dữ liệu còn dùng. Năm job xóa phần không còn dùng:

| Job | Chạy lúc (giờ VN) | Xóa gì | Giữ lại gì |
|---|---|---|---|
| 📄 [AbandonedCartCleanupJob](../backend/src/main/java/com/strideshop/cart/infrastructure/scheduler/AbandonedCartCleanupJob.java) | 03:23 | Giỏ vãng lai 30 ngày không đổi; dấu "giỏ này đã gộp vào tài khoản nào" (`cart.merged_cart`) quá 30 ngày | Giỏ của tài khoản. (Trước REV-07 còn phải giữ giỏ có đơn chờ trả tiền; giờ đơn không cần giỏ nữa) |
| 📄 [EndedSessionCleanupJob](../backend/src/main/java/com/strideshop/identity/infrastructure/scheduler/EndedSessionCleanupJob.java) | 03:43 | Phiên đã kết thúc quá 30 ngày | Phiên còn sống, **kể cả phiếu đã dùng**: cần nó để phát hiện trộm (chương 9) |
| 📄 [OutboxJobs](../backend/src/main/java/com/strideshop/common/messaging/outbox/OutboxJobs.java) | 04:03 | Sự kiện đã gửi quá 7 ngày; dấu "đã làm" quá **30 ngày** | Sự kiện chưa gửi hoặc đã bỏ cuộc. Dấu sống lâu hơn sự kiện vì một tin có thể còn bản thứ hai nằm trong queue lỗi hàng tuần, chờ người chạy lại |
| 📄 [IdempotencyKeyCleanupJob](../backend/src/main/java/com/strideshop/common/job/IdempotencyKeyCleanupJob.java) | phút 17 mỗi giờ | `Idempotency-Key` quá 24 giờ | Mã còn hạn |

Cột "Giữ lại gì" quan trọng hơn cột "Xóa gì". Mỗi ô ở đó là một lần ai đó hỏi "xóa cái này thì có gì hỏng không?". Ví dụ dòng phiên: phiếu đã dùng trông như rác, nhưng xóa nó thì kẻ trộm gửi lại phiếu cũ, server không nhận ra là "đã dùng", và chương 9 mất tác dụng.

Giờ chạy lệch nhau (03:23, 03:43, 04:03), lúc shop vắng nhất, để các job không tranh database với nhau.

```java
@Scheduled(cron = "${strideshop.cart.cleanup.cron:0 23 20 * * *}", zone = "UTC")   // 20:23 UTC = 03:23 VN
@SchedulerLock(name = "abandoned-cart-cleanup", lockAtMostFor = "PT30M")            // nhiều máy chủ: một máy chạy
public PurgeRun run() { … }
```

Giờ viết theo UTC: dự án quy ước mọi thời gian là UTC, lấy từ bean `Clock` chứ không gọi `Instant.now()` trần (nhờ vậy test đặt được giờ giả). `@SchedulerLock` (ShedLock): khi chạy hai máy chủ, cả hai cùng tới 20:23; ShedLock giữ một dòng khóa trong database, máy nào giành được thì chạy, máy kia bỏ qua.

**Một khách vãng lai quay lại đúng 03:23 thì sao?** Job tìm giỏ trước, xóa sau, nên có khe hở ở giữa: job vừa chọn giỏ của khách (30 ngày không đổi), khách thêm một đôi, job xóa. Câu xóa vì thế **kiểm lại**:

```sql
DELETE FROM cart.cart
WHERE id IN (:ids) AND customer_id IS NULL AND updated_at < :before
```

Khách vừa thêm hàng thì `updated_at` là mới, điều kiện không khớp, giỏ được giữ. Lại là mẫu "điều kiện trong câu ghi" của chương 5.

### Học từ đoạn code này

- **Xóa từng lô nhỏ** (500 giỏ), mỗi lô tự commit: không giữ khóa lâu, một lô lỗi không mất các lô đã xong.
- **ShedLock**: khóa bằng một dòng trong database để nhiều máy chủ không cùng chạy một job.
- **Điều kiện xóa nằm trong câu xóa**, không chỉ ở bước tìm.
- **Viết rõ cái gì được giữ lại và vì sao.**

---

# Tổng kết

## Chương 18. Nhìn lại cả câu chuyện

### Kho của Evo Runner, size 42

| Chương | Chuyện | Kho |
|---|---|---|
| 1 | Bình nhập 10 đôi | `10 \| 0` |
| 5 | An đặt COD: giữ rồi bán ngay | `10 \| 2` → `8 \| 0` |
| 12 | An đặt thẻ, đang chờ tiền | `8 \| 2` |
| 12 | Stripe báo đã thu | `6 \| 0` |
| 14 | An hủy, hàng về | `8 \| 0` |

Nhánh phụ của chương 13 (đơn thẻ hết hạn): `8 | 2` → `8 | 0`, hàng về giỏ.

### Bảy ý lặp lại khắp hệ thống

| Ý | Chống chuyện gì | Chương |
|---|---|---|
| **Việc phải đúng cùng nhau thì chung transaction** | Có đơn mà không có hàng; tiền ghi nhận mà đơn vẫn chờ | 5, 12, 14 |
| **Điều kiện nằm trong câu ghi** | Bán hai lần đôi cuối; xóa giỏ vừa được dùng | 5, 16, 17 |
| **Mỗi việc một mã, làm rồi thì bỏ qua** | Bấm hai lần, tin gửi trùng | 5, 6, 12, 14 |
| **Không gọi mạng khi đang mở transaction** | Stripe chậm làm cả shop đứng | 1, 12, 13, 14 |
| **Ghi ý định trước, làm sau, có job làm nốt** | App chết giữa chừng là mất việc, mất tiền của khách | 6, 13, 14 |
| **Không tin client** | Sửa giá, giả "đã trả", mạo tên | 4, 8, 12 |
| **Khách thấy kết quả ngay thì làm cùng transaction; không ai chờ thì đưa ra outbox** | Mini-cart sai một nhịp, checkout mở ra trống | 5, 6, 13 |

Nếu chỉ nhớ một câu: **để database quyết những gì database quyết được** (khóa chính, `ON CONFLICT`, `UPDATE … WHERE`, transaction), vì nó đảm bảo một câu không bị chen ngang, còn Java thì không.

### Hai việc xảy ra cùng lúc

| Tình huống | Cái gì chặn | Kết quả |
|---|---|---|
| Hai người mua đôi cuối | `UPDATE … WHERE on_hand - reserved >= qty` | Một người được, người kia 409 |
| An bấm "Đặt hàng" hai lần | Khóa chính `common.idempotency_key` | Một đơn |
| Hai tab cùng đặt một giỏ | Khóa lạc quan của giỏ (`version`), trong transaction đặt đơn | Một đơn, tab kia 409 `CART_CHANGED` |
| Tab kia đổi size trong lúc tab này đang ở bước thanh toán | `expectedCartVersion` so với phiên bản giỏ | 409 `CART_CHANGED`, tóm tắt tải lại; đơn đúng là thứ đang hiện |
| Hai tab cùng sửa giỏ | Cột `version` của giỏ; `BroadcastChannel` báo tab kia đọc lại | Hai lần ghi cùng lúc: một lần 409. Ghi nối đuôi: người bấm sau thắng, tab kia thấy giỏ mới ngay |
| Bấm đúp "Thêm vào giỏ" | Lượt ghi giỏ của một tab xếp hàng (`scope`) | Một giỏ, đúng 2 đôi |
| Hủy đơn chưa trả đúng lúc tab kia đặt đơn | Cùng chiều khóa kho → thanh toán → đơn → giỏ | Xếp hàng, không deadlock |
| Hai đơn mua {A, B} và {B, A} | Khóa SKU theo thứ tự | Xếp hàng, không deadlock |
| Stripe gửi trùng sự kiện | Khóa chính `payment.processed_provider_event` | Xử lý một lần |
| RabbitMQ giao trùng tin | Khóa chính `common.processed_event` | Làm một lần |
| Webhook và job hết hạn cùng đụng một đơn | Hỏi Stripe trước, kiểm lại trong transaction, cột `version` | Một bên thắng, bên kia rollback |
| An hủy đúng lúc Bình đóng gói | Lưu đơn trước + cột `version` | Một bên thắng, kia 409 |
| Lần hoàn tiền và job chạy chồng nhau | Đọc các lần hoàn đã có, tạo bằng mã chống trùng `refund-…` của Stripe | Hoàn một lần |
| Hai tab cùng gộp giỏ | Xóa giỏ vãng lai cùng transaction | Cộng một lần |
| Hai tab cùng đổi một phiếu | `FOR UPDATE` dòng phiếu | Một tab được, kia thử lại |
| Hai tab cùng thêm địa chỉ thứ 10 | `FOR UPDATE` dòng sổ | Tab sau 409 |
| Hai admin cùng sửa sản phẩm | `claim` với version đã nhìn thấy | Người sau 409 |
| Nhiều máy chủ cùng tới giờ chạy job | ShedLock | Một máy chạy |

Nhìn cột giữa: gần như mọi dòng đều do **database** hoặc Stripe quyết định, không phải một câu `if` trong Java. Câu `if` chỉ đúng khi chạy một mình.

### Muốn tìm code của một luồng

1. Tìm URL trong `*/infrastructure/restapi/*Controller.java`.
2. Controller gọi `XxxUseCase` → mở `XxxService` cùng tên ở `application/service`.
3. Trong service, nhìn `@Transactional` trước: nó cho biết những gì cùng xong hoặc cùng hủy. Không có `@Transactional` thường là **cố ý** (method gọi mạng hoặc băm mật khẩu); đọc comment ở đầu class để biết vì sao.
4. Luật nằm ở `domain/model`, SQL nằm ở `infrastructure/adapter`.
5. Test `…IT` cùng tên cho thấy các tình huống đã nghĩ tới, kể cả các tình huống chạy cùng lúc.

---

## Chương 19. Tự kiểm tra

Trả lời trước khi mở đáp án. Trả lời được hết là bạn đã hiểu phần cốt lõi. Mỗi câu hỏi đều có dạng "bỏ hoặc đổi một dòng thì hỏng ở đâu": đó cũng là cách tốt nhất để đọc code của người khác.

1. Đặt đơn so cả `expectedTotal` lẫn `expectedCartVersion`. Bỏ một trong hai thì hỏng ở đâu?
2. Bỏ `AND on_hand - reserved >= :qty` khỏi câu giữ hàng thì hỏng ở đâu?
3. Đưa việc bỏ hàng khỏi giỏ ra sau commit (qua outbox) thì An thấy gì ngay sau khi đặt, và hai tab cùng đặt một giỏ thì sao?
4. Đổi `PaymentEventsListener` sang chạy sau commit thì có thể sinh ra dữ liệu sai nào?
5. Ghi `published_at` **trước** khi gửi lên RabbitMQ thì hỏng ở đâu? Ghi sau thì vì sao số đã bán vẫn không bị cộng hai lần?
6. An trả tiền ở giây 899, job hết hạn chạy ở giây 901, webhook tới ở giây 905. Kể lại từng bước.
7. Trong `SessionLifecycle`, trường hợp `REUSED` mà ném lỗi thay vì trả kết quả thì sao?
8. Chuyển `requestRefund` ra sau commit, cạnh lệnh gọi Stripe. App tắt đúng giữa hai bước thì sao?
9. Bỏ `carts.delete(guest)` trong `CartMerger`. An đăng nhập lại lần nữa thì thấy mấy đôi?
10. Email xác nhận đơn hàng thật (NOTI-01) nên dùng `@Async` hay outbox? Vì sao không giống email quên mật khẩu?
11. Đơn thẻ hết hạn thì hàng về giỏ trong transaction đóng đơn. Đưa việc đó ra outbox thì "Đổi cách thanh toán" hỏng ở đâu?
12. Hoàn tiền: bỏ bước "đọc mọi lần hoàn đã có", cứ gửi lại mã `refund-<PaymentIntent>` mỗi lần job chạy. Lần đầu Stripe báo `failed` thì sao?
13. Đổi 2 phút trong `IdempotencyFilter` thành 2 giây thì sao?

<details><summary>Gợi ý trả lời</summary>

1. Bỏ `expectedTotal`: giá tăng trong lúc An gõ địa chỉ thì An bị tính số tiền chưa đồng ý (giỏ không lưu giá nên phiên bản giỏ không đổi). Bỏ `expectedCartVersion`: tab khác đổi size cùng giá thì tổng vẫn khớp, An nhận đôi khác với đôi đang hiện; và không còn gì chặn hai tab đặt cùng một giỏ.
2. Không còn biết "thiếu hàng" qua số dòng trúng. Bảng còn ràng buộc `ck_stock_item_available` nên không bán quá, nhưng khách nhận lỗi 500 thay vì "hết hàng". Ràng buộc là lưới an toàn cuối, điều kiện trong câu `UPDATE` mới là đường chính.
3. Mini-cart hiện số cũ một nhịp, web phải đoán lúc nào dọn xong. Và giỏ còn nguyên ở phiên bản cũ một lúc sau commit, nên tab thứ hai vẫn đặt được cùng giỏ đó: lại phải thêm một ràng buộc DB riêng. Trong transaction thì khóa lạc quan của giỏ chặn luôn: tab chậm nhận `CART_CHANGED`, đơn không lập.
4. Thanh toán `PAID` đã commit mà đơn vẫn `PENDING_PAYMENT`, nếu bước sau lỗi hoặc app chết. Job hết hạn sau đó còn có thể hủy đơn đã trả tiền.
5. Chết ở giữa thì giấy đã đánh dấu mà chưa gửi: mất việc. Ghi sau thì có thể gửi hai lần, nhưng dấu trong `processed_event` đã commit cùng lần cộng số bán nên lần hai bị bỏ qua.
6. Job thấy quá hạn, hỏi Stripe trước khi đóng; Stripe nói đã thu, nên job ghi `PAID` và bán kho, không hủy. Webhook tới sau thấy đã ghi nhận, trả 200, không làm gì thêm. An không bị hủy đơn.
7. Ném lỗi là rollback cả việc hủy phiên. Kẻ trộm dùng tiếp được.
8. Đơn đã hủy, hàng đã về kho, nhưng không còn dấu vết nào cho biết shop nợ An tiền. Job không có gì để làm nốt.
9. Giỏ vãng lai vẫn còn nên bị cộng lần nữa: 3 đôi thay vì 2.
10. Outbox. An không biết có thư đó để mà bấm gửi lại, nên mất là mất luôn. Với quên mật khẩu, An đang chờ và tự xin lại được.
11. Web mở checkout ngay sau khi hủy, lúc đó hàng có thể chưa về: An thấy "Giỏ hàng trống" dù vừa bấm đổi cách trả. Đây là việc An đứng chờ, nên phải xong cùng lúc với việc hủy.
12. Mã chống trùng của Stripe chỉ trả lại câu trả lời cũ: mỗi lần job chạy đều nhận lại đúng lần hoàn đã `failed`. Tiền không bao giờ về, đơn hiện "Đang hoàn tiền" mãi. Và nếu ghi "đã hoàn" ngay khi gọi được (như trước REV-08) thì còn tệ hơn: An thấy "Đã hoàn tiền" mà không có tiền.
13. Một lần đặt đơn chậm (database bận, khóa kho phải chờ) có thể quá 2 giây trong khi vẫn đang chạy. Request gửi lại lúc đó lấy được mã, chạy song song với lần đầu: lại có nguy cơ hai đơn (chỉ còn khóa lạc quan của giỏ chặn). Ngưỡng phải lớn hơn hẳn thời gian chạy chậm nhất có thể.

</details>

### Tự thử bằng tay

Chạy `docker compose -f infra/docker/docker-compose.yml up -d`, rồi backend với profile `local` (lệnh ở [README](../README.md)). Các lệnh dưới chạy trong Git Bash; backend chạy cổng khác thì sửa dòng `A=`.

```bash
A=http://localhost:8080/api/v1
J='Content-Type: application/json'
```

**Đóng vai kẻ trộm phiếu** (chương 9), với một tài khoản đã đăng ký:

```bash
curl -s -c an.txt -H "$J" -d '{"email":"an@example.com","password":"giay chay bo 42"}' $A/auth/login
cp an.txt trom.txt                                    # kẻ trộm chép phiếu
curl -s -b an.txt -c an.txt -X POST $A/auth/refresh   # An đổi phiếu: được
sleep 11
curl -s -b trom.txt -X POST $A/auth/refresh           # phiếu cũ quay lại: 401, hủy cả phiên
curl -s -b an.txt -X POST $A/auth/refresh             # An cũng 401, phải đăng nhập lại
```

`sleep 11` để vượt cửa sổ 10 giây dành cho hai tab (chương 9, ③). Không chờ thì phiếu cũ chỉ nhận 409 "thử lại".

**Đặt với giá sai** (chương 13, chuyện A). Thay `<sku>` bằng một id còn hàng:

```bash
curl -s -c c.txt -b c.txt -H "$J" -d '{"skuId":"<sku>","quantity":1}' $A/cart/items > /dev/null
Q=$(curl -s -b c.txt -H "$J" -d '{"shippingMethod":"STANDARD"}' $A/checkout/quote)
V=$(echo "$Q" | node -p 'JSON.parse(require("fs").readFileSync(0)).data.cartVersion')
T=$(echo "$Q" | node -p 'JSON.parse(require("fs").readFileSync(0)).data.total.amount')
order() {   # $1 = tổng gửi lên, $2 = phiên bản giỏ gửi lên
  curl -s -b c.txt -H "$J" -H "Idempotency-Key: $(node -p 'crypto.randomUUID()')" -d '{"email":"an@example.com","shippingAddress":{"fullName":"An","phone":"0900000000","line1":"1 Le Loi","ward":"Ben Nghe","province":"Ha Noi"},"shippingMethod":"STANDARD","paymentMethod":"COD","expectedTotal":{"amount":'"$1"',"currency":"VND"},"expectedCartVersion":'"$2"'}' $A/checkout/orders
}
order 1 $V        # 409 PRICE_CHANGED, kèm tổng đúng
```

**Đổi giỏ sau khi xem tóm tắt** (chương 13, chuyện B): thêm một đôi nữa rồi đặt với phiên bản cũ.

```bash
curl -s -b c.txt -H "$J" -d '{"skuId":"<sku>","quantity":1}' $A/cart/items > /dev/null
order $T $V       # 409 CART_CHANGED: giỏ không còn là giỏ lúc xem
```

**Tắt RabbitMQ rồi đặt đơn** (chương 6):

```bash
docker compose -f infra/docker/docker-compose.yml stop rabbitmq
# lấy lại báo giá (Q, V, T như trên) rồi: order $T $V → vẫn 201, giỏ trống ngay
docker compose -f infra/docker/docker-compose.yml exec -T postgres psql -U app -d strideshop -c   "SELECT event_type, published_at FROM common.outbox_event ORDER BY created_at DESC LIMIT 1"   # published_at trống: đang chờ
docker compose -f infra/docker/docker-compose.yml start rabbitmq
# chạy lại câu SELECT: vài giây tới nửa phút sau published_at có giá trị, email và số bán đã đi
```
