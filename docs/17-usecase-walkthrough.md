# 17. Một câu chuyện, toàn bộ hệ thống

Tài liệu này kể **một câu chuyện từ đầu tới cuối**: Bình mở bán một đôi giày, An mua, đổi ý, hủy, nhận lại tiền. Mọi luồng của StrideShop xuất hiện đúng lúc câu chuyện cần tới nó. Đọc xong bạn biết bấm nút nào thì code nào chạy, và vì sao code được viết như vậy.

**Mỗi chương có cùng bố cục:**

1. **Chuyện gì xảy ra**: An hoặc Bình làm gì, request nào được gửi.
2. **Code**: đoạn quan trọng, đánh số ①②③ và giải thích ngay bên dưới.
3. **Vì sao làm thế**: làm cách khác thì hỏng ở đâu.
4. **Học từ đoạn code này**: kỹ thuật dùng lại được ở dự án khác.

Code đã **lược bớt** (bỏ log, import, chỗ dài viết `…`). Dấu 📄 dẫn tới file đầy đủ: mở file rồi tìm tên method được nhắc.

| Phần | Chương |
|---|---|
| **Chuẩn bị** | [0. Những điều cần biết trước](#chương-0-những-điều-cần-biết-trước) |
| **Tuần 1: đôi giày đầu tiên** | [1. Bình đưa giày ra bán](#chương-1-bình-đưa-giày-ra-bán) · [2. An xem hàng](#chương-2-an-xem-hàng) · [3. An bỏ vào giỏ](#chương-3-an-bỏ-vào-giỏ) · [4. Tính tiền](#chương-4-tính-tiền) · [5. An đặt đơn COD](#chương-5-an-đặt-đơn-cod) · [6. Việc chạy sau khi đặt](#chương-6-việc-chạy-sau-khi-đặt) · [7. An xem lại đơn](#chương-7-an-xem-lại-đơn) · [8. Bình giao hàng](#chương-8-bình-giao-hàng) |
| **Tuần 2: An thành khách quen** | [9. An tạo tài khoản](#chương-9-an-tạo-tài-khoản) · [10. Giỏ đi theo An](#chương-10-giỏ-đi-theo-an) · [11. Sổ địa chỉ](#chương-11-sổ-địa-chỉ) · [12. An trả bằng thẻ](#chương-12-an-trả-bằng-thẻ) · [13. Khi việc trả tiền trục trặc](#chương-13-khi-việc-trả-tiền-trục-trặc) · [14. An hủy đơn](#chương-14-an-hủy-đơn) · [15. An quên mật khẩu](#chương-15-an-quên-mật-khẩu) |
| **Hậu trường** | [16. Công việc của admin](#chương-16-công-việc-của-admin) · [17. Ban đêm, hệ thống tự dọn](#chương-17-ban-đêm-hệ-thống-tự-dọn) |
| **Tổng kết** | [18. Nhìn lại cả câu chuyện](#chương-18-nhìn-lại-cả-câu-chuyện) · [19. Tự kiểm tra](#chương-19-tự-kiểm-tra) |

**Nếu chỉ có một giờ:** đọc chương 0, 5, 6, 12, 14. Đó là xương sống; các chương khác dễ hơn nhiều.

---

## Chương 0. Những điều cần biết trước

### Nhân vật

| Ai | Là gì |
|---|---|
| **An** | Khách. Lúc đầu chưa có tài khoản |
| **Bình** | Admin của shop, kiêm đóng gói và giao hàng |
| **Cường** | Admin thứ hai, xuất hiện khi cần hai người làm cùng lúc |
| **Evo Runner** | Đôi giày trong chuyện, size 42, giá **1.200.000 ₫** |

### Bản đồ câu chuyện

```
Bình đưa giày ra bán ─► An xem ─► bỏ giỏ ─► tính tiền ─► đặt đơn
                                                           │
                     ┌──────────── COD ────────────────────┴───────── Thẻ ─────────┐
                     ▼                                                             ▼
              đơn chắc chắn ngay                                    giữ hàng 15 phút, chờ tiền
                     │                                                │                    │
                     │◄───────────────── Stripe báo đã thu ───────────┘            không trả │
                     ▼                                                                     ▼
     dọn giỏ, gửi xác nhận, cộng số bán                                   hết hạn, nhả hàng
                     │
        ┌────────────┴─────────────┐
        ▼                          ▼
 Bình đóng gói, giao        An hủy: hàng về kho, hoàn tiền
```

### Một request đi qua những đâu

```
Trình duyệt ─► Controller ─► Service ─► Domain ─► Service ─► Adapter ─► PostgreSQL
               HTTP → lệnh   thứ tự     luật                 SQL / JPA
                             các bước   nghiệp vụ
```

| Lớp | Nhiệm vụ | Nằm ở | Ví dụ |
|---|---|---|---|
| **Controller** | Đổi HTTP thành lệnh, không có luật | `infrastructure/restapi` | `CartController` |
| **Service** | Quyết định thứ tự các bước và chỗ nào là một transaction | `application/service` | `AddCartItemService` |
| **Domain** | Giữ luật: "mỗi dòng giỏ tối đa 5 đôi" | `domain/model` | `Cart`, `Order` |
| **Adapter** | Nói chuyện với database, Stripe, kho ảnh | `infrastructure/adapter` | `CartPersistenceAdapter` |

Service không gọi thẳng adapter mà gọi một **interface** (`CartRepositoryPort`). Nhờ vậy test thay được database bằng bản giả, và domain không biết tới JPA.

Vì `Cart` (luật) và `CartJpaEntity` (hình dạng của bảng) là hai class khác nhau, **sửa `cart` xong phải gọi `carts.save(cart)`**. Hibernate không theo dõi `Cart`, nên quên `save` là mất thay đổi.

### Transaction: cùng có hoặc cùng không

`@Transactional` trên một method nghĩa là mọi câu ghi bên trong **hoặc cùng thành công (commit), hoặc cùng bị hủy (rollback)**. Method ném `RuntimeException` là rollback.

| Viết trong code | Nghĩa |
|---|---|
| `@Transactional` | Có sẵn transaction thì dùng chung, chưa có thì mở mới |
| `propagation = MANDATORY` | Bắt buộc **đã có** transaction, không thì báo lỗi. Dùng cho việc không được phép chạy lẻ |
| `propagation = REQUIRES_NEW` | Luôn mở transaction riêng |

### Ba con số của kho

| Cột | Nghĩa |
|---|---|
| `on_hand` | Số đôi thật sự nằm trong kho |
| `reserved` | Số đôi đã hứa cho ai đó |
| `on_hand - reserved` | Số đôi còn bán được |

Từ đây viết kho là `on_hand | reserved`. Kho chỉ đổi theo vài thao tác, ví dụ với 2 đôi:

| Thao tác | Khi nào | Kho đổi |
|---|---|---|
| **reserve** (giữ) | Đặt đơn | `10\|0` → `10\|2` |
| **commit** (bán thật) | COD: ngay lúc đặt. Thẻ: khi tiền về | `10\|2` → `8\|0` |
| **release** (nhả) | Đơn thẻ hết hạn hoặc bị thay | `10\|2` → `10\|0` |
| **restock** (nhập lại) | Hủy đơn đã bán | `8\|0` → `10\|0` |

### Khóa dòng

Khi một transaction `UPDATE` một dòng, PostgreSQL **khóa dòng đó** tới khi transaction kết thúc. Transaction khác muốn `UPDATE` cùng dòng phải chờ, rồi **kiểm lại điều kiện `WHERE` trên dữ liệu mới nhất**. Vế in đậm là thứ chặn bán quá số hàng ở chương 5.

### Việc nào chạy kiểu nào

Code có việc chạy ngay, có việc `@Async`, có outbox, RabbitMQ, có cron. Câu hỏi để chọn: **việc này hỏng hoặc chậm thì đơn của An có được phép sai không?**

| Trả lời | Cách làm | Ví dụ |
|---|---|---|
| Không được sai, phải xong **cùng lúc** với đơn | **Đồng bộ**, chung transaction | Lưu đơn, giữ hàng (chương 5), ghi đã trả tiền (chương 12) |
| Được trễ vài giây, nhưng **không được mất** | **Outbox + RabbitMQ** | Dọn giỏ, gửi xác nhận, cộng số bán (chương 6) |
| Được trễ, **mất cũng chịu được** | **`@Async`** | Email quên mật khẩu: không thấy thư thì An xin lại (chương 15) |
| **Không ai bấm gì**, tới giờ thì làm | **Cron** (`@Scheduled`) | Đơn thẻ quá 15 phút (chương 13), dọn dữ liệu cũ (chương 17) |

---

# Tuần 1: đôi giày đầu tiên

## Chương 1. Bình đưa giày ra bán

### Chuyện gì xảy ra

Sáng thứ Hai, Bình nhập mẫu Evo Runner. Việc này mất cả buổi: gõ thông tin, thêm màu, chờ ảnh, thêm size, nhập 10 đôi vào kho. Trong lúc đó khách **không được thấy** một sản phẩm dở dang.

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

Một **SKU** là thứ bán được: một màu + một size. Giỏ, đơn và kho đều nói chuyện bằng `skuId`.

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

- ① `slug` nằm trong URL. Đặt một lần rồi giữ nguyên dù sau này đổi tên, nên link khách đã lưu vẫn mở được. Trùng thì 409 `PRODUCT_SLUG_TAKEN`.
- ② Code tự sinh id, không chờ database cấp số. Nhờ vậy tạo được cả sản phẩm, màu, size trong bộ nhớ rồi mới lưu một lần.
- ③ Mọi câu đọc của khách đều lọc `PUBLISHED`, nên bản nháp tự ẩn.

### Code: tải ảnh mà backend không phải ôm file

Ảnh nặng tới 5 MB. Nếu đi qua backend, backend giữ kết nối và bộ nhớ suốt lúc tải. Nên trình duyệt gửi **thẳng lên kho ảnh**, backend chỉ cấp giấy phép:

```
trình duyệt ──① xin phép───────────► backend
            ◄─② địa chỉ có chữ ký──
            ──③ PUT file───────────► kho ảnh
            ──④ gắn ảnh vào màu────► backend ──⑤ kiểm file──► kho ảnh
```

📄 [ChangeColorwayImagesService.java](../backend/src/main/java/com/strideshop/catalog/application/service/ChangeColorwayImagesService.java), bước ④⑤:

```java
command.images().stream().filter(url -> !attached.contains(url))
        .forEach(this::requireUploadedImage);                                  // ①
return transaction.execute(status -> editor.edit(…, command.version(), …));    // ②
```

- ① Hỏi kho ảnh: file có đó không, có quá 5 MB không, và **vài byte đầu có đúng là ảnh không**. Trình duyệt khai `image/png` nhưng gửi file khác thì lộ ở đây.
- ② Kiểm xong mới mở transaction. Hỏi kho ảnh là gọi mạng; kho chậm 5 giây mà đang giữ kết nối database thì vài admin là hết kết nối.

Backend chỉ nhận URL dạng `/media/products/<uuid>.<đuôi>` của chính nó. Nếu nhận URL bất kỳ rồi tải về kiểm, người gửi có thể bắt backend gọi vào địa chỉ nội bộ. Lỗ hổng đó tên là **SSRF**.

### Code: thêm size và mở sổ kho cùng lúc

📄 [AddSkuService.java](../backend/src/main/java/com/strideshop/catalog/application/service/AddSkuService.java)

```java
product -> openStock.open(product.addSku(colorwayId, command.size()).getId())
```

Size thuộc module `catalog`, kho thuộc module `inventory`. `OpenStockUseCase` tạo dòng kho `0|0` và đòi phải có sẵn transaction (`MANDATORY`). Trùng size bị từ chối thì dòng kho cũng không còn lại.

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

`isPublishable` của một màu nghĩa là có ảnh **và** có ít nhất một size đang hiện.

- ① Không màu nào đủ: 409 `PRODUCT_NOT_PUBLISHABLE`.
- ② Có màu đủ nhưng màu khác đang hiện mà thiếu: 409 `COLORWAY_NOT_READY`, kèm mã màu. Không chặn thì khách thấy một thẻ trống.
- ③ Ghi ngày ra mắt một lần duy nhất. Ngừng bán rồi bán lại thì hàng cũ không được gắn nhãn "Mới" lần nữa.

Cùng lý do đó, thêm màu mới vào sản phẩm **đang bán** thì màu đó bắt đầu ở trạng thái ẩn. Đủ ảnh, đủ size rồi Bình mới bật lên.

Trang của khách nằm trong cache của Next.js. Lưu xong, trang admin gọi `/admin/products/{id}/refresh-shop` để bỏ bản cũ, nên khách thấy ngay.

### Học từ đoạn code này

- **Luật nằm trong domain, không nằm trong service.** `publish()` tự kiểm điều kiện. Gọi từ đâu cũng không thể đưa ra bán một sản phẩm thiếu ảnh. Không có `setStatus()` công khai để đi vòng.
- **Presigned URL** là cách chuẩn để nhận file lớn: server ký giấy phép, client tải thẳng lên kho.
- `Optional.ifPresent`, `stream().noneMatch(…)`: đọc như câu tiếng Anh, thay cho vòng `for` kèm biến cờ.

> **Kho sau chương 1:** `10 | 0`

---

## Chương 2. An xem hàng

### Chuyện gì xảy ra

Thứ Ba, An mở web, bấm menu "Giày nam", lọc màu đen, size 42, rồi bấm vào Evo Runner.

| An làm | Request |
|---|---|
| Mở menu | `GET /api/v1/categories/tree` |
| Xem danh sách có lọc | `GET /api/v1/products?…` |
| Mở một đôi | `GET /api/v1/products/EVO1` (mã màu) |

### Code: dựng cây menu

Bảng `catalog.category` lưu phẳng, mỗi dòng có `parent_id`. Menu cần dạng cây.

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

- ① Một câu SQL lấy **tất cả**, bỏ danh mục đang ẩn.
- ② Nhóm theo cha: `{Nam → [Giày, Áo], Giày → [Chạy bộ, Leo núi]}`.
- ③ `toNode` tìm con trong map rồi tự gọi lại chính nó cho từng con (đệ quy).

**Nếu hỏi database từng cấp** thì 200 danh mục là 200 câu SQL. Lỗi này tên là **N+1**.

### Code: danh sách có lọc

📄 [ProductListingJdbcAdapter.java](../backend/src/main/java/com/strideshop/search/infrastructure/adapter/ProductListingJdbcAdapter.java)

```java
conditions.add("p.status = 'PUBLISHED'");                              // ①
if (!criteria.colors().isEmpty()) {
    conditions.add("c.color_families && CAST(:colors AS text[])");     // ②
    params.put("colors", criteria.colors().toArray(String[]::new));    // ③
}
```

- ① Luôn có mặt: khách không bao giờ thấy bản nháp.
- ② `&&` trong PostgreSQL là "hai mảng có phần tử chung". Chọn đen và trắng thì ra giày có đen **hoặc** trắng. Các nhóm lọc khác nhau nối bằng `AND`.
- ③ Giá trị khách gửi đi qua **tham số** `:colors`, không nối vào chuỗi SQL. Nối chuỗi là mở cửa cho **SQL injection**.

Câu SQL chia hai tầng: tầng trong chọn 24 id của trang, tầng ngoài mới tính ảnh, nhãn, hết hàng cho đúng 24 dòng đó. Viết một tầng thì phải tính "hết hàng" cho mọi SKU; tách ra giảm từ 17 ms còn 2,6 ms ([số đo](perf/plp-query.md)).

`ORDER BY` luôn kết thúc bằng `c.id`. Nhiều đôi cùng giá mà không có tiêu chí phụ thì thứ tự có thể đổi giữa hai trang: An thấy một đôi hai lần và sót đôi khác.

### Code: trang chi tiết

📄 [ProductQueryService.java](../backend/src/main/java/com/strideshop/catalog/application/service/ProductQueryService.java)

```java
Product product = products.findByColorwayCode(colorwayCode)
        .filter(p -> p.getStatus() == ProductStatus.PUBLISHED)                        // ①
        .orElseThrow(() -> new ProductNotFoundException(colorwayCode));
…
Map<UUID, String> levels = availability.levelsOf(skuIds);                             // ②
```

- ① Bản nháp trả **404 giống hệt mã không tồn tại**. Trả khác đi là để lộ "sắp có sản phẩm này".
- ② `catalog` không đọc bảng của `inventory` mà **hỏi qua use case**, gửi một lượt cả danh sách SKU.

### Học từ đoạn code này

- **Ghi bằng JPA, đọc phức tạp bằng SQL.** Danh sách chỉ để hiển thị, ghép nhiều bảng, cần vài cột. Dựng cả object `Product` cho việc đó là thừa.
- **`Optional` nối chuỗi**: `find → filter → orElseThrow` gói ba trường hợp (không có, bị ẩn, có) vào ba dòng, không có `if (x == null)`.
- **Module không JOIN bảng của nhau.** Ngoại lệ duy nhất là `search`, và nó được ghi lý do ở [ADR-0008](adr/0008-search-read-model.md).

---

## Chương 3. An bỏ vào giỏ

### Chuyện gì xảy ra

An chọn size 42, số lượng 2, bấm "Thêm vào giỏ". Request: `POST /api/v1/cart/items` với `{"skuId": "…", "quantity": 2}`. An chưa có tài khoản.

### Code: trình duyệt cộng số trước khi server trả lời

📄 [use-cart.ts](../frontend/src/features/cart/hooks/use-cart.ts), hook `useAddToCart`

```ts
onMutate: async ({ quantity = 1 }) => {
  await queryClient.cancelQueries({ queryKey: cartKeys.count });                 // ①
  queryClient.setQueryData<number>(cartKeys.count, (n) => (n ?? 0) + quantity);  // ②
},
onError: (error, { quantity = 1 }) => {
  queryClient.setQueryData<number>(cartKeys.count, (n) => Math.max(0, (n ?? 0) - quantity));  // ③
},
onSuccess: (cart) => storeCart(cart),                                            // ④
onSettled: () => {
  if (queryClient.isMutating({ mutationKey: ADD_TO_CART }) === 1)                // ⑤
    void queryClient.invalidateQueries({ queryKey: cartKeys.cart });
},
```

- ① Dừng lần tải số đếm đang dở, kẻo nó về sau và ghi đè số mới.
- ② Cộng ngay: An thấy biểu tượng giỏ nhảy từ 0 lên 2.
- ③ Server từ chối thì **trừ lại đúng phần mình đã cộng**. Không "nhớ số cũ rồi trả lại": An bấm hai lần liền thì số cũ đó không có phần của lượt kia.
- ④ Server đồng ý thì lấy số của server.
- ⑤ Nhiều lượt chồng nhau, câu trả lời có thể về lộn thứ tự. Lượt **cuối cùng** xong thì hỏi lại server số đúng.

### Code: server xử lý

📄 [AddCartItemService.java](../backend/src/main/java/com/strideshop/cart/application/service/AddCartItemService.java)

```java
@Transactional
public CartView execute(AddCartItemCommand command) {
    Cart cart = finder.find(owner).orElse(null);
    if (cart == null) cart = owner.isSignedIn() ? Cart.forCustomer(…) : Cart.forGuest(now);   // ①
    Map<UUID, SkuSummaryView> skus = skuSummaries.findPublished(skusOf(cart, command.skuId()));
    if (!skus.containsKey(command.skuId())) throw new SkuNotFoundException(…);                 // ②
    if (OUT.equals(availability.levelsOf(…).get(command.skuId())))
        throw new SkuOutOfStockException(…);                                                   // ③
    cart.addItem(command.skuId(), command.quantity(), now);                                    // ④
    Cart saved = carts.save(cart);                                                             // ⑤
    return assembler.toView(saved, skus);                                                      // ⑥
}
```

- ① An chưa có giỏ nên tạo mới, lúc này mới nằm trong bộ nhớ. **Giỏ chỉ vào database khi thêm thành công**, nên người chỉ xem hàng không sinh dòng rác.
- ② Đôi này có đang bán không? Không thì 404.
- ③ Hết sạch thì 409 ngay, không đợi tới bước thanh toán.
- ④ Luật nằm ở domain, xem ngay dưới.
- ⑥ Ghép tên, ảnh, **giá hiện tại** để trả về. Giỏ trong database không lưu giá.

📄 [Cart.java](../backend/src/main/java/com/strideshop/cart/domain/model/Cart.java)

```java
public void addItem(UUID skuId, int quantity, Instant now) {
    if (quantity < 1) throw new IllegalArgumentException(…);
    put(new CartLine(skuId, Math.addExact(quantityOf(skuId), quantity)), now);
}
```

Đã có 2 đôi, thêm 2 đôi nữa thì thành **một dòng 4 đôi**. Constructor của `CartLine` tự kiểm giới hạn 5, nên **không có cách nào tạo ra dòng giỏ 6 đôi**, dù gọi từ đâu.

Server trả về cookie `cart_id`, loại `HttpOnly` (JavaScript không đọc được), sống 30 ngày. Từ giờ trình duyệt tự gửi kèm; đó là cách server nhận ra giỏ của An.

### Vì sao thêm vào giỏ mà không giữ hàng?

Nếu giữ từ giỏ, ai đó bỏ 5 đôi vào rồi đi ngủ là chặn người khác mua. Chỉ **đặt đơn** mới giữ.

Cái giá phải trả: hôm sau mở lại giỏ, hàng có thể đã vơi. Nên giỏ báo trước từng dòng. 📄 [StockItem.java](../backend/src/main/java/com/strideshop/inventory/domain/model/StockItem.java), method `coverage`:

```java
int a = available();                                                  // on_hand - reserved
if (a == 0) return StockCoverage.OUT;
return a < quantity ? StockCoverage.SHORT : StockCoverage.IN_STOCK;
```

Có dòng `SHORT` hoặc `OUT` thì web khóa nút thanh toán. Kho chỉ trả lời "đủ / thiếu / hết", **không nói còn mấy đôi**: nói ra thì bot của đối thủ đọc được chính xác tồn kho.

### Sửa và xóa dòng

`PATCH /cart/items/{skuId}` là **đặt thành**, `POST` là **cộng thêm**. Gửi `PATCH quantity=2` hai lần vẫn là 2; gửi `POST quantity=2` hai lần là 4.

**An sửa giỏ ở hai tab cùng lúc thì sao?** Bảng `cart.cart` có cột `version`. Hibernate lưu bằng `UPDATE … WHERE id = ? AND version = 7`. Tab trước đã đưa version lên 8, nên tab sau trúng 0 dòng và nhận 409. Không có cột này thì tab sau âm thầm xóa mất thay đổi của tab trước.

### Học từ đoạn code này

- **Optimistic update** (trình duyệt): đoán trước cho nhanh, sai thì sửa lại. Chỉ dùng khi đoán sai không gây hại. Trang giỏ đổi số lượng thì *không* làm vậy, vì kéo theo tiền.
- **Optimistic lock** (database): không khóa trước, chỉ kiểm cột `version` lúc ghi. Hợp với chuyện ít khi đụng nhau. Hai khái niệm khác nhau, chỉ giống tên.
- **Kiểm trong constructor**: object đã tạo ra được thì luôn hợp lệ.
- `Math.addExact` ném lỗi khi tràn số, thay vì âm thầm ra số âm.

> **Sau chương 3:** `cart_line` có (size 42, **2**). Kho **không đổi**: `10 | 0`

---

## Chương 4. Tính tiền

### Chuyện gì xảy ra

An vào `/checkout`, thấy tóm tắt: 2 × 1.200.000 = 2.400.000 ₫, phí giao 0 ₫. Request: `POST /api/v1/checkout/quote` với `{"shippingMethod": "STANDARD"}`. **Trong body không có giá.**

### Code

📄 [QuoteCheckoutService.java](../backend/src/main/java/com/strideshop/ordering/application/service/QuoteCheckoutService.java)

```java
CartContentsView cart = cartQuery.contents(command.cartId());        // ① hỏi module cart
if (cart.items().isEmpty()) throw new CartEmptyException();
Map<UUID, SkuSummaryView> skus = skuSummaries.findPublished(…);      // ② hỏi module catalog
if (!unavailable.isEmpty()) throw new CartItemUnavailableException(unavailable);
PriceQuoteView price = pricing.quote(new QuotePriceCommand(…));      // ③ hỏi module pricing
```

① Giỏ có gì. ② Giá **lúc này** là bao nhiêu, món nào đã ngừng bán. ③ Cộng lại và tính phí giao. `ordering` là người điều phối: hỏi ba module qua use case của họ, không đụng bảng của họ.

📄 [PriceCalculator.java](../backend/src/main/java/com/strideshop/pricing/domain/service/PriceCalculator.java)

```java
List.of(new SubtotalRule(), new PromoCodeRule(), new ShippingRule(shipping))
//      2.400.000           − 0 (chưa có mã)     2.400.000 ≥ 2.000.000 → miễn phí

for (PricingRule rule : rules) rule.apply(context, breakdown);
```

Thứ tự quan trọng: phí giao (30.000 ₫, miễn từ 2.000.000 ₫) xét trên số tiền **sau giảm giá**, nên đứng cuối.

### Vì sao server tự tính?

Ai cũng sửa được request bằng công cụ của trình duyệt. Nhận giá từ trình duyệt là cho khách tự đặt giá. Số An thấy ở đây chỉ để **xem**; lúc đặt đơn server tính lại từ đầu.

### Học từ đoạn code này

- **Không tin client** về giá, quyền, trạng thái. Client chỉ được nói *muốn gì*.
- **Chuỗi luật** (`List<PricingRule>`): thêm luật mới là thêm một class và một phần tử, không sửa một hàm `if` dài.
- **Tiền là số nguyên** theo đơn vị nhỏ nhất (`Money`). Dùng `double` thì `0.1 + 0.2` không bằng `0.3`.

---

## Chương 5. An đặt đơn COD

**Đây là chương quan trọng nhất.** Ba câu hỏi phải trả lời được: An bấm hai lần thì sao, hai người mua cùng đôi cuối thì sao, lỗi giữa chừng thì sao.

### Chuyện gì xảy ra

An nhập địa chỉ, chọn "Trả khi nhận hàng", bấm "Đặt hàng". Request: `POST /api/v1/checkout/orders`, header `Idempotency-Key`, body có email, địa chỉ, `paymentMethod: COD`, `expectedTotal: 2.400.000` và `expectedCartVersion` (phiên bản giỏ của tóm tắt An đang nhìn).

```
IdempotencyFilter                  chặn bấm hai lần
 └► CheckoutController
     └► PlaceOrderService          ══ TRANSACTION BẮT ĐẦU ══
             1. tính lại tiền; so giỏ và tổng với thứ An đã thấy
             2. khóa dòng kho
             3. chép lại tên, giá
             4. tạo đơn
             5. giữ hàng           kho 10 | 2
             6. lưu đơn
             7. bỏ 2 đôi khỏi giỏ  giỏ 2 → 0
             8. bán thật           kho  8 | 0
             9. ghi giấy nhớ cho việc phụ (chương 6)
            10. cất câu trả lời cho Idempotency-Key
                                   ══ COMMIT ══
```

### Câu hỏi 1: An bấm hai lần thì sao?

An bấm, server tạo đơn xong, nhưng mạng rớt trước khi câu trả lời về tới. An thấy lỗi, bấm lại. Không có gì chặn thì thành hai đơn.

**Ý tưởng:** mỗi *lượt đặt* có một mã. Server nhớ mã nào đã xử lý và đã trả lời gì.

**Trình duyệt sinh mã.** 📄 [idempotency-key.ts](../frontend/src/features/ordering/lib/idempotency-key.ts)

```ts
const print = fingerprint(`${cartRevision}\n${body}`);             // ①
if (current?.fingerprint === print) return current.key;            // ② vẫn lượt cũ → mã cũ
const attempt = { key: crypto.randomUUID(), fingerprint: print };  // ③ lượt mới → mã mới
```

"Cùng một lượt" nghĩa là cùng nội dung form **và** cùng giỏ. Bấm lại sau khi mất mạng thì gửi mã cũ; sửa địa chỉ hay sửa giỏ thì thành mã mới.

**Server giành mã.** Một filter đứng trước controller. 📄 [IdempotencyStore.java](../backend/src/main/java/com/strideshop/common/web/idempotency/IdempotencyStore.java), method `claim`:

```sql
INSERT INTO common.idempotency_key (idempotency_key, endpoint, request_hash, status, created_at)
VALUES (?, ?, ?, 'IN_PROGRESS', ?) ON CONFLICT DO NOTHING
```

Thêm được 1 dòng: mình là người đầu, xử lý tiếp. Thêm được 0 dòng: đã có người dùng mã này. Hai request tới cùng lúc thì khóa chính của bảng vẫn chỉ cho một bên thắng.

| Người đến sau | Nhận được |
|---|---|
| Cùng mã, lần đầu **đã xong** | **Đúng câu trả lời cũ**, cùng mã đơn |
| Cùng mã, lần đầu **chưa xong** | 409 `REQUEST_IN_PROGRESS` |
| Cùng mã, nội dung **khác** | 422 `IDEMPOTENCY_KEY_REUSED` |

**Vì sao không `SELECT` xem có chưa rồi mới `INSERT`?** Hai request cùng `SELECT`, cùng thấy "chưa có", rồi cùng xử lý. Lỗi này tên là **check-then-act**. Cách chữa: để database quyết bằng **một câu** duy nhất.

**Vì sao cất câu trả lời (bước 9) chung transaction với đơn?** Nếu cất sau commit, app chết đúng giữa hai việc thì đơn có rồi mà mã kẹt ở `IN_PROGRESS`. An gửi lại chỉ nhận 409, không biết mã đơn của mình.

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

- ② Hai điều kiện cho hai bài toán: giỏ vừa đổi ở tab khác (kể cả đổi size cùng giá), hoặc giá vừa đổi trong lúc An gõ địa chỉ. Giỏ không lưu giá, nên giá đổi không làm đổi phiên bản giỏ: cần cả hai. Dừng ở đây và hỏi lại An (chương 13). Chưa ghi gì nên không phải dọn gì.
- ③ Khóa dòng kho **trước** khi lấy mã đơn. Ai cũng theo thứ tự "kho trước, mã đơn sau" thì không có chuyện hai đơn chờ nhau vòng tròn.
- ④ `OrderLine` chép **tên, màu, size, ảnh, đơn giá** vào đơn, không chỉ lưu `skuId`. Tháng sau giá lên 1.500.000 thì đơn của An vẫn phải hiện 1.200.000.

📄 [Order.java](../backend/src/main/java/com/strideshop/ordering/domain/model/Order.java), method `place`

```java
if (!linesTotal.equals(charges.subtotal())) throw new OrderTotalMismatchException(…);  // ①
Order order = Order.builder()….status(OrderStatus.PENDING_PAYMENT).build();            // ②
order.registerEvent(OrderPlacedEvent.of(…));                                           // ③
if (paymentMethod == PaymentMethod.COD)
    order.transitionTo(OrderStatus.CONFIRMED_COD, now, "cash on delivery", customerId);// ④
```

- ① Đơn tự kiểm: tổng các dòng phải bằng tiền hàng. Sai là lỗi lập trình, thà không có đơn.
- ② Đơn nào cũng bắt đầu ở "chờ trả tiền", ④ COD chuyển tiếp ngay sang "đã xác nhận".
- ③ Ghi vào sổ của đơn: "đã có chuyện đặt đơn". **Chưa ai biết**; đây mới là một danh sách trong bộ nhớ. Chương 6 sẽ dùng tới.

`transitionTo` là cửa duy nhất để đổi trạng thái. Nó hỏi bảng chuyển trạng thái (chương 8) trước khi đổi, nên đơn đã hủy không thể thành "đã giao", dù code bên ngoài viết sai.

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

③ `tryReserve` chạy câu SQL này (📄 [StockReservationJdbcAdapter.java](../backend/src/main/java/com/strideshop/inventory/infrastructure/adapter/StockReservationJdbcAdapter.java)):

```sql
UPDATE inventory.stock_item
SET reserved = reserved + :qty, version = version + 1
WHERE sku_id = :skuId AND on_hand - reserved >= :qty
```

**Kiểm và giữ nằm trong một câu.** Trúng 1 dòng là giữ được, 0 dòng là thiếu. Giả sử kho chỉ còn `1 | 0`, An và một khách khác bấm cùng lúc:

| Thời điểm | An | Khách kia |
|---|---|---|
| 1 | `UPDATE`: 1 − 0 ≥ 1 ✔, khóa dòng, kho `1\|1` | |
| 2 | | `UPDATE` cùng dòng: **đứng chờ** An |
| 3 | commit, nhả khóa | |
| 4 | | chạy tiếp, **kiểm lại**: 1 − 1 ≥ 1 ✘ → 0 dòng → hết hàng |

Nếu viết kiểu quen tay:

```java
int left = stock.available();        // cả hai cùng đọc được 1
if (left >= 1) stock.reserve(1);     // cả hai cùng thấy đủ, cùng bán
```

thì shop bán 2 đôi trong khi chỉ có 1.

Các chi tiết còn lại:

- ② `Reservation` **sắp SKU theo một thứ tự cố định**. Khách X mua {A, B}, khách Y mua {B, A}. Không sắp thì X giữ A chờ B, Y giữ B chờ A, chờ nhau mãi. Lỗi này tên là **deadlock**. Ai cũng khóa A trước thì chỉ phải xếp hàng.
- ④ Thiếu một dòng vẫn thử hết, để báo **mọi** dòng thiếu một lượt.

### Câu hỏi 3: lỗi giữa chừng thì sao?

```java
    reserveStock.reserve(…);                                      // 5
    Order saved = orders.save(order);                             // 6
    if (cashOnDelivery) commitReservation.commit(saved.getId());  // 7
    else openPayment.open(…);                                     //    thẻ: chương 12
    events.publishAll(order.pullDomainEvents());                  // 8
    receipts.keep(placed);                                        // 9
    return placed;
}
```

Tất cả nằm trong **một** `@Transactional`. Giữ được size 42 nhưng thiếu món khác thì `StockShortageException` bay ra, PostgreSQL hủy luôn phần đã giữ. Vì vậy trong code **không có** đoạn "trả lại hàng nếu lỗi".

Mỗi lần giữ, bán, nhả đều thêm một dòng ở `inventory.inventory_movement`. Sau này có ai hỏi "vì sao kho còn 8", sổ này trả lời được.

### Học từ đoạn code này

- **Điều kiện nằm trong câu ghi** (`UPDATE … WHERE còn đủ`) thay cho "đọc, so, rồi ghi". Dùng được cho vé, ghế ngồi, số dư ví, lượt dùng mã giảm giá.
- **Idempotency key**: mọi thao tác "cộng thêm" hoặc "tạo mới" gọi qua mạng đều nên có.
- **Khóa theo thứ tự cố định** để tránh deadlock.
- `@Transactional` của Spring chỉ có tác dụng khi gọi **từ bean khác vào**. Trước REV-07, đặt đơn phải hỏi Stripe về đơn cũ của giỏ (gọi mạng, không được trong transaction) nên tách thành hai class. Bỏ được việc đó thì gộp lại: lớp chỉ để chuyển tiếp là thừa.
- **Việc khách nhìn thấy ngay thì làm cùng transaction**: hàng rời giỏ ở bước 7, không đợi sau commit.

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
> | `cart.cart_line` | 2 đôi | **vẫn 2 đôi**, chờ chương 6 |

---

## Chương 6. Việc chạy sau khi đặt

### Chuyện gì xảy ra

An đã thấy "Đặt hàng thành công". Hai đôi giày **đã rời giỏ**, ngay trong transaction đặt đơn (chương 5, [ADR-0016](adr/0016-cart-leaves-at-order.md)). Còn hai việc phụ: **gửi xác nhận** và **cộng số đã bán** (để sắp "Bán chạy").

### Vì sao hai việc này không làm luôn trong transaction của đơn?

Câu hỏi để phân loại: *ngay sau khi bấm, An có nhìn thấy kết quả của việc này không?*

- Giỏ: có. An nhìn mini-cart ngay sau đó, nên giỏ phải đúng khi response về. Vì thế bỏ hàng khỏi giỏ nằm **trong** transaction, như giữ hàng.
- Email, số đã bán: không. Không ai đứng chờ, và mail server chậm hay lỗi thì không được làm hỏng đơn đã đặt. Vì thế chúng chạy **sau** commit.

(Trước REV-07, dọn giỏ cũng chạy sau commit. Hệ quả: web phải đoán lúc nào dọn xong, và mini-cart hiện số cũ một nhịp sau khi đặt.)

Vậy cứ chạy `@Async` sau commit? Dự án từng làm thế. App tắt đúng lúc đó là việc **mất**, không ai biết. Nên việc phải được **ghi xuống** trước đã.

### Toàn bộ đường đi

```
① Lưu đơn + ghi giấy nhớ (cùng transaction) ──► An thấy "thành công"
   │
② OutboxRelay đọc giấy, gửi lên RabbitMQ, chờ "đã giữ", rồi đánh dấu
   │
③ RabbitMQ chép tin vào queue của từng bên nhận
   ├► events.order-confirmation
   └► events.sales-count
   │
④ EventReceiver lấy tin; EventDelivery xem sổ "đã làm chưa", rồi làm
   │
⑤ Lỗi thì chờ 5 giây, 30 giây, 5 phút, 30 phút; hỏng lần 5 thì vào queue .failed
```

Giống gửi thư: giấy nhớ là thư để sẵn trong hồ sơ đơn, RabbitMQ là bưu điện, mỗi bên nhận một hòm thư.

### Code ①: để lại giấy nhớ

Dòng `events.publishAll(…)` ở chương 5 **chưa làm** việc phụ nào. Nó thêm một dòng vào `common.outbox_event`. 📄 [OutboxWriter.java](../backend/src/main/java/com/strideshop/common/messaging/outbox/OutboxWriter.java)

```java
@Transactional(propagation = Propagation.MANDATORY)      // phải nằm trong transaction của đơn
public void append(DomainEvent event) {
    if (!subscriptions.wants(event)) return;             // không ai cần thì khỏi ghi
    store.append(event.eventId(), event.eventType(), json.writeValueAsString(event), …);
    spring.publishEvent(new Appended());                 // báo "có thư mới", chỉ tới nơi sau commit
}
```

Đơn và giấy nhớ **cùng có hoặc cùng không**. Mẫu này tên là **transactional outbox**.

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

Nó chạy ngay sau commit trên thread khác (`@Async`), và có thêm một job quét mỗi giây để nhặt giấy còn sót sau khi app chết.

**Vì sao gửi trước, đánh dấu sau?** Hãy nghĩ app chết đúng giữa hai dòng:

| Thứ tự | Chết ở giữa thì |
|---|---|
| Đánh dấu trước, gửi sau | Ghi là "xong" mà chưa gửi: **mất việc** |
| Gửi trước, đánh dấu sau | Lần sau gửi lại: **có thể trùng** |

Không có thứ tự nào cho "đúng một lần". Trùng thì chữa được ở bước ④, mất thì không. Cách này gọi là **ít nhất một lần** (at-least-once).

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

Mỗi bên nhận có queue và luồng riêng, nên bên này lỗi hay chậm không làm bên kia phải chờ. Bên nhận còn lại: 📄 [OrderConfirmationConsumer](../backend/src/main/java/com/strideshop/ordering/infrastructure/event/OrderConfirmationConsumer.java) (hiện ghi log, email thật làm ở NOTI-01).

Bỏ một bên nhận thì phải xóa queue của nó trên RabbitMQ: queue là bền, code không khai báo nữa thì nó vẫn nhận tin không ai đọc. 📄 [RetiredQueues.java](../backend/src/main/java/com/strideshop/common/messaging/outbox/RetiredQueues.java) làm việc đó mỗi lần nối broker (REV-07 bỏ `cart-cleanup`).

### Code ④: không làm hai lần

📄 [EventDelivery.java](../backend/src/main/java/com/strideshop/common/messaging/outbox/EventDelivery.java)

```java
@Transactional(propagation = Propagation.REQUIRES_NEW)
public void deliver(Subscription to, DomainEvent event) {
    if (store.markProcessed(to.consumer(), event.eventId(), now)) {  // INSERT … ON CONFLICT DO NOTHING
        to.handler().accept(event);
    }
}
```

| Tin tới lần | Ghi sổ `(sales-count, sự kiện của An)` | Số đã bán |
|---|---|---|
| 1 | Thêm được dòng | +2 |
| 2 | Đã có, trả về `false` | Không đổi |

Dòng sổ và việc chung transaction: việc lỗi thì dòng sổ cũng bị hủy, lần sau vẫn làm lại được. Cuốn sổ chỉ bảo vệ thay đổi **trong database**; email đã gửi thì không rút lại được, nên hiếm khi khách nhận hai thư giống nhau.

### Code ⑤: khi một việc cứ lỗi

📄 [EventReceiver.java](../backend/src/main/java/com/strideshop/common/messaging/outbox/EventReceiver.java)

```java
if (failures <= delays.size()) {                                     // lần 1 đến 4
    broker.retryLater(consumer, message, failures, delays.get(failures - 1));
    return;
}
broker.giveUp(consumer, message, error.getClass().getSimpleName());  // lần 5
```

Tin nằm ở queue chờ, hết giờ RabbitMQ tự đưa về queue cũ. Hỏng lần 5 thì tin nằm ở `events.sales-count.failed`, log có `ERROR event.delivery.gave-up`. Sửa xong nguyên nhân, người vận hành chuyển tin về bằng một lệnh ([runbook](runbooks/staging.md#sự-kiện-giao-không-được)). Hai việc kia không chạy lại.

### Hỏng ở đâu thì sao

| Sự cố | Chuyện xảy ra với đơn của An |
|---|---|
| RabbitMQ tắt | Vẫn đặt được. Giấy nhớ chờ trong bảng, RabbitMQ lên thì gửi |
| App chết ngay sau khi lưu đơn | Bật lại, job thấy giấy chưa đánh dấu, gửi |
| App chết sau khi gửi, chưa đánh dấu | Gửi lần hai, cuốn sổ chặn |
| App chết khi đang dọn giỏ | Transaction bị hủy, RabbitMQ giao lại |
| Dọn giỏ lỗi mãi | Vào queue `.failed`, hai việc kia vẫn xong |

### Học từ đoạn code này

- **Transactional outbox**: cách chuẩn để "ghi database **và** báo cho hệ thống khác" mà không mất tin.
- **Ít nhất một lần + bên nhận bỏ qua lần lặp** = kết quả như đúng một lần. Gần như mọi hệ thống message đều dựa trên cặp này.
- **Publisher confirm**: `send()` trả về chỉ nghĩa là tin đã vào bộ đệm mạng. Phải chờ broker xác nhận.
- Lý do thiết kế: [ADR-0014](adr/0014-transactional-outbox.md), [ADR-0015](adr/0015-rabbitmq-after-outbox.md).

> **Sau chương 6:** giỏ **trống**, `sold_count` +2, `processed_event` có 3 dòng. Kho vẫn `8 | 0`

---

## Chương 7. An xem lại đơn

### Chuyện gì xảy ra

An mở lại trang xác nhận. Vấn đề: mã đơn `SS-2026-000123` **đoán được**. Chỉ cần mã là xem được thì ai cũng đọc được địa chỉ nhà của An.

### Code

Lúc đặt, đơn của khách vãng lai được cấp một chìa khóa:

```java
String token = SecretTokens.newToken();              // ngẫu nhiên → cookie order_access
order.grantGuestAccess(SecretTokens.hash(token));    // database chỉ lưu bản băm
```

Lúc xem, 📄 [OrderAccess.java](../backend/src/main/java/com/strideshop/ordering/application/service/OrderAccess.java):

```java
return parse(orderNumber)
        .flatMap(orders::findByNumber)
        .filter(order -> mayOpen(order, viewer))     // chủ đơn, hoặc đúng chìa khóa trong 1 giờ
        .orElseThrow(() -> new OrderNotFoundException(orderNumber));
```

- Không có đơn, sai chìa khóa, quá giờ: **cùng một câu 404**. Trả 403 là thừa nhận "đơn này có thật".
- Đơn đặt **khi đã đăng nhập** thì không cấp cookie: cookie sống 1 giờ kể cả sau khi đăng xuất, người sau trên máy chung sẽ mở được. Lúc đó quyền xét theo tài khoản.

Khách có tài khoản xem danh sách ở `GET /api/v1/orders`, mới nhất trước. Đơn đặt từ trước khi có tài khoản không tự nhập vào: email trên đơn là gõ tay, chưa ai xác nhận đó là email của mình.

### Học từ đoạn code này

- **Lưu bản băm của mọi chìa khóa** (token, refresh token, link đặt lại mật khẩu). Lộ database thì kẻ xấu vẫn không dùng được.
- **So chìa khóa bằng `MessageDigest.isEqual`**, không bằng `equals`. `equals` dừng ở ký tự sai đầu tiên, nên đo thời gian là đoán dần được.
- **404 thay 403** khi chính sự tồn tại cũng là thông tin cần giấu.

---

## Chương 8. Bình giao hàng

### Chuyện gì xảy ra

Bình vào `/admin/orders`, thấy đơn của An, lần lượt bấm: chuẩn bị hàng, giao cho bên vận chuyển (nhập mã vận đơn), xác nhận đã giao. Mỗi lần là một request `POST /api/v1/admin/orders/SS-2026-000123/transitions`:

```json
{ "to": "PROCESSING" }
{ "to": "SHIPPED", "trackingNo": "GHN123456" }
{ "to": "DELIVERED" }
```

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

Mọi đường đi hợp lệ nằm trong **một** bảng. Nhảy cóc, ví dụ `PAID → DELIVERED`, là 409. Và đây là cửa duy nhất đọc bảng đó, trong `Order`:

```java
private void transitionTo(OrderStatus target, Instant now, String note, UUID by) {
    if (!status.canTransitionTo(target)) throw new InvalidOrderTransitionException(status, target);
    history.add(new StatusChange(status, target, now, note, by));   // ai, lúc nào, vì sao
    status = target;
}
```

### Vì sao…

- **Tên người làm lấy từ access token, không lấy từ body.** Lấy từ body thì ai cũng ghi được tên người khác vào lịch sử.
- **Giao hàng không đụng kho.** Hàng đã trừ từ lúc đặt (COD) hoặc lúc tiền về (thẻ).
- **Hủy phải gửi kèm `from`**, trạng thái Bình đang thấy trên màn hình. Màn hình của Bình đã cũ, còn Cường đã gửi hàng đi từ trước: không có `from` thì kho cộng lại đôi giày đang nằm trên xe.

### Nhân viên hủy đơn

| Đơn đang ở | Nhân viên hủy được? |
|---|---|
| `CONFIRMED_COD`, `PAID`, `PROCESSING` | Được. Hàng về kho; đã trả thẻ thì hoàn tiền (chương 14) |
| `SHIPPED` | Được, khi hàng **đã về tới kho** (khách từ chối nhận) |
| `PENDING_PAYMENT` | Không: tiền có thể đang về |

### Học từ đoạn code này

- **State machine**: gom mọi chuyển trạng thái vào một bảng thay vì rải `if (status == …)` khắp nơi. Nhìn bảng là biết đơn sống thế nào.
- **`EnumSet`** gọn và nhanh hơn `HashSet` cho tập các giá trị enum.
- **Lịch sử không sửa được**: chỉ thêm dòng. Có tranh cãi thì xem lại được ai làm gì.

> **Hết tuần 1:** đơn `DELIVERED`, An có giày. Kho `8 | 0`

---

# Tuần 2: An thành khách quen

## Chương 9. An tạo tài khoản

### Chuyện gì xảy ra

An thích đôi giày, quay lại bằng điện thoại và tạo tài khoản. Sau khi đăng nhập, An giữ hai thứ:

| Tên dễ nhớ | Tên thật | Dùng để | Sống | Nằm ở đâu |
|---|---|---|---|---|
| **Vòng tay** | access token | Gọi API | 15 phút | Bộ nhớ của trang web |
| **Phiếu đổi** | refresh token | Đổi lấy vòng tay mới, **dùng một lần** | 7 ngày | Cookie JavaScript không đọc được |

### Code: đăng ký

📄 [RegisterAccountService.java](../backend/src/main/java/com/strideshop/identity/application/service/RegisterAccountService.java)

```java
// KHÔNG có @Transactional
if (commonPasswords.contains(command.password())) throw new PasswordTooCommonException(); // ①
if (accounts.existsByEmail(command.email()))      throw new EmailTakenException();        // ②
String hash = passwordHasher.hash(command.password());                                     // ③
Account saved = accounts.save(Account.registerCustomer(command.email(), hash));           // ④
```

- ① Chặn mật khẩu nằm trong danh sách phổ biến. Không bắt chữ hoa hay ký tự đặc biệt: luật đó chỉ đẩy người ta tới "Matkhau1!".
- ② Chỉ để **khỏi băm vô ích**. Hai người đăng ký cùng email cùng lúc đều thấy "chưa có".
- ③ BCrypt **cố ý chậm**, khoảng 250 ms, để kẻ trộm database khó dò mật khẩu. Vì chậm nên không được nằm trong transaction: giữ kết nối database suốt lúc đó thì vài chục người đăng ký là cạn kết nối.
- ④ Ràng buộc `uk_account_email` mới là chỗ chống trùng thật.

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

- ① Email không có tài khoản **vẫn kiểm mật khẩu một lần** với bản băm giả. Bỏ qua thì trả lời nhanh hơn hẳn, chỉ cần bấm giờ là biết email nào là khách của shop.
- ② Mở một **phiên** và phiếu đầu tiên. Database chỉ giữ bản băm của phiếu.
- ③ Vòng tay ghi "id của An, CUSTOMER, hết hạn 8:15" rồi được **ký** bằng khóa riêng. Mỗi lần gọi API, server kiểm chữ ký, **không hỏi database**. Sửa `CUSTOMER` thành `ADMIN` thì chữ ký không còn khớp.

### Code: đổi phiếu khi vòng tay hết hạn

15 phút sau, API trả 401. Trình duyệt tự gọi `POST /auth/refresh`. Toàn bộ luật nằm ở 📄 [Session.java](../backend/src/main/java/com/strideshop/identity/domain/model/Session.java), method `use`:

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

- ② Phiếu chưa dùng: An nhận **cả vòng tay mới lẫn phiếu mới**.
- ③ An mở hai tab, cả hai cùng gửi một phiếu. Tab chậm nhận 409 "thử lại".
- ④ Phiếu đã dùng từ lâu mà quay lại: **có hai người cùng giữ nó**. Không biết ai là An thật, nên hủy cả phiên, bắt đăng nhập lại.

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

- ① Không khóa thì hai tab cùng thấy "chưa dùng" và cùng được cấp phiếu.
- ③ Ném lỗi ở đây là rollback **cả việc hủy phiên** ở ②, kẻ trộm lại dùng tiếp được. Nên method trả kết quả, commit xong rồi service bên ngoài mới trả 401.

### Trình duyệt lo phần còn lại

📄 [session.ts](../frontend/src/shared/lib/session.ts), hàm `renewToken`

```ts
if (accessToken !== null && accessToken !== rejected) return accessToken;  // request khác vừa đổi xong
if (!hasSessionCookie()) return becomeGuest();
renewing ??= exclusively(exchange).finally(() => { renewing = null; });    // một lần đổi cho mọi request
return renewing;
```

Năm request cùng nhận 401 thì chỉ **một** lần đổi, bốn cái kia chờ chung. `exclusively` dùng `navigator.locks` để các tab cũng xếp hàng với nhau.

### Ai gọi được gì

📄 [SecurityConfig.java](../backend/src/main/java/com/strideshop/identity/infrastructure/security/SecurityConfig.java)

| API | Vãng lai | CUSTOMER | STAFF | ADMIN |
|---|---|---|---|---|
| Xem hàng, giỏ, đặt đơn | ✅ | ✅ | ✅ | ✅ |
| `/me/**`, `/orders/**`, `/cart/merge` | 401 | ✅ | ✅ | ✅ |
| `/admin/orders/**` | 401 | 403 | ✅ | ✅ |
| `/admin/**` còn lại | 401 | 403 | 403 | ✅ |

**401** là "bạn là ai?", **403** là "biết bạn rồi, nhưng không được phép". URL không khai báo thì phải đăng nhập: quên khai báo là bị chặn, không phải bị hở.

### Học từ đoạn code này

- **Access token ngắn + refresh token dùng một lần**: nhanh vì không hỏi database mỗi request, mà vẫn phát hiện được kẻ trộm. Cái giá: đăng xuất rồi thì vòng tay cũ còn sống tối đa 15 phút.
- **Ném lỗi là rollback.** Muốn giữ lại thay đổi thì phải trả kết quả.
- **Kiểm trong code để báo lỗi đẹp, ràng buộc trong database để chắc chắn.** Luôn cần cả hai.

---

## Chương 10. Giỏ đi theo An

### Chuyện gì xảy ra

Trên điện thoại (đã đăng nhập), An bỏ **1 đôi** vào giỏ. Tối về mở laptop, chưa đăng nhập, An bỏ thêm **1 đôi** cùng size. Giờ An đăng nhập trên laptop. Phải thấy **2 đôi**.

Cộng 1 + 1 thì dễ. Khó là: mạng chậm khiến trình duyệt gửi lại, hoặc An đăng nhập ở hai tab cùng lúc, vẫn phải ra 2, **không phải 3**.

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
    return view(carts.save(mine), capped);
}
```

④ là chìa khóa. Giỏ vãng lai giống **phiếu dùng một lần**: cộng xong là xé. Gửi lại lần nữa thì rơi vào ①, không còn gì để cộng.

**Hai tab cùng gộp một lúc:** cả hai đọc khi phiếu chưa xé, cả hai định cộng. Tab B tới lượt xóa thì giỏ vãng lai không còn, nên lỗi và **hủy hết**, kể cả phép cộng. 📄 [MergeCartService.java](../backend/src/main/java/com/strideshop/cart/application/service/MergeCartService.java) thử lại từ đầu:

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

Lần thử thứ hai không thấy giỏ vãng lai, nên không cộng. Kết quả vẫn là 2.

### Vì sao…

- **Vòng thử lại nằm ngoài transaction.** Nằm trong thì lần thử sau vẫn ở transaction đã hỏng.
- **Giỏ đã có chủ thì cookie không mở được nữa** (📄 [CartFinder.java](../backend/src/main/java/com/strideshop/cart/application/service/CartFinder.java)). Nếu không, An đăng xuất ở máy chung, người ngồi sau gửi lại cookie cũ là thấy giỏ của An.

### Học từ đoạn code này

- **Cộng và xóa nguồn trong cùng transaction** biến phép cộng thành thao tác gọi lại an toàn, không cần thêm mã nào.
- **Thử lại chỉ an toàn khi lần thất bại không để lại gì.** Transaction bảo đảm điều đó.

---

## Chương 11. Sổ địa chỉ

### Chuyện gì xảy ra

An lưu địa chỉ nhà để khỏi gõ lại. Sổ chứa tối đa **10** địa chỉ, luôn có **đúng một** cái mặc định nếu sổ không rỗng.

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

"Tối đa 10" là luật trên **cả sổ**, nên phải có một object đại diện cho cả sổ. Để từng `Address` đứng riêng thì không ai đứng ra đếm. Object như `AddressBook` gọi là **aggregate**.

Mặc định là **một cột trên sổ**, không phải cờ `is_default` trên từng địa chỉ. Một cột thì không thể có hai mặc định.

### Code: hai tab cùng thêm địa chỉ thứ 10

📄 [AddressBookPersistenceAdapter.java](../backend/src/main/java/com/strideshop/customer/infrastructure/adapter/AddressBookPersistenceAdapter.java)

```java
public AddressBook lockOrOpen(UUID accountId, Instant now) {
    books.insertIfAbsent(accountId, now);    // ① chưa có sổ thì tạo; ON CONFLICT DO NOTHING
    books.lockRow(accountId);                // ② SELECT … FOR UPDATE
    return books.findById(accountId).map(this::toDomain).orElseThrow();   // ③ đọc SAU khi khóa
}
```

Không khóa thì cả hai tab đọc "có 9", cùng thêm, sổ có 11. Khóa dòng sổ thì tab sau chờ, đọc thấy "có 10", nhận 409. Hai tài khoản khác nhau khóa hai dòng khác nhau, không chờ nhau.

Lúc đặt hàng, địa chỉ được **chép** vào đơn. An sửa sổ sau đó, đơn cũ không đổi. Cùng ý với chép giá ở chương 5.

### Học từ đoạn code này

Giờ bạn đã gặp đủ **ba cách** chống hai người ghi cùng lúc:

| Cách | Ở đâu | Hợp khi |
|---|---|---|
| Điều kiện trong câu ghi | Giữ hàng (chương 5) | Luật gói được trong một câu SQL |
| Cột `version` | Sửa giỏ (chương 3), đơn (chương 14) | Ít khi đụng nhau; đụng thì báo lại người dùng |
| Khóa trước bằng `FOR UPDATE` | Sổ địa chỉ, phiếu đổi (chương 9) | Phải đọc, tính trong Java, rồi mới ghi |

---

## Chương 12. An trả bằng thẻ

### Chuyện gì xảy ra

An đặt tiếp 2 đôi trong giỏ, lần này trả thẻ. Tổng 2.400.000 ₫. Cùng request, cùng `PlaceOrderService` như chương 5, chỉ khác vài chỗ:

| | COD (chương 5) | Thẻ |
|---|---|---|
| Trạng thái đơn | `CONFIRMED_COD` | `PENDING_PAYMENT` |
| Kho | Bán luôn, `8\|0` | **Chỉ giữ 15 phút**, `8\|2` |
| Giỏ | Dọn ngay | Giữ nguyên tới khi trả xong |

Lúc đặt đơn **chưa hề gọi Stripe**. Stripe sập thì An vẫn đặt được.

```
An bấm đặt ─► đơn SS-2026-000140, kho 8|2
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

**PaymentIntent** là "một lần định thu tiền" bên Stripe. `clientSecret` là chìa khóa để trình duyệt gửi số thẻ thẳng cho Stripe. Server của mình **không bao giờ thấy số thẻ**.

### Code ①: mở ô nhập thẻ

📄 [StartPaymentAttemptService.java](../backend/src/main/java/com/strideshop/payment/application/service/StartPaymentAttemptService.java)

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

- ② Stripe cũng có idempotency key. Hai tab cùng mở thì gửi cùng mã, Stripe trả **cùng một** PaymentIntent.
- ④ Trong lúc chờ Stripe, đơn có thể vừa hết hạn. Khi đó hủy ngay PaymentIntent vừa tạo, để An không trả tiền cho một đơn đã chết.

**Vì sao không mở transaction khi gọi Stripe?** Transaction giữ kết nối và khóa dòng. Stripe chậm 2 giây là mọi người đang cần dòng đó đứng chờ 2 giây. Đây là luật xuyên suốt dự án.

### Code ③: Stripe báo đã thu tiền

Stripe gọi `POST /api/v1/webhooks/stripe`. Địa chỉ này công khai, nên việc đầu tiên là kiểm chữ ký. 📄 [StripeWebhookVerifier.java](../backend/src/main/java/com/strideshop/payment/infrastructure/restapi/StripeWebhookVerifier.java)

```java
event = Webhook.constructEvent(payload, signatureHeader, secret, toleranceSeconds);  // sai → 400
```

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
    events.publishAll(payment.pullDomainEvents());                         // ③ PaymentSucceededEvent
    return confirmation;
}
```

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

### Hai cách nghe sự kiện, chỗ dễ lẫn nhất

| | `PaymentEventsListener` | `SalesCountConsumer` (chương 6) |
|---|---|---|
| Kiểu | `@EventListener` | `EventConsumer`, qua outbox và RabbitMQ |
| Chạy khi | **Ngay**, trong cùng transaction | Sau commit, thread khác |
| Nếu nó lỗi | **Hủy hết**, thanh toán cũng rollback | Đơn vẫn nguyên, việc này được gọi lại |
| Dùng cho | Việc phải đúng cùng nhau: tiền, đơn, kho | Việc phụ |

### Vì sao…

- **Không để trình duyệt báo "em trả rồi":** ai cũng giả được, và An có thể đóng tab ngay sau khi trả.
- **`payment` phát event thay vì gọi thẳng `ordering`:** `ordering` đã gọi `payment` rồi. Gọi ngược lại thì hai module phụ thuộc vòng. `ArchitectureTest` chặn điều đó.

Trang xác nhận hỏi lại server mỗi 2 giây, tối đa 30 giây, tới khi thấy `PAID`. Thẻ bị từ chối thì server chỉ ghi log, An thử thẻ khác ngay trên trang đó.

### Học từ đoạn code này

- **Webhook**: luôn kiểm chữ ký, luôn chịu được gửi trùng, luôn trả lỗi 5xx khi chưa xử lý xong để bên kia gửi lại.
- **Đừng gọi mạng trong transaction.** Chia thành: đọc → gọi mạng → transaction ngắn để ghi → kiểm xem thế giới có đổi trong lúc chờ không.

> **Kho:** lúc chờ tiền `8 | 2`, tiền về `6 | 0`. Đơn `SS-2026-000140` là `PAID`

---

## Chương 13. Khi việc trả tiền trục trặc

Chương 12 là đường đẹp. Chương này kể năm chuyện **có thể đã xảy ra** với An. Mỗi chuyện là một nhánh riêng, bắt đầu từ trước khi An trả tiền.

### Chuyện A: giá đổi lúc An đang gõ địa chỉ

An thấy 2.400.000 ₫. Trong lúc An gõ, Bình tăng giá lên 1.250.000 ₫/đôi. An bấm "Đặt hàng".

```java
if (!total.equals(command.expectedTotal()))                        // 2.500.000 ≠ 2.400.000
    throw new PriceChangedException(command.expectedTotal(), total);   // 409 PRICE_CHANGED
```

Trình duyệt gửi **con số đang hiện trên màn hình**. Server không dùng nó để tính, chỉ để so. Khác thì dừng, web tải lại tóm tắt và nói rõ giá đã đổi; An bấm lại là đồng ý giá mới.

Vì sao không âm thầm chọn một giá? Lấy giá mới là thu số tiền An chưa đồng ý. Lấy giá cũ thì ai cũng gửi được số tùy ý để mua rẻ.

### Chuyện B: hai tab cùng bấm "Đặt hàng"

Mỗi tab có `Idempotency-Key` riêng, nên chương 5 không chặn được. Cả hai đều đọc cùng một giỏ, ở cùng một phiên bản. Chốt là **khóa lạc quan của chính giỏ**:

📄 [RemovePurchasedItemsService.java](../backend/src/main/java/com/strideshop/cart/application/service/RemovePurchasedItemsService.java)

```java
Long current = carts.findContents(cartId).map(c -> c.version()).orElse(null);
if (current == null || current != quotedVersion) {            // ① phiên bản lúc báo giá
    throw new OptimisticLockingFailureException(…);
}
cart.takeOut(skuId, quantity, now);                            // ② trừ đúng số đã đặt
carts.save(cart);                                              // ③ UPDATE … WHERE version = …
```

Tab nhanh trừ hàng và đổi phiên bản giỏ khi commit. Tab chậm đứng chờ dòng giỏ, rồi lần `UPDATE … WHERE version = …` của nó không trúng dòng nào: cả đơn rollback (kể cả lượt giữ hàng), tab đó nhận 409 `CART_CHANGED`. `CheckoutConcurrencyIT` thử 8 tab cùng lúc, ra đúng một đơn.

Cùng cơ chế đó giải luôn một bài toán khác: đơn phải đúng là giỏ An **đang nhìn**. Web gửi `expectedCartVersion` của báo giá; tab khác vừa đổi size cùng giá thì tổng tiền vẫn khớp, nhưng phiên bản thì không (U-1).

**Trước REV-07** chuyện này có tới ba cơ chế (`uk_orders_cart_version`, `uk_orders_pending_cart`, đơn mới thay đơn cũ), vì hàng **vẫn ở trong giỏ** khi đơn thẻ chờ trả. Bỏ được cả ba khi hàng rời giỏ cùng lúc với đơn.

### Chuyện C: An đổi ý, muốn trả khi nhận hàng

Đơn thẻ đang chờ, hàng đã rời giỏ. Trang nhập thẻ có **Đổi cách thanh toán**: hủy đơn chưa trả, hàng về lại giỏ **trong cùng transaction** (khách đang chờ checkout mở ra với hàng), rồi mở checkout. Bản nháp checkout (`sessionStorage`) còn nguyên địa chỉ An vừa gõ. E2E-10 đi đúng đường này.

📄 [PendingOrderCloser.java](../backend/src/main/java/com/strideshop/ordering/application/service/PendingOrderCloser.java)

```java
lockStock.lock(skus);                     // ① kho trước, như đặt đơn
closePayment.close(order.getId());        // ② đóng thanh toán (đã hỏi cổng trước, ngoài transaction)
releaseReservation.release(order.getId());
transition.accept(order);                 // CANCELLED hoặc EXPIRED
orders.save(order);
cartItems.restore(customerId, cartId, quantities);   // ③ giỏ sau cùng: cùng thứ tự khóa với đặt đơn
```

### Chuyện D: An bỏ đi, không trả

2 đôi đang bị giữ phải được nhả. Không ai bấm gì, nên một job chạy mỗi phút. 📄 [ReservationExpiryJob.java](../backend/src/main/java/com/strideshop/ordering/infrastructure/scheduler/ReservationExpiryJob.java) · [ExpireOverdueOrdersService.java](../backend/src/main/java/com/strideshop/ordering/application/service/ExpireOverdueOrdersService.java)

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

② là luật quan trọng: **chỉ cho đơn hết hạn khi chắc chắn tiền không thể về nữa.** An có thể vừa trả xong mà webhook chưa tới. `settle` hỏi trạng thái PaymentIntent; chưa trả thì **hủy nó** để không trả được nữa:

```java
status = provider.status(orderNumber, ref);
if (status == ProviderPaymentStatus.OPEN) status = provider.cancel(orderNumber, ref);
```

Chắc chắn rồi mới đóng đơn. 📄 [PendingOrderCloser.java](../backend/src/main/java/com/strideshop/ordering/application/service/PendingOrderCloser.java), một transaction:

```java
if (order.getStatus() != OrderStatus.PENDING_PAYMENT) return …;   // ③ kiểm LẠI
lockStock.lock(…);                                                // ④ khóa kho trước
PaymentClosing payment = closePayment.close(order.getId());       //    rồi mới tới thanh toán
if (payment != PaymentClosing.CLOSED) return …;
releaseReservation.release(order.getId());                        // kho 8|2 → 8|0
transition.accept(order);                                         // đơn → EXPIRED
orders.save(order);
```

- ③ Vì sao kiểm lại điều vừa biết? Giữa lúc hỏi Stripe và lúc mở transaction, webhook có thể chen vào. **Mọi điều biết được ở ngoài transaction đều có thể đã cũ khi vào trong.**
- ④ Từng có deadlock thật ở đây: An hủy đơn chờ ở tab 1 đúng lúc đặt lại cùng giỏ ở tab 2. Tab 1 khóa thanh toán rồi chờ kho, tab 2 khóa kho rồi chờ thanh toán. Giờ mọi đường đều khóa **kho trước, thanh toán sau**.

### Chuyện E: tiền về muộn

Đơn đã hết hạn, hàng có thể đã bán cho người khác, rồi Stripe mới báo thu được tiền. Hiếm, nhưng phải có đường xử lý. Trong 📄 [Payment.java](../backend/src/main/java/com/strideshop/payment/domain/model/Payment.java):

```java
if (status != PaymentStatus.AWAITING) return PaymentConfirmation.REFUND_REQUIRED;
```

và 📄 [HandleProviderEventService.java](../backend/src/main/java/com/strideshop/payment/application/service/HandleProviderEventService.java):

```java
if (recorder.confirm(command.providerRef(), command) == PaymentConfirmation.REFUND_REQUIRED)
    refunder.refund(command.providerRef());          // hoàn toàn bộ, ngoài transaction
```

**Không mở lại đơn**: hàng có thể không còn, mở lại là hứa điều chưa chắc làm được. Hoàn tiền lỗi thì webhook trả lỗi, Stripe gửi lại sau. Vì vậy trường hợp này cố ý **không** ghi "đã xử lý sự kiện": ghi rồi thì lần gửi lại bị bỏ qua và An mất tiền. Lý do đầy đủ ở [ADR-0010](adr/0010-late-payment.md).

### Học từ đoạn code này

- **Unique index một phần** (`WHERE …`): để database giữ luật "mỗi X chỉ một Y đang sống".
- **`switch` trên enum trả về giá trị** (Java 21): thêm một kết quả mới mà quên xử lý thì code **không biên dịch**.
- **Có ba câu trả lời, không phải hai**: được, không được, và **chưa biết**. Gọi mạng thì luôn phải tính tới câu thứ ba.

---

## Chương 14. An hủy đơn

### Chuyện gì xảy ra

Quay lại đường chính: đơn `SS-2026-000140` đã `PAID`, kho `6 | 0`. An đổi ý, bấm "Hủy đơn hàng". Phải ra đúng ba điều, **mỗi điều đúng một lần**: đơn bị hủy, 2 đôi về kho, 2.400.000 ₫ về thẻ. Kể cả khi Stripe đang lỗi, An bấm hai lần, hoặc Bình đúng lúc đó bấm "chuẩn bị hàng".

### Cái khó

Đơn và kho nằm trong database của mình, còn tiền nằm ở Stripe. Không có transaction nào bao được cả hai.

| Gọi Stripe hoàn tiền… | Hỏng ở đâu |
|---|---|
| **trong** transaction hủy | Transaction rollback sau đó: tiền đã hoàn mà đơn chưa hủy |
| **trước** transaction | Stripe lỗi thì không hủy được đơn |
| **sau** commit, không ghi lại gì | App tắt đúng lúc đó: đơn đã hủy mà không ai nhớ còn nợ An tiền |

Cách làm: **ghi nợ** trong transaction hủy, gọi Stripe **sau** commit, lỗi thì job trả nợ mỗi phút ([ADR-0013](adr/0013-refund-on-cancel.md)).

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

- ⓑ Khách chỉ tự hủy được khi đơn **chưa vào kho xử lý**. Đang đóng gói hay đang giao thì chỉ nhân viên hủy được.
- ⓒ Lưu đơn là **bước ghi đầu tiên**. Từ lúc này dòng đơn bị khóa, ai muốn đổi cùng đơn phải chờ.
- ⓓ Lượt giữ hàng đổi `COMMITTED → RETURNED`. Đã `RETURNED` mà gọi lần nữa thì lỗi, nên kho **không bao giờ cộng hai lần**.
- ⓔ Ghi `payment.refund_requested_at`. Đó là **cuốn sổ nợ**: chừng nào còn `PAID` mà có cột này, shop còn nợ An tiền.

### Code ②: trả nợ

📄 [RefundPaymentService.java](../backend/src/main/java/com/strideshop/payment/application/service/RefundPaymentService.java)

```java
if (!payment.isRefundPending()) return;                              // hết nợ thì thôi
providers.forAttempt(attempt).refund(payment.getOrderNumber(), paidRef);   // mã chống trùng: refund-<PaymentIntent>
recorder.refunded(paidRef);                                          // transaction ngắn: REFUNDED
```

| Giờ | Chuyện gì xảy ra | An thấy |
|---|---|---|
| 10:00:00 | Transaction hủy commit, nợ được ghi | |
| 10:00:01 | Gọi Stripe: lỗi mạng. Chỉ ghi log, vì đơn đã hủy thật | "Đã hủy · Đang hoàn tiền" |
| 10:01:00 | 📄 [RefundRetryJob](../backend/src/main/java/com/strideshop/payment/infrastructure/scheduler/RefundRetryJob.java) thấy còn nợ, gọi lại: được | "Đã hoàn tiền" |

Stripe ngừng ba ngày cũng không mất khoản nào: nợ nằm trong database.

### An hủy đúng lúc Bình bấm "chuẩn bị hàng"

| # | An | Bình |
|---|---|---|
| 1 | đọc đơn: `PAID`, version 3 | đọc đơn: `PAID`, version 3 |
| 2 | `UPDATE orders … WHERE version = 3`: khóa dòng | |
| 3 | nhập kho, ghi nợ | `UPDATE … WHERE version = 3`: **đứng chờ** |
| 4 | commit, version thành 4 | chạy tiếp: **0 dòng** → rollback → 409 |

Vì lưu đơn là bước ghi đầu tiên, bên thua dừng **trước khi đụng tới kho hay tiền**.

### Học từ đoạn code này

- **Ghi ý định vào database trước, gọi hệ thống ngoài sau, có job làm nốt.** Cùng ý với outbox ở chương 6; hoàn tiền làm trước khi có outbox nên đi đường riêng.
- **Xếp bước dễ thua lên đầu**: bên thua dừng sớm, ít phải hủy.
- **Nhiều lớp chống trùng cho tiền**: trạng thái đơn, trạng thái thanh toán, và mã chống trùng phía Stripe.

> **Sau chương 14:** đơn `CANCELLED`, thanh toán `REFUNDED`, kho về `8 | 0`

---

## Chương 15. An quên mật khẩu

### Chuyện gì xảy ra

An quên mật khẩu, và còn nghi có người đăng nhập được vào tài khoản mình trên một máy lạ. An cần: đặt mật khẩu mới **chỉ bằng email**, link **chỉ dùng một lần**, đổi xong thì **mọi máy đang đăng nhập bị đá ra**.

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

- ① Trả 404 thì ai cũng dò được email nào là khách của shop.
- ② Mỗi tài khoản **một dòng**: xin link mới thì link cũ chết. Commit **trước** khi gửi mail, kẻo An bấm link khi database chưa biết nó.
- ③ Chạy ở thread khác. Nếu chờ máy chủ mail thì email có tài khoản trả lời chậm hơn hẳn, **bấm giờ** là dò ra.

**Vì sao ở đây `@Async` mà không dùng outbox?** An đang ngồi chờ thư; không thấy thì An tự xin lại. Còn dọn giỏ ở chương 6, An không hề biết có việc đó để mà bấm lại.

Link trong mail: `http://localhost:3000/reset-password#token=…`

- Địa chỉ web lấy từ **cấu hình**, không từ header `Host` của request. Lấy từ `Host` thì kẻ xấu làm cho An nhận một email *thật* của shop dẫn tới trang giả.
- Token nằm sau dấu `#`. Trình duyệt không bao giờ gửi phần đó lên server, nên token không lọt vào log.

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

Ba việc ②③④ phải cùng xong. Thiếu ② thì link dùng lại được. Thiếu ④ thì đổi mật khẩu vô ích: kẻ đang ở trong vẫn ở lại.

Mật khẩu mới được băm **trước** khi gọi method này, ngoài transaction, vì băm mất khoảng 250 ms (như chương 9). Hai tab cùng gửi một link: tab sau chờ ở ①, đọc lại thấy đã dùng, nhận 400.

Sau khi đổi, trang **không** đăng nhập luôn: An phải tự gõ mật khẩu mới.

### Học từ đoạn code này

- **Trả lời giống nhau và nhanh như nhau** cho "có" và "không có", mỗi khi sự tồn tại là thông tin riêng tư.
- **Kiểm nhanh không khóa trước, kiểm thật có khóa sau.** Service xem trước link để khỏi băm vô ích; chốt thật là ①.

---

# Hậu trường

## Chương 16. Công việc của admin

### Bình và Cường cùng sửa một sản phẩm

Cả hai mở trang Evo Runner lúc 9:00. Bình đổi giá, lưu. Cường vẫn nhìn giá cũ, sửa tên rồi lưu. Không xử lý thì form của Cường **ghi đè giá của Bình** mà không ai biết.

Màn hình gửi kèm số `version` nó đã đọc. 📄 [ProductJpaRepository.java](../backend/src/main/java/com/strideshop/catalog/infrastructure/persistence/repository/ProductJpaRepository.java), method `claim`:

```java
@Query("UPDATE ProductJpaEntity e SET e.version = e.version + 1, …, e.updatedBy = :editorId"
        + " WHERE e.id = :id AND e.version = :version")
int claim(UUID id, long version, UUID editorId);      // 1: được sửa. 0: có người sửa trước
```

`version` là số Cường **đã nhìn thấy**, không phải số vừa đọc lại từ database. Không khớp thì 409, màn hình báo ai vừa sửa.

**Vì sao `@Version` của JPA chưa đủ?** Nó so số lúc *nạp* với số lúc *ghi*, cả hai trong cùng một request. Request của Cường nạp bản mới của Bình rồi ghi đè, `@Version` thấy khớp.

Mọi lần sửa đi qua một cửa. 📄 [ProductEditor.java](../backend/src/main/java/com/strideshop/catalog/application/service/ProductEditor.java)

```java
@Transactional(propagation = Propagation.MANDATORY)
public AdminProductView edit(UUID productId, long version, UUID adminId, String action, Consumer<Product> change) {
    Product product = products.claimForEdit(productId, version, adminId)…;   // giành trước
    change.accept(product);                                                  // sửa sau
    return AdminProductView.of(products.save(product));
}
```

Sửa tên, màu, size, ảnh, đưa ra bán đều là một `change` khác nhau. Không chỗ nào quên kiểm `version`.

### Bình chỉnh kho trong lúc khách đang mua

Kho `8 | 3`: có 8 đôi, 3 đôi đang giữ cho đơn chờ trả tiền. Bình thấy hỏng 6 đôi, bớt 6. Nếu cho, kho còn 2 mà đã hứa 3.

📄 [StockAdjustmentJdbcAdapter.java](../backend/src/main/java/com/strideshop/inventory/infrastructure/adapter/StockAdjustmentJdbcAdapter.java)

```sql
UPDATE inventory.stock_item
SET on_hand = on_hand + :delta, version = version + 1     -- cộng thêm, không gán số mới
WHERE sku_id = :skuId AND on_hand + :delta >= reserved    -- 8 − 6 = 2 < 3 → 0 dòng → 409
RETURNING on_hand, reserved
```

Đúng mẫu của chương 5: điều kiện nằm trong câu ghi. "Cộng thêm" chứ không gán, vì `SET on_hand = 2` sẽ xóa mất đôi vừa bán giữa lúc Bình nhìn và lúc bấm. Cũng vì là cộng thêm, API này bắt buộc có `Idempotency-Key`: bấm hai lần không thành nhập hai lần. Mỗi lần chỉnh ghi vào sổ kho ai làm, bao nhiêu, vì sao.

### Ngừng bán

`archive()` chỉ đổi trạng thái, **không xóa gì**:

| Chỗ | Chuyện xảy ra |
|---|---|
| Danh sách, trang chi tiết | Biến mất, link cũ trả 404 |
| Giỏ đang có đôi đó | Dòng báo ngừng bán; phải bỏ đi mới tính tiền được |
| Đơn đã đặt | Không đổi, vì đơn giữ bản chép (chương 5) |

### Danh mục

Hiện chỉ có API, chưa có màn hình. 📄 [Category.java](../backend/src/main/java/com/strideshop/catalog/domain/model/Category.java)

```java
.slug(parent.slug + "-" + segment)      // men-shoes-running, dùng trong URL
.path(parent.path + "/" + segment)      // men/shoes/running, dùng để lấy cả cây con
```

Lấy mọi thứ trong "Giày nam" là `path = 'men/shoes'` hoặc `path LIKE 'men/shoes/%'`, không cần đệ quy. Đổi tên thì `slug` và `path` **giữ nguyên**, vì chúng nằm trong URL đã chia sẻ. Ẩn danh mục thì cả cây con rời menu, sản phẩm bên trong vẫn bán.

### Học từ đoạn code này

- **Lost update** (ghi đè thay đổi của người khác mà không biết) xảy ra ở mọi màn hình sửa. Cách chữa: gửi lại version đã **nhìn thấy**.
- **Nhận một hàm làm tham số** (`Consumer<Product> change`): phần chung viết một lần, phần khác nhau truyền vào.
- **Không xóa cứng** thứ mà đơn cũ còn nhắc tới.

---

## Chương 17. Ban đêm, hệ thống tự dọn

Bảng cứ lớn lên dù không ai bấm gì. Bốn job xóa phần không còn dùng:

| Job | Chạy lúc (giờ VN) | Xóa gì | Giữ lại gì |
|---|---|---|---|
| 📄 [AbandonedCartCleanupJob](../backend/src/main/java/com/strideshop/cart/infrastructure/scheduler/AbandonedCartCleanupJob.java) | 03:23 | Giỏ vãng lai 30 ngày không đổi | Giỏ của tài khoản; giỏ có đơn chờ trả tiền |
| 📄 [EndedSessionCleanupJob](../backend/src/main/java/com/strideshop/identity/infrastructure/scheduler/EndedSessionCleanupJob.java) | 03:43 | Phiên đã kết thúc quá 30 ngày | Phiên còn sống, **kể cả phiếu đã dùng**: cần nó để phát hiện trộm (chương 9) |
| 📄 [OutboxJobs](../backend/src/main/java/com/strideshop/common/messaging/outbox/OutboxJobs.java) | 04:03 | Sự kiện đã gửi quá 7 ngày và dấu "đã làm" của chúng | Sự kiện chưa gửi hoặc đã bỏ cuộc |
| 📄 [IdempotencyKeyCleanupJob](../backend/src/main/java/com/strideshop/common/job/IdempotencyKeyCleanupJob.java) | phút 17 mỗi giờ | `Idempotency-Key` quá 24 giờ | Mã còn hạn |

```java
@Scheduled(cron = "${strideshop.cart.cleanup.cron:0 23 20 * * *}", zone = "UTC")   // 20:23 UTC = 03:23 VN
@SchedulerLock(name = "abandoned-cart-cleanup", lockAtMostFor = "PT30M")            // nhiều máy chủ: một máy chạy
public PurgeRun run() { … }
```

**Một khách vãng lai quay lại đúng 03:23 thì sao?** Job tìm giỏ trước, xóa sau, nên có khe hở ở giữa. Câu xóa vì thế kiểm lại:

```sql
DELETE FROM cart.cart
WHERE id IN (:ids) AND customer_id IS NULL AND updated_at < :before
```

Khách vừa thêm hàng thì `updated_at` là mới, điều kiện không khớp, giỏ được giữ. Lại là mẫu của chương 5.

### Học từ đoạn code này

- **Xóa từng lô nhỏ** (500 giỏ), mỗi lô tự commit: không giữ khóa lâu, một lô lỗi không mất các lô đã xong.
- **ShedLock**: khóa bằng một dòng trong database để nhiều máy chủ không cùng chạy một job.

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

### Sáu ý lặp lại khắp hệ thống

| Ý | Chống chuyện gì | Chương |
|---|---|---|
| **Việc phải đúng cùng nhau thì chung transaction** | Có đơn mà không có hàng | 5, 12, 14 |
| **Điều kiện nằm trong câu ghi** | Bán hai lần đôi cuối | 5, 16, 17 |
| **Mỗi việc một mã, làm rồi thì bỏ qua** | Bấm hai lần, tin gửi trùng | 5, 6, 12, 14 |
| **Không gọi mạng khi đang mở transaction** | Stripe chậm làm cả shop đứng | 1, 12, 13, 14 |
| **Ghi ý định trước, làm sau, có job làm nốt** | App chết giữa chừng là mất việc | 6, 14 |
| **Không tin client** | Sửa giá, giả "đã trả", mạo tên | 4, 8, 12 |

### Hai việc xảy ra cùng lúc

| Tình huống | Cái gì chặn | Kết quả |
|---|---|---|
| Hai người mua đôi cuối | `UPDATE … WHERE on_hand - reserved >= qty` | Một người được, người kia 409 |
| An bấm "Đặt hàng" hai lần | Khóa chính `common.idempotency_key` | Một đơn |
| Hai tab cùng đặt một giỏ | Khóa lạc quan của giỏ (`version`), trong transaction đặt đơn | Một đơn, tab kia 409 `CART_CHANGED` |
| Hai đơn mua {A, B} và {B, A} | Khóa SKU theo thứ tự | Xếp hàng, không deadlock |
| Stripe gửi trùng sự kiện | Khóa chính `payment.processed_provider_event` | Xử lý một lần |
| RabbitMQ giao trùng tin | Khóa chính `common.processed_event` | Làm một lần |
| Webhook và job hết hạn cùng đụng một đơn | Cột `version` | Một bên thắng, bên kia rollback |
| An hủy đúng lúc Bình đóng gói | Lưu đơn trước + cột `version` | Một bên thắng, kia 409 |
| Lần hoàn tiền và job chạy chồng nhau | Mã chống trùng `refund-…` của Stripe | Hoàn một lần |
| Hai tab cùng gộp giỏ | Xóa giỏ vãng lai cùng transaction | Cộng một lần |
| Hai tab cùng đổi một phiếu | `FOR UPDATE` dòng phiếu | Một tab được, kia thử lại |
| Hai admin cùng sửa sản phẩm | `claim` với version đã nhìn thấy | Người sau 409 |
| Nhiều máy chủ cùng tới giờ chạy job | ShedLock | Một máy chạy |

Nhìn cột giữa: gần như mọi dòng đều do **database** hoặc Stripe quyết định, không phải một câu `if` trong Java. Câu `if` chỉ đúng khi chạy một mình.

### Muốn tìm code của một luồng

1. Tìm URL trong `*/infrastructure/restapi/*Controller.java`.
2. Controller gọi `XxxUseCase` → mở `XxxService` cùng tên ở `application/service`.
3. Trong service, nhìn `@Transactional` trước: nó cho biết những gì cùng xong hoặc cùng hủy. Không có `@Transactional` thường là **cố ý**; đọc comment ở đầu class để biết vì sao.
4. Luật nằm ở `domain/model`, SQL nằm ở `infrastructure/adapter`.
5. Test `…IT` cùng tên cho thấy các tình huống đã nghĩ tới.

---

## Chương 19. Tự kiểm tra

Trả lời trước khi mở đáp án. Trả lời được hết là bạn đã hiểu phần cốt lõi.

1. Đặt đơn so cả `expectedTotal` lẫn `expectedCartVersion`. Bỏ một trong hai thì hỏng ở đâu?
2. Bỏ `AND on_hand - reserved >= :qty` khỏi câu giữ hàng thì hỏng ở đâu?
3. Đưa việc bỏ hàng khỏi giỏ ra sau commit (qua outbox) thì An thấy gì ngay sau khi đặt, và hai tab cùng đặt một giỏ thì sao?
4. Đổi `PaymentEventsListener` sang chạy sau commit thì có thể sinh ra dữ liệu sai nào?
5. Ghi `published_at` **trước** khi gửi lên RabbitMQ thì hỏng ở đâu? Ghi sau thì vì sao giỏ vẫn không bị trừ hai lần?
6. An trả tiền ở giây 899, job hết hạn chạy ở giây 901, webhook tới ở giây 905. Kể lại từng bước.
7. Trong `SessionLifecycle`, trường hợp `REUSED` mà ném lỗi thay vì trả kết quả thì sao?
8. Chuyển `requestRefund` ra sau commit, cạnh lệnh gọi Stripe. App tắt đúng giữa hai bước thì sao?
9. Bỏ `carts.delete(guest)` trong `CartMerger`. An đăng nhập lại lần nữa thì thấy mấy đôi?
10. Email xác nhận đơn hàng thật (NOTI-01) nên dùng `@Async` hay outbox? Vì sao không giống email quên mật khẩu?

<details><summary>Gợi ý trả lời</summary>

1. Bỏ `expectedTotal`: giá tăng trong lúc An gõ địa chỉ thì An bị tính số tiền chưa đồng ý (giỏ không lưu giá nên phiên bản giỏ không đổi). Bỏ `expectedCartVersion`: tab khác đổi size cùng giá thì tổng vẫn khớp, An nhận đôi khác với đôi đang hiện; và không còn gì chặn hai tab đặt cùng một giỏ.
2. Không còn biết "thiếu hàng" qua số dòng trúng. Bảng còn ràng buộc `ck_stock_item_available` nên không bán quá, nhưng khách nhận lỗi 500 thay vì "hết hàng". Ràng buộc là lưới an toàn cuối, điều kiện trong câu `UPDATE` mới là đường chính.
3. Mini-cart hiện số cũ một nhịp, web phải đoán lúc nào dọn xong. Và giỏ còn nguyên ở phiên bản cũ một lúc sau commit, nên tab thứ hai vẫn đặt được cùng giỏ đó: lại phải thêm một ràng buộc DB riêng. Trong transaction thì khóa lạc quan của giỏ chặn luôn: tab chậm nhận `CART_CHANGED`, đơn không lập.
4. Thanh toán `PAID` đã commit mà đơn vẫn `PENDING_PAYMENT`, nếu bước sau lỗi hoặc app chết.
5. Chết ở giữa thì giấy đã đánh dấu mà chưa gửi: mất việc. Ghi sau thì có thể gửi hai lần, nhưng dấu trong `processed_event` đã commit cùng việc trừ giỏ nên lần hai bị bỏ qua.
6. Job thấy quá hạn, hỏi Stripe; Stripe nói đã thu, nên ghi `PAID` và bán kho. Webhook tới sau thấy đã ghi nhận, trả 200, không làm gì thêm.
7. Ném lỗi là rollback cả việc hủy phiên. Kẻ trộm dùng tiếp được.
8. Đơn đã hủy, hàng đã về kho, nhưng không còn dấu vết nào cho biết shop nợ An tiền. Job không có gì để làm nốt.
9. Giỏ vãng lai vẫn còn nên bị cộng lần nữa: 3 đôi thay vì 2.
10. Outbox. An không biết có thư đó để mà bấm gửi lại, nên mất là mất luôn. Với quên mật khẩu, An đang chờ và tự xin lại được.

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

**Đặt với giá sai** (chương 13, chuyện A). Thay `<sku>` bằng một id còn hàng:

```bash
curl -s -c c.txt -b c.txt -H "$J" -d '{"skuId":"<sku>","quantity":1}' $A/cart/items > /dev/null
O='{"email":"an@example.com","shippingAddress":{"fullName":"An","phone":"0900000000","line1":"1 Le Loi","province":"Ha Noi"},"shippingMethod":"STANDARD","paymentMethod":"COD","expectedTotal":{"amount":1,"currency":"VND"}}'
curl -s -b c.txt -H "$J" -H "Idempotency-Key: $(node -p 'crypto.randomUUID()')" -d "$O" $A/checkout/orders   # 409 PRICE_CHANGED, kèm tổng đúng
```

**Tắt RabbitMQ rồi đặt đơn** (chương 6):

```bash
docker compose -f infra/docker/docker-compose.yml stop rabbitmq
# sửa "amount" ở biến O thành tổng đúng, đặt lại bằng lệnh trên: vẫn 201, giỏ chưa được dọn
docker compose -f infra/docker/docker-compose.yml start rabbitmq
curl -s -b c.txt $A/cart                               # vài giây tới nửa phút sau: giỏ trống
```
