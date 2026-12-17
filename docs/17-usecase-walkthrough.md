# 17. Đi theo từng use case, từng bước, kèm code

Tài liệu này để mở cạnh code. Mỗi use case đi theo **một request thật**, từ lúc khách bấm tới lúc dữ liệu nằm trong database. Đoạn code được rút gọn (bỏ log, import, chỗ dài viết `…`), đánh số ①②③ để giải thích ngay bên dưới. Muốn xem bản đầy đủ thì bấm link 📄 ở đầu mỗi bước.

**Đọc theo thứ tự nào?** Phần 0 trước, rồi 6 → 7 → 8 (đặt đơn COD) vì đó là xương sống. Hiểu ba phần đó thì thẻ, hết hạn, đặt lại chỉ là biến thể.

| Phần | Use case |
|---|---|
| [0](#0-nền-cần-có-trước-khi-đọc) | Nền: khuôn một request, transaction, khóa dòng, ba con số tồn kho |
| [1](#1-xem-cây-danh-mục), [2](#2-xem-danh-sách-sản-phẩm), [3](#3-xem-chi-tiết-sản-phẩm) | Danh mục, danh sách sản phẩm, chi tiết sản phẩm |
| [4](#4-thêm-vào-giỏ), [5](#5-xem-sửa-xóa-giỏ) | Giỏ hàng |
| [6](#6-tính-tiền), [7](#7-chống-đặt-trùng), [8](#8-đặt-đơn-cod) | Tính tiền, chống đặt trùng, đặt đơn COD và việc sau commit |
| [9](#9-đặt-đơn-thẻ), [10](#10-mở-ô-nhập-thẻ), [11](#11-stripe-báo-đã-thu-tiền) | Đặt đơn thẻ, mở ô nhập thẻ, webhook |
| [12](#12-khách-xem-lại-đơn-không-cần-đăng-nhập) | Khách xem lại đơn |
| [13](#13-đơn-thẻ-quá-15-phút-không-trả), [14](#14-đặt-lại-từ-cùng-giỏ), [15](#15-tiền-về-muộn) | Hết hạn, đặt lại từ cùng giỏ, tiền về muộn |
| [16](#16-hai-việc-xảy-ra-cùng-lúc-thì-sao) | Tổng hợp: hai việc xảy ra cùng lúc thì ai thắng; câu hỏi tự kiểm tra |
| [17](#17-đăng-nhập-và-giữ-phiên) | Đăng ký, đăng nhập, đổi token, bị trộm token, hai tab, đăng xuất, ai gọi được API nào |
| [18](#18-đăng-nhập-thì-giỏ-đi-theo) | Đăng nhập thì giỏ khách vãng lai đi theo vào tài khoản |
| [19](#19-hủy-đơn-hoàn-tiền) | Khách hủy đơn: hàng về kho đúng một lần, tiền hoàn đúng một lần, kể cả khi Stripe lỗi |
| [20](#20-nhân-viên-xử-lý-đơn) | Nhân viên đưa đơn tới tay khách, hoặc hủy đơn đang xử lý, giao thất bại |
| [21](#21-quên-mật-khẩu) | Quên mật khẩu: xin link, dùng link một lần, đăng xuất mọi nơi |
| [22](#22-giá-đổi-và-hai-tab-cùng-đặt) | Giá đổi lúc đang thanh toán; hai tab cùng bấm "Đặt hàng" một giỏ COD |
| [23](#23-giỏ-báo-trước-dòng-thiếu-hàng) | Giỏ báo dòng thiếu hàng trước khi thanh toán |
| [24](#24-sổ-địa-chỉ) | Sổ địa chỉ: tối đa 10, luôn đúng một mặc định, điền sẵn lúc thanh toán |
| [25](#25-hai-admin-cùng-sửa-một-sản-phẩm) | Hai admin cùng sửa một sản phẩm: người lưu sau được báo, không ghi đè |
| [26](#26-admin-chỉnh-kho-trong-lúc-khách-đang-mua) | Nhập hàng, chỉnh kho mà không đụng vào hàng đang giữ cho khách |
| [27](#27-admin-tải-ảnh-sản-phẩm) | Tải ảnh thẳng lên kho ảnh, backend kiểm trước khi gắn |

---

## 0. Nền cần có trước khi đọc

### 0.1. Nhân vật xuyên suốt

Khách **An**, chưa đăng nhập, mua **2 đôi Evo Runner size 42**, giá **1.200.000 ₫/đôi**. Kho đang có **10 đôi**.

- Tiền hàng: 2 × 1.200.000 = **2.400.000 ₫**.
- Phí giao: đơn từ 2.000.000 ₫ được miễn, nên **0 ₫** (dưới mức đó là 30.000 ₫).
- Tổng: **2.400.000 ₫**.

### 0.2. Mọi request đều đi qua cùng một khuôn

```
HTTP ─► Controller ─► XxxUseCase ─► XxxService ─► XxxPort ─► Adapter ─► PostgreSQL
        đọc cookie,   (interface)   luật và thứ   (interface)  JPA / SQL
        kiểm body                   tự các bước
                                        │
                                        └─► Cart, Order, Payment (domain: luật nghiệp vụ, Java thuần)
```

- **Controller** chỉ đổi HTTP thành lệnh (`Command`) rồi gọi use case. Không có luật nghiệp vụ.
- **Service** quyết định thứ tự các bước và chỗ nào là một transaction.
- **Domain** (`Cart`, `Order`, `Payment`) giữ luật: "mỗi dòng giỏ tối đa 5 đôi", "đơn đã hết hạn thì không được trả tiền".
- **Port/Adapter**: service gọi interface `CartRepositoryPort`; chỉ `CartPersistenceAdapter` biết JPA.

Vì sao có cả `Cart` lẫn `CartJpaEntity`? `Cart` là luật, `CartJpaEntity` là hình dạng của bảng. Adapter chép qua lại giữa hai bên. Đây là chỗ khác với nhiều dự án Spring (dùng thẳng `@Entity` ở mọi nơi), và là lý do cách dùng JPA ở đây trông "lạ". Hệ quả cần nhớ: **sửa `cart` xong phải gọi `carts.save(cart)`**, vì Hibernate không theo dõi `Cart` nên không tự lưu.

### 0.3. Transaction

`@Transactional` trên một method nghĩa là: mọi câu SQL bên trong **hoặc cùng thành công (commit), hoặc cùng bị hủy (rollback)**. Method ném `RuntimeException` là rollback.

| Viết trong code | Nghĩa |
|---|---|
| `@Transactional` | Đã có transaction thì dùng chung, chưa có thì mở mới |
| `propagation = MANDATORY` | Bắt buộc **đã** có transaction, không thì báo lỗi. Dùng cho việc không được phép chạy lẻ |
| `propagation = REQUIRES_NEW` | Luôn mở transaction riêng |

Một luật xuyên suốt dự án: **không gọi Stripe khi đang mở transaction**. Transaction đang giữ khóa dòng tồn kho; chờ mạng 2 giây là mọi người mua cùng đôi giày đó đứng chờ 2 giây.

### 0.4. Khóa dòng: thứ chặn bán quá số hàng

Khi một transaction `UPDATE` một dòng, PostgreSQL **khóa dòng đó** tới khi transaction kết thúc. Transaction khác muốn `UPDATE` cùng dòng phải chờ, rồi **kiểm lại điều kiện `WHERE` trên dữ liệu mới nhất**. Cả phần giữ hàng ở mục 8 dựa trên vế in đậm này.

### 0.5. Ba con số tồn kho

| Cột | Nghĩa | Lúc An đang chờ trả thẻ 2 đôi |
|---|---|---|
| `on_hand` | Số đôi thật trong kho | 10 |
| `reserved` | Số đôi đã hứa cho ai đó | 2 |
| `on_hand - reserved` | Còn bán được | 8 |

Có bốn thao tác, sẽ gặp lại nhiều lần. Từ đây về sau viết kho là `on_hand | reserved`:

| Thao tác | Khi nào | `on_hand` | `reserved` |
|---|---|---|---|
| **reserve** (giữ) | Đặt đơn | không đổi | +2 |
| **commit** (bán thật) | COD: ngay lúc đặt. Thẻ: khi tiền về | −2 | −2 |
| **release** (nhả) | Hết hạn, bị đơn khác thay | không đổi | −2 |
| **restock** (nhập lại) | Hủy đơn đã bán: hàng về kho (mục 19) | +2 | không đổi |

---

## 1. Xem cây danh mục

**Khách làm gì:** mở menu. **Request:** `GET /api/v1/categories/tree`.

Bảng `catalog.category` lưu phẳng, mỗi dòng có `parent_id`. Menu cần dạng cây.

📄 [CategoryQueryService.java:35](../backend/src/main/java/com/strideshop/catalog/application/service/CategoryQueryService.java#L35)

```java
@Transactional(readOnly = true)
public List<CategoryNodeView> getTree() {
    List<Category> all = categories.findAll();                              // ①
    Map<UUID, List<Category>> childrenByParent = all.stream()               // ②
            .filter(category -> !category.isRoot())
            .collect(Collectors.groupingBy(Category::getParentId));
    return all.stream()                                                     // ③
            .filter(Category::isRoot)
            .sorted(SIBLING_ORDER)
            .map(root -> toNode(root, childrenByParent))
            .toList();
}
```

- ① Đọc **tất cả** danh mục bằng một câu SQL.
- ② Nhóm theo cha: `{Men → [Shoes, Clothing], Shoes → [Running, Trail]}`.
- ③ Từ mỗi nút gốc, `toNode` tìm con trong map rồi tự gọi lại chính nó cho từng con.

**Vì sao không hỏi DB từng cấp?** Mỗi nút một câu SQL thì 200 danh mục là 200 câu (lỗi N+1). Cả cây chỉ vài trăm nút nên đọc hết một lần rẻ hơn.

---

## 2. Xem danh sách sản phẩm

**Khách làm gì:** vào "Giày nam", lọc màu đen, size 42, giá tăng dần.
**Request:** `GET /api/v1/products` kèm các tham số lọc, sắp xếp, trang.

### Bước 1 — Service: đếm trước, lấy trang sau

📄 [ProductSearchQueryService.java:36](../backend/src/main/java/com/strideshop/search/application/service/ProductSearchQueryService.java#L36)

```java
long total = listing.count(criteria);                                                   // ①
List<ProductCardView> content =
        criteria.offset() < total ? listing.findPage(criteria, newSince) : List.of();   // ②
return new PageImpl<>(content, PageRequest.of(criteria.page(), criteria.pageSize()), total);
```

- ① Cần tổng số để vẽ nút phân trang.
- ② Khách gõ tay trang 999 thì khỏi chạy câu thứ hai, trả danh sách rỗng.

### Bước 2 — Ghép điều kiện lọc

📄 [ProductListingJdbcAdapter.java:105](../backend/src/main/java/com/strideshop/search/infrastructure/adapter/ProductListingJdbcAdapter.java#L105)

```java
conditions.add("p.status = 'PUBLISHED'");                                  // ①
if (!criteria.colors().isEmpty()) {
    conditions.add("c.color_families && CAST(:colors AS text[])");         // ②
    params.put("colors", criteria.colors().toArray(String[]::new));        // ③
}
…
return "WHERE " + String.join("\n  AND ", conditions) + "\n";
```

- ① Luôn có: khách không bao giờ thấy sản phẩm nháp.
- ② `&&` là "hai mảng có phần tử chung": chọn đen và trắng thì ra giày có đen **hoặc** trắng. Các nhóm lọc khác nhau nối bằng `AND`.
- ③ Giá trị khách gửi luôn đi qua tham số `:colors`, không nối vào chuỗi SQL, nên không bị SQL injection. Phần được nối chỉ là câu chữ viết sẵn trong code.

Lọc size có thêm điều kiện còn hàng (`on_hand - reserved > 0`): khách lọc size 42 là để mua size 42.

### Bước 3 — Câu SQL hai tầng

📄 [ProductListingJdbcAdapter.java:74](../backend/src/main/java/com/strideshop/search/infrastructure/adapter/ProductListingJdbcAdapter.java#L74)

```sql
WITH page AS (SELECT c.id FROM … WHERE … ORDER BY giá, c.id LIMIT 24 OFFSET 0)  -- ① chọn id của trang
SELECT c.code, p.name, ảnh, badge, sold_out …                                   -- ② tính phần tốn kém
FROM page JOIN catalog.colorway c ON c.id = page.id …
```

- ① Chọn id của trang trước, ② chỉ các dòng đó mới phải tính ảnh, badge, hết hàng. Viết một tầng thì PostgreSQL tính "hết hàng" cho mọi SKU; tách ra giảm từ 17 ms còn 2,6 ms ([perf/plp-query.md](perf/plp-query.md)).
- `ORDER BY` luôn kết thúc bằng `c.id`: nhiều đôi cùng giá mà không có tiêu chí phụ thì thứ tự có thể đổi giữa trang 1 và trang 2, khách thấy một đôi hai lần và sót đôi khác.

**Vì sao không dùng JPA ở đây?** Việc này là đọc để hiển thị, join nhiều bảng, trả về dạng thẻ sản phẩm. Dựng cả `Product` chỉ để lấy vài cột là thừa. Quy ước dự án: **ghi bằng JPA, đọc phức tạp bằng SQL**.

---

## 3. Xem chi tiết sản phẩm

**Request:** `GET /api/v1/products/EVO1` (mã phối màu).

📄 [ProductQueryService.java:39](../backend/src/main/java/com/strideshop/catalog/application/service/ProductQueryService.java#L39)

```java
Product product = products.findByColorwayCode(colorwayCode)
        .filter(p -> p.getStatus() == ProductStatus.PUBLISHED)                        // ①
        .orElseThrow(() -> new ProductNotFoundException(colorwayCode));
Colorway current = product.findColorway(colorwayCode)
        .filter(colorway -> !colorway.isHidden())                                     // ① màu bị ẩn cũng vậy
        .orElseThrow(() -> new ProductNotFoundException(colorwayCode));
Map<UUID, String> levels =
        availability.levelsOf(current.getSkus().stream().map(Sku::getId).toList());   // ②
return new ProductDetailView(…, toDetail(product, current, levels, now), …);          // ③
```

- ① Sản phẩm nháp trả **404 giống hệt mã không tồn tại**. Trả khác đi là để lộ "có sản phẩm sắp bán".
- ② `catalog` không đọc bảng của `inventory` mà **hỏi qua use case** `GetAvailabilityUseCase`, gửi một lượt cả danh sách SKU, nhận về mức còn hàng của từng size.
- ③ Ghép phối màu đang xem với ảnh nhỏ của các màu còn lại (trừ màu bị ẩn).

---

## 4. Thêm vào giỏ

**An làm gì:** chọn size 42, số lượng 2, bấm "Thêm vào giỏ".
**Request:** `POST /api/v1/cart/items` với `{"skuId": "…", "quantity": 2}`.

### Bước 1 — Trình duyệt cộng số ngay, chưa chờ server

📄 [use-cart.ts:56](../frontend/src/features/cart/hooks/use-cart.ts#L56)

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
- ② Cộng ngay: An thấy mini-cart nhảy từ 0 lên 2.
- ③ Server từ chối thì **trừ lại đúng phần mình đã cộng**. Không "nhớ số cũ rồi trả lại": An bấm hai lần liền thì số cũ đó không có phần của lượt kia.
- ④ Server đồng ý thì lấy số của server.
- ⑤ Nhiều lượt chồng nhau thì câu trả lời có thể về lộn thứ tự. Lượt **cuối cùng** xong thì hỏi lại server số đúng.

Đây là **optimistic update**: đoán trước cho nhanh, sai thì sửa lại.

### Bước 2 — Service

📄 [AddCartItemService.java:51](../backend/src/main/java/com/strideshop/cart/application/service/AddCartItemService.java#L51)

```java
@Transactional
public CartView execute(AddCartItemCommand command) {
    CartOwner owner = command.owner();                                        //    tài khoản, hoặc cookie
    Cart cart = finder.find(owner).orElse(null);
    if (cart == null)                                                         // ①
        cart = owner.isSignedIn() ? Cart.forCustomer(owner.customerId(), now) : Cart.forGuest(now);
    Map<UUID, SkuSummaryView> skus = skuSummaries.findPublished(skusOf(cart, command.skuId()));
    if (!skus.containsKey(command.skuId()))                                   // ②
        throw new SkuNotFoundException(command.skuId());                      //    404
    if (OUT.equals(availability.levelsOf(…).get(command.skuId())))            // ③
        throw new SkuOutOfStockException(command.skuId());                    //    409
    cart.addItem(command.skuId(), command.quantity(), now);                   // ④
    Cart saved = carts.save(cart);                                            // ⑤
    return assembler.toView(saved, skus);                                     // ⑥
}
```

- ① An chưa có cookie `cart_id` nên tạo giỏ mới, lúc này mới nằm trong bộ nhớ. **Giỏ chỉ vào DB ở lần thêm đầu tiên thành công**, người chỉ xem hàng không sinh dòng rác. `CartFinder` là chỗ duy nhất quyết định giỏ nào là của ai ([mục 18](#18-đăng-nhập-thì-giỏ-đi-theo)).
- ② Hỏi `catalog` **một lần** cho cả món mới lẫn các món đang có: món mới có đang bán không, và dùng lại kết quả ở ⑥.
- ③ Hỏi `inventory`: hết sạch thì báo ngay, không đợi tới bước thanh toán.
- ④ Luật nằm trong domain, xem bước 3.
- ⑤ Lưu. ⑥ Ghép tên, ảnh, **giá hiện tại** để trả về. Giỏ trong DB không lưu giá.

**Thêm vào giỏ không giữ hàng**, chỉ đặt đơn mới giữ. Nếu giữ từ giỏ, ai đó bỏ 5 đôi vào giỏ rồi đi ngủ là chặn người khác mua.

### Bước 3 — Domain

📄 [Cart.java:62](../backend/src/main/java/com/strideshop/cart/domain/model/Cart.java#L62)

```java
public void addItem(UUID skuId, int quantity, Instant now) {
    if (quantity < 1) throw new IllegalArgumentException(…);
    put(new CartLine(skuId, Math.addExact(quantityOf(skuId), quantity)), now);
}
```

Đã có 2 đôi, thêm 2 đôi nữa thì thành **một dòng 4 đôi**, không phải hai dòng. `new CartLine(…)` tự kiểm giới hạn 5; vượt thì 409 `CART_LINE_LIMIT_EXCEEDED`. Kiểm ở constructor nghĩa là **không có cách nào tạo ra dòng giỏ 6 đôi**, dù gọi từ đâu.

### Bước 4 — Adapter lưu

📄 [CartPersistenceAdapter.java:35](../backend/src/main/java/com/strideshop/cart/infrastructure/adapter/CartPersistenceAdapter.java#L35)

```java
CartJpaEntity entity = carts.findById(cart.getId()).orElseGet(CartJpaEntity::new);  // ①
…
syncLines(cart.getLines(), entity.getLines());                                      // ②
return toDomain(carts.save(entity));                                                // ③
```

① Lấy entity đang có, hoặc tạo mới. ② Chỉ sửa dòng khác, thêm dòng thiếu, bỏ dòng thừa. ③ Đổi ngược ra `Cart`.

Bảng `cart.cart` có cột `version`. Hai tab sửa cùng lúc: tab sau lưu bằng `UPDATE … WHERE version = 7` nhưng version đã là 8, trúng 0 dòng, nhận 409. Không có cột này thì tab sau âm thầm xóa mất thay đổi của tab trước. Cách này gọi là **optimistic lock**.

**Database sau bước này**

| Bảng | Dữ liệu |
|---|---|
| `cart.cart` | 1 dòng, id = X |
| `cart.cart_line` | (X, size 42, **2**) |
| `inventory.stock_item` | **không đổi**: 10 \| 0 |

Controller trả thêm cookie `cart_id = X`, `HttpOnly` (JavaScript không đọc được), sống 30 ngày. Từ giờ trình duyệt tự gửi kèm, đó là cách server biết giỏ nào của An.

---

## 5. Xem, sửa, xóa giỏ

| Việc | Request | Service |
|---|---|---|
| Xem | `GET /api/v1/cart` | [CartQueryService.java:29](../backend/src/main/java/com/strideshop/cart/application/service/CartQueryService.java#L29) |
| Đổi số lượng | `PATCH /api/v1/cart/items/{skuId}` | [ChangeCartItemService.java:30](../backend/src/main/java/com/strideshop/cart/application/service/ChangeCartItemService.java#L30) |
| Xóa dòng | `DELETE /api/v1/cart/items/{skuId}` | [RemoveCartItemService.java:33](../backend/src/main/java/com/strideshop/cart/application/service/RemoveCartItemService.java#L33) |

Cùng một nhịp như mục 4: **đọc giỏ → gọi method của `Cart` → save → trả view**.

```java
cart.changeQuantity(command.skuId(), command.quantity(), Instant.now(clock));
return assembler.toView(carts.save(cart));
```

Ba chi tiết dễ bỏ qua:

1. `PATCH` là **đặt thành**, `POST` là **cộng thêm**. Gửi `PATCH quantity=2` hai lần vẫn là 2; gửi `POST quantity=2` hai lần là 4.
2. Sửa hoặc xóa SKU không có trong giỏ thì 404 `CartItemNotFoundException`, ví dụ tab khác vừa xóa dòng đó. Trang giỏ báo lỗi rồi tải lại giỏ.
3. Trang giỏ không optimistic như nút "Thêm": số lượng kéo theo tiền, đoán sai tiền thì khó chịu hơn chờ một chút.

---

## 6. Tính tiền

**An làm gì:** vào `/checkout`, xem tóm tắt đơn.
**Request:** `POST /api/v1/checkout/quote` với `{"shippingMethod": "STANDARD"}`. **Không có giá trong body.**

📄 [QuoteCheckoutService.java:42](../backend/src/main/java/com/strideshop/ordering/application/service/QuoteCheckoutService.java#L42)

```java
CartContentsView cart = cartQuery.contents(command.cartId());                      // ① module cart
List<CartItemView> items = cart.items();                                           //    kèm version của giỏ
if (items.isEmpty()) throw new CartEmptyException();                               //    409
Map<UUID, SkuSummaryView> skus = skuSummaries.findPublished(…);                    // ② module catalog
…                       // SKU không thấy trong map là đã ngừng bán → CartItemUnavailableException
PriceQuoteView price = pricing.quote(new QuotePriceCommand(…, isMember));          // ③ module pricing
```

① Giỏ có gì, ở phiên bản nào (dùng ở [mục 22](#22-giá-đổi-và-hai-tab-cùng-đặt)). ② Giá **bây giờ** là bao nhiêu. ③ Cộng lại, tính phí giao. `ordering` là người điều phối: hỏi ba module khác qua use case của họ, không đụng bảng của họ.

Phần tính là một chuỗi luật chạy lần lượt:

📄 [PriceCalculator.java:24](../backend/src/main/java/com/strideshop/pricing/domain/service/PriceCalculator.java#L24)

```java
List.of(new SubtotalRule(), new PromoCodeRule(), new ShippingRule(shipping))
//      2.400.000           − 0 (chưa có mã)     2.400.000 ≥ 2.000.000 → phí 0
```

Thứ tự quan trọng: phí giao xét trên số tiền **sau giảm giá**, nên phải đứng cuối.

**Vì sao client không gửi giá?** Ai cũng sửa được body bằng công cụ của trình duyệt. Nhận giá từ client là cho khách tự đặt giá. Hàm `quote` này được gọi **lại** lúc đặt đơn (mục 8), nên số An thấy ở đây chỉ để xem; số thu là số tính lúc đặt.

---

## 7. Chống đặt trùng

**Vấn đề:** An bấm "Đặt hàng", server tạo đơn xong, nhưng mạng rớt trước khi câu trả lời về tới nơi. An thấy lỗi, bấm lại. Không có gì chặn thì thành hai đơn.

**Ý tưởng:** mỗi *lượt đặt* có một mã (`Idempotency-Key`). Server nhớ mã nào đã xử lý và đã trả lời gì.

### Bước 1 — Trình duyệt sinh mã

📄 [idempotency-key.ts:47](../frontend/src/features/ordering/lib/idempotency-key.ts#L47)

```ts
const print = fingerprint(`${cartRevision}\n${body}`);             // ①
if (current?.fingerprint === print) return current.key;            // ② vẫn lượt cũ → mã cũ
const attempt = { key: crypto.randomUUID(), fingerprint: print };  // ③ lượt mới → mã mới
sessionStorage.setItem(STORAGE_KEY, JSON.stringify(attempt));
```

- ① "Cùng một lượt" nghĩa là **cùng nội dung form và cùng giỏ**. `cartRevision` là mã đổi mỗi khi An tự sửa giỏ (📄 [cart-revision.ts:26](../frontend/src/features/cart/lib/cart-revision.ts#L26)).
- ② Bấm lại sau khi mất mạng: không có gì đổi, gửi lại mã cũ.
- ③ Sửa địa chỉ hoặc sửa giỏ: mã mới.

Vì sao phải có `cartRevision`: body đặt đơn **không chứa giỏ**, server đọc giỏ qua cookie. Trước REV-03, mã chỉ theo body, nên An bị mất mạng, vào thêm một đôi rồi đặt lại thì server tưởng vẫn lượt cũ và trả kết quả của giỏ cũ.

### Bước 2 — Filter ở server giành mã

Filter đứng **trước** controller.

📄 [IdempotencyFilter.java:77](../backend/src/main/java/com/strideshop/common/web/idempotency/IdempotencyFilter.java#L77)

```java
if (!store.claim(key.get(), endpoint, hash, now, now.minus(RETENTION))) {            // ①
    answerFromStore(request, response, key.get(), endpoint, hash);                   // ②
    return;
}
process(new CachedBodyRequest(request, body), response, chain, key.get(), endpoint); // ③
```

① `claim` chạy câu SQL này (📄 [IdempotencyStore.java:29](../backend/src/main/java/com/strideshop/common/web/idempotency/IdempotencyStore.java#L29)):

```sql
INSERT INTO common.idempotency_key (idempotency_key, endpoint, request_hash, status, created_at)
VALUES (?, ?, ?, 'IN_PROGRESS', ?) ON CONFLICT DO NOTHING
```

Thêm được 1 dòng: mình là người đầu, sang ③. Thêm được 0 dòng: đã có người dùng mã này, sang ②. Hai request tới cùng một lúc thì khóa chính của bảng vẫn chỉ cho một bên thắng.

**Vì sao không `SELECT` xem có chưa rồi mới `INSERT`?** Hai request cùng `SELECT`, cùng thấy "chưa có", rồi cùng xử lý. Lỗi kiểu này tên là **check-then-act**; cách chữa là để database quyết bằng một câu duy nhất.

### Bước 3 — Người đến sau nhận gì (②)

| Tình huống | Trả về |
|---|---|
| Cùng mã, nội dung **khác** | 422 `IDEMPOTENCY_KEY_REUSED` |
| Cùng mã, lần đầu **chưa xong** | 409 `REQUEST_IN_PROGRESS` |
| Cùng mã, lần đầu **đã xong** | Đúng câu trả lời cũ, cả mã đơn lẫn cookie, kèm `Idempotent-Replayed: true` |

### Bước 4 — Người đầu tiên (③)

📄 [IdempotencyFilter.java:101](../backend/src/main/java/com/strideshop/common/web/idempotency/IdempotencyFilter.java#L101)

```java
chain.doFilter(request, captured);                // ① chạy controller, đặt đơn thật
if (status >= 500) release(key, endpoint);        // ② lỗi server: xóa mã, cho thử lại
else complete(key, endpoint, status, captured);   // ③ 2xx/4xx: lưu câu trả lời
captured.copyBodyToResponse();                    // ④ gửi cho khách
```

- ② 5xx là lỗi phía mình, thường là đơn đã rollback, nên phải cho làm lại.
- ③ 4xx cũng lưu: "hết hàng" là câu trả lời thật.
- Với đơn đặt thành công, ③ **không còn gì để làm**: câu trả lời đã được lưu ở bước cuối của transaction đặt đơn (mục 8, bước 9), cùng commit với đơn. `complete` và `release` chỉ đụng tới mã còn `IN_PROGRESS`.

**Vì sao phải lưu cùng commit với đơn?** Trước EVT-01, đơn commit xong rồi mới lưu ở ③. App chết đúng giữa hai việc thì mã kẹt ở `IN_PROGRESS`: An gửi lại chỉ nhận 409 suốt 24 giờ, không biết mã đơn của mình (TD-14). Giờ đơn có thì câu trả lời cũng có.

---

## 8. Đặt đơn COD

**An làm gì:** chọn "Khi nhận hàng", bấm "Đặt hàng".
**Request:** `POST /api/v1/checkout/orders`, header `Idempotency-Key`, body có email, địa chỉ, `paymentMethod: COD`.

```
IdempotencyFilter (mục 7)
 └► CheckoutController.placeOrder
     └► PlaceOrderService.place         KHÔNG có transaction: lo đơn cũ của giỏ (mục 14)
         └► OrderPlacer.place           ══ TRANSACTION BẮT ĐẦU ══
             1. quote       tính lại tiền
             2. (đóng đơn cũ, nếu có)
             3. chụp lại giá, tên
             4. Order.place tạo đơn
             5. reserve     giữ hàng     kho 10 | 2
             6. save        INSERT đơn
             7. commit      bán thật     kho  8 | 0
             8. phát event  ghi vào bảng outbox
             9. lưu câu trả lời cho mã ở mục 7
                                        ══ COMMIT ══
                                         └► thread khác: đọc outbox, trừ hàng đã đặt khỏi giỏ, gửi xác nhận, cộng số bán
```

**Vì sao tách `PlaceOrderService` và `OrderPlacer`?** Lo đơn cũ có thể phải gọi Stripe, mà gọi Stripe thì không được nằm trong transaction. `@Transactional` của Spring chỉ có tác dụng khi gọi **từ bean khác** vào, nên phần có transaction phải là một class riêng.

An không có đơn cũ nên đi thẳng vào 📄 [OrderPlacer.java:98](../backend/src/main/java/com/strideshop/ordering/application/service/OrderPlacer.java#L98).

### Bước 1–3 — Tính lại tiền và chụp lại

```java
CheckoutQuoteView quote =
        quoteCheckout.quote(new QuoteCheckoutCommand(command.customerId(), command.cartId(), command.shippingMethod()));
List<OrderLine> lines = quote.lines().stream().map(line -> toOrderLine(line, currency)).toList();
```

`OrderLine` chép **tên, màu, size, ảnh, đơn giá** vào đơn, không chỉ lưu `skuId`. Tháng sau giá lên 1.500.000 thì đơn của An vẫn phải hiện 1.200.000.

### Bước 4 — Tạo đơn

📄 [Order.java:143](../backend/src/main/java/com/strideshop/ordering/domain/model/Order.java#L143)

```java
if (!linesTotal.equals(charges.subtotal())) throw new OrderTotalMismatchException(…);  // ①
Order order = Order.builder()….status(OrderStatus.PENDING_PAYMENT).build();            // ②
order.registerEvent(OrderPlacedEvent.of(…));                                           // ③
if (paymentMethod == PaymentMethod.COD)
    order.transitionTo(OrderStatus.CONFIRMED_COD, now, "cash on delivery");            // ④
```

- ① Đơn tự kiểm: tổng các dòng phải bằng tiền hàng. Sai là lỗi lập trình, thà không có đơn.
- ② Đơn nào cũng bắt đầu ở "chờ trả tiền".
- ③ Ghi vào sổ của đơn: "đã có chuyện đặt đơn". **Chưa ai biết**, đây chỉ là một danh sách trong bộ nhớ.
- ④ COD chuyển tiếp ngay sang "đã xác nhận".

`transitionTo` là cửa duy nhất để đổi trạng thái (📄 [Order.java:311](../backend/src/main/java/com/strideshop/ordering/domain/model/Order.java#L311), bảng được phép ở [OrderStatus.java:23](../backend/src/main/java/com/strideshop/ordering/domain/model/OrderStatus.java#L23)):

```java
if (!status.canTransitionTo(target)) throw new InvalidOrderTransitionException(status, target);
history.add(new StatusChange(status, target, now, note));
status = target;
```

Đơn `EXPIRED` mà gọi `markPaid` thì bị chặn tại đây, dù code phía ngoài viết sai. Không có `setStatus` công khai.

### Bước 5 — Giữ hàng, phần quan trọng nhất

📄 [ReserveStockService.java:49](../backend/src/main/java/com/strideshop/inventory/application/service/ReserveStockService.java#L49)

```java
Reservation hold = Reservation.create(orderId, lines, now, DEFAULT_TTL);          // ① hạn 15 phút
for (ReservationLine line : hold.getLines()) {
    if (!reservations.tryReserve(line.skuId(), line.quantity(), orderId)) {       // ②
        shortages.add(new Shortage(line.skuId(), line.quantity(), available));    // ③
    }
}
if (!shortages.isEmpty()) throw new StockShortageException(shortages);            // ④
reservationRepository.save(hold);                                                 // ⑤
```

② `tryReserve` chạy câu SQL này (📄 [StockReservationJdbcAdapter.java:24](../backend/src/main/java/com/strideshop/inventory/infrastructure/adapter/StockReservationJdbcAdapter.java#L24)):

```sql
UPDATE inventory.stock_item
SET reserved = reserved + :qty, version = version + 1
WHERE sku_id = :skuId AND on_hand - reserved >= :qty
```

**Kiểm và giữ nằm trong một câu.** Trúng 1 dòng là giữ được, 0 dòng là thiếu.

Thử với **đôi cuối cùng**: An và Bình mỗi người mua 1 đôi, bấm cùng lúc, kho `1 | 0`:

| Thời điểm | An | Bình |
|---|---|---|
| 1 | `UPDATE`: 1 − 0 ≥ 1 ✔, khóa dòng, kho `1 \| 1` | |
| 2 | | `UPDATE` cùng dòng: **đứng chờ** An |
| 3 | commit, nhả khóa | |
| 4 | | chạy tiếp, **kiểm lại**: 1 − 1 ≥ 1 ✘ → 0 dòng → báo hết hàng |

Viết theo kiểu "đọc số còn lại vào Java, `if` đủ thì ghi" thì cả hai cùng đọc được "còn 1" và cùng bán.

Các số còn lại:

- ① `Reservation` tự gộp dòng trùng và **sắp SKU theo thứ tự**, cả khi đọc lại từ DB, nên lúc bán và nhả cũng đi đúng thứ tự này. An mua {A, B}, Bình mua {B, A}. Không sắp thì An giữ A chờ B, Bình giữ B chờ A, chờ nhau mãi (**deadlock**). Ai cũng khóa A trước thì không xảy ra.
- ③ Thiếu một dòng vẫn thử hết để báo **mọi** dòng thiếu một lượt.
- ④ Ném lỗi thì cả transaction rollback, kể cả những dòng đã giữ được. Vì vậy không cần viết code "trả lại hàng". Khách nhận 409 `INSUFFICIENT_STOCK` kèm danh sách, trang giỏ đánh dấu dòng thiếu.

### Bước 6–7 — Lưu đơn, bán thật

```java
Order saved = orders.save(order);
if (cashOnDelivery) commitReservation.commit(saved.getId());
else openPayment.open(…);                       // thẻ: mục 9
```

Giữ hàng **trước** khi lưu đơn: lúc hết hàng thì khỏi tốn một lần ghi đơn vô ích.

COD không phải chờ tiền nên bán luôn: `on_hand` và `reserved` cùng trừ 2. Mỗi lần giữ, bán, nhả đều thêm một dòng ở `inventory.inventory_movement`, để sau này giải thích được vì sao kho còn 8.

### Bước 8 — Commit xong mới làm việc phụ

```java
events.publishAll(order.pullDomainEvents());
```

Câu này **chưa làm** việc phụ nào. Nó ghi một dòng "đơn vừa được đặt" vào bảng `common.outbox_event`, trong cùng transaction với đơn. Giống để lại giấy nhắn trong hồ sơ đơn: có đơn thì có giấy, đơn rollback thì giấy cũng mất.

Commit xong, một thread khác đọc giấy và giao cho từng người nhận. 📄 [OutboxRelay.java](../backend/src/main/java/com/strideshop/common/messaging/outbox/OutboxRelay.java), rút gọn:

```java
transaction.execute(status -> {
    event = store.lockNextDue(now);          // ① khóa một dòng, FOR UPDATE SKIP LOCKED
    for (to : subscriptions.of(event.type()))
        delivery.deliver(to, event);         // ② mỗi bên nhận một transaction riêng
    store.markPublished(event.id(), now);    // ③ xong hết mới đánh dấu
});
```

Ba người nhận, mỗi người một việc: [PurchasedItemsConsumer](../backend/src/main/java/com/strideshop/ordering/infrastructure/event/PurchasedItemsConsumer.java) trừ hàng khỏi giỏ, [OrderConfirmationConsumer](../backend/src/main/java/com/strideshop/ordering/infrastructure/event/OrderConfirmationConsumer.java) gửi xác nhận, [SalesCountConsumer](../backend/src/main/java/com/strideshop/ordering/infrastructure/event/SalesCountConsumer.java) cộng số đôi vào `catalog.colorway.sold_count` để sắp theo "Bán chạy" (đơn đã bán mà bị hủy thì trừ lại). Người này lỗi thì người kia vẫn xong.

**Vì sao là "ít nhất một lần"?** Nhìn thứ tự ② rồi ③. App có thể chết ở giữa: việc đã làm mà chưa đánh dấu. Bật lại, dòng vẫn còn đó nên được giao **lần nữa**. Đổi thành ③ trước ② thì chết ở giữa là **mất việc**. Phải chọn một trong hai, và làm thừa thì chữa được, mất thì không.

**Chữa phần thừa.** 📄 [EventDelivery.java](../backend/src/main/java/com/strideshop/common/messaging/outbox/EventDelivery.java):

```java
@Transactional(propagation = REQUIRES_NEW)
public void deliver(Subscription to, DomainEvent event) {
    if (store.markProcessed(to.consumer(), event.eventId(), now)) {  // INSERT … ON CONFLICT DO NOTHING
        to.handler().accept(event);
    }
}
```

Dấu "đã xử lý" và việc trừ giỏ cùng commit. Giao lần hai, câu `INSERT` không thêm được dòng nào nên bỏ qua: giỏ chỉ bị trừ một lần. Email thì không cứu được kiểu này, vì thư đã gửi không rollback được; hiếm khi khách nhận hai thư giống nhau, và chấp nhận điều đó.

**Trước EVT-01** việc phụ chạy `@Async` trong bộ nhớ: app tắt đúng lúc đó là mất, không ai biết (TD-02).

**Vì sao trừ đúng số lượng chứ không xóa cả giỏ?** An đặt 2 đôi rồi thêm ngay 1 đôi khác, việc này lại chạy sau đó một chút. Xóa cả giỏ là mất luôn đôi vừa thêm (TD-17).

**Vì sao việc này không nằm luôn trong transaction đặt đơn?** Sửa giỏ lỗi (ví dụ tab khác đang sửa giỏ) mà làm hỏng đơn thì vô lý: đơn là việc chính, dọn giỏ là việc phụ. Còn giữ hàng phải nằm trong, vì có đơn mà không có hàng là sai.

**Lỗi treo server trước REV-03.** App có 10 kết nối DB. Trước đây bước sau commit chạy **cùng thread** với đơn, lúc thread đó còn cầm kết nối của đơn mà lại xin kết nối thứ hai để sửa giỏ:

```
10 đơn cùng lúc → cả 10 kết nối đều đang bị cầm
                → mỗi đơn lại xin thêm 1 kết nối nữa
                → không ai trả, vì ai cũng đang chờ → đứng 30 giây rồi lỗi
```

Giờ việc phụ chạy ở thread khác nên thread của đơn trả kết nối ngay. Giao một sự kiện cần **hai** kết nối (① giữ một, ② mở một), nên mỗi máy chủ chỉ cho **một lượt giao** chạy một lúc: nhiều nhất hai kết nối, không bao giờ chiếm hết pool. Test 50 người đặt cùng lúc (📄 [CheckoutConcurrencyIT.java:200](../backend/src/test/java/com/strideshop/ordering/infrastructure/restapi/CheckoutConcurrencyIT.java#L200)): code cũ đỏ, code mới xanh.

**Database sau khi An đặt COD**

| Bảng | Trước | Sau |
|---|---|---|
| `ordering.orders` | chưa có | `SS-2026-000123`, `CONFIRMED_COD`, 2.400.000 |
| `ordering.order_line` | chưa có | Evo Runner 42 × 2, giá 1.200.000 (bản chụp) |
| `inventory.stock_item` | 10 \| 0 | **8 \| 0** |
| `inventory.reservation` | chưa có | `COMMITTED` |
| `inventory.inventory_movement` | chưa có | `RESERVE` (0, +2), `COMMIT` (−2, −2) |
| `common.idempotency_key` | chưa có | `DONE`, kèm câu trả lời |
| `common.outbox_event` | chưa có | `OrderPlacedEvent`, có `published_at` ngay sau khi đơn commit |
| `common.processed_event` | chưa có | 3 dòng: `cart-cleanup`, `order-confirmation`, `sales-count` |
| `cart.cart_line` | 2 đôi | **trống**, ngay sau khi đơn commit |
| `catalog.colorway.sold_count` | 40 | **42**, ngay sau khi đơn commit |

---

## 9. Đặt đơn thẻ

Cùng request, cùng `OrderPlacer`, khác ba chỗ:

| | COD | Thẻ |
|---|---|---|
| Trạng thái đơn | `CONFIRMED_COD` | `PENDING_PAYMENT` |
| Bước 7 | Bán thật, kho 8 \| 0 | Tạo dòng `payment.payment` trạng thái `AWAITING`, kho **10 \| 2** |
| Giỏ | Xóa | **Giữ nguyên** |

- Kho `10 | 2`: 2 đôi vẫn trong kho nhưng đã hứa cho An **15 phút**. Người khác chỉ mua được 8.
- Giỏ giữ nguyên vì An có thể không trả. Trả xong mới xóa.
- **Chưa hề gọi Stripe.** Đặt đơn và giữ hàng chỉ cần DB của mình; Stripe sập thì đơn vẫn đặt được.

Sau bước này frontend chuyển An sang `/checkout/payment/SS-2026-000123`.

---

## 10. Mở ô nhập thẻ

**Request:** `POST /api/v1/checkout/orders/SS-2026-000123/payment`, kèm cookie `order_access`.

**Từ cần biết:** *PaymentIntent* là "một lần định thu tiền" bên Stripe, mã `pi_…`. Dự án gọi nó là một **lần thử** (`PaymentAttempt`). `clientSecret` là chìa khóa để trình duyệt của An gửi số thẻ **thẳng cho Stripe**. Server của mình không bao giờ thấy số thẻ.

### Bước 1 — Có quyền không, đơn còn trả được không

📄 [StartCardPaymentService.java:29](../backend/src/main/java/com/strideshop/ordering/application/service/StartCardPaymentService.java#L29)

```java
Order order = access.open(orderNumber, accessToken);        // sai cookie → 404 (mục 12)
if (order.getPaymentMethod() != PaymentMethod.CARD || order.getStatus() != OrderStatus.PENDING_PAYMENT)
    throw new OrderNotPayableException(…);                  // 409
return startPaymentAttempt.start(order.getId());            // sang module payment
```

### Bước 2 — Dùng lại lần thử cũ, hoặc tạo mới

📄 [StartPaymentAttemptService.java:62](../backend/src/main/java/com/strideshop/payment/application/service/StartPaymentAttemptService.java#L62)

```java
if (!payment.isAcceptingAttempts()) throw new PaymentClosedException(…);
List<PaymentAttempt> open = payment.openAttempts();
if (!open.isEmpty()) return …resumeAttempt(…, open.getFirst().getProviderRef());    // ①
ProviderAttemptView created = provider.createAttempt(new ProviderAttemptRequest(    // ②
        payment.getId() + "-" + payment.nextAttemptPosition(), …));                 // ③
Recorded recorded = record(orderId, created);                                       // ④
if (!recorded.accepting()) {                                                        // ⑤
    cancelLateAttempt(…);
    throw new PaymentClosedException(…);
}
```

- ① An tải lại trang: đã có lần thử mở thì hỏi Stripe lấy lại `clientSecret` của nó, không tạo mới.
- ② Gọi Stripe, **không có transaction nào đang mở**.
- ③ Stripe cũng có idempotency key. Mã là `<id thanh toán>-1`. Hai tab cùng mở thì Stripe nhận cùng mã hai lần và trả **cùng một** PaymentIntent.
- ④ Lúc này mới mở một transaction ngắn để ghi lần thử.
- ⑤ Trong lúc chờ Stripe, job hết hạn có thể vừa đóng đơn. Khi đó hủy ngay PaymentIntent vừa tạo để An không trả tiền cho đơn đã chết.

Class này cố ý **không có** `@Transactional`: phần ghi nằm ở `PaymentRecorder`.

Stripe không trả lời thì server trả 503, trang nhập thẻ hiện nút thử lại. Đơn vẫn còn, hàng vẫn giữ.

---

## 11. Stripe báo đã thu tiền

An nhập thẻ, Stripe trừ tiền. Làm sao server biết? **Stripe gọi ngược về server của mình**, gọi là *webhook*. Không thể tin trình duyệt báo "em trả rồi": ai cũng giả được, và An có thể đóng tab ngay sau khi trả.

**Request (do Stripe gửi):** `POST /api/v1/webhooks/stripe`.

### Bước 1 — Có đúng là Stripe không

📄 [StripeWebhookVerifier.java:54](../backend/src/main/java/com/strideshop/payment/infrastructure/restapi/StripeWebhookVerifier.java#L54)

```java
event = Webhook.constructEvent(payload, signatureHeader, secret, toleranceSeconds);
```

Địa chỉ webhook là công khai, ai cũng gọi được. Stripe ký nội dung bằng một bí mật chỉ hai bên biết; sai chữ ký thì 400 và **không đụng DB**. Chữ ký quá 5 phút cũng bị từ chối, để ai lấy được gói tin cũ cũng không gửi lại được.

### Bước 2 — Ghi nhận, trong một transaction

📄 [PaymentRecorder.java:89](../backend/src/main/java/com/strideshop/payment/application/service/PaymentRecorder.java#L89)

```java
@Transactional
public PaymentConfirmation confirm(String providerRef, ProviderEventCommand event) {
    Payment payment = byRef(providerRef);                                             // ①
    if (event != null && payment.isAcceptingAttempts()
            && !processedEvents.markProcessed(event.eventId(), event.eventType(), now)) {  // ②
        return PaymentConfirmation.ALREADY_CONFIRMED;
    }
    PaymentConfirmation confirmation = payment.confirm(providerRef, now);             // ③
    if (confirmation != ALREADY_CONFIRMED) payments.save(payment);
    events.publishAll(payment.pullDomainEvents());                                    // ④
    return confirmation;
}
```

- ① Tìm theo `pi_…`. Không thấy thì lỗi 500, Stripe sẽ gửi lại sau.
- ② Stripe có thể gửi **cùng một sự kiện nhiều lần**. `markProcessed` là `INSERT … ON CONFLICT DO NOTHING` vào `payment.processed_provider_event`: 0 dòng là đã xử lý rồi. Cùng mẹo với mục 7.
- ③ Thanh toán `AWAITING` → `PAID`. Nếu đã đóng thì trả `REFUND_REQUIRED` (mục 15).
- ④ Phát `PaymentSucceededEvent`.

### Bước 3 — Đơn thành PAID, bán hàng thật, cùng transaction

📄 [PaymentEventsListener.java:23](../backend/src/main/java/com/strideshop/ordering/infrastructure/event/PaymentEventsListener.java#L23) → [MarkOrderPaidService.java:41](../backend/src/main/java/com/strideshop/ordering/application/service/MarkOrderPaidService.java#L41)

```java
@EventListener                                      // KHÔNG phải AFTER_COMMIT
public void onSucceeded(PaymentSucceededEvent event) {
    markOrderPaid.markPaid(event.orderId(), event.providerRef());
}

@Transactional(propagation = Propagation.MANDATORY)
public void markPaid(UUID orderId, String paymentRef) {
    …
    if (order.getStatus() != OrderStatus.PENDING_PAYMENT) throw new IllegalStateException(…);
    order.markPaid(paymentRef, Instant.now(clock)); // PENDING_PAYMENT → PAID
    commitReservation.commit(order.getId());        // kho 10|2 → 8|0
    orders.save(order);
    events.publishAll(order.pullDomainEvents());    // OrderPaidEvent → sau commit: trừ hàng khỏi giỏ, gửi xác nhận
}
```

**Hai loại listener, chỗ dễ lẫn nhất trong dự án:**

| | `PaymentEventsListener` | `PurchasedItemsConsumer` |
|---|---|---|
| Kiểu | `@EventListener` | `EventConsumer`, qua outbox |
| Chạy khi | Ngay lập tức, trong cùng transaction | Sau commit, thread khác |
| Nếu nó lỗi | **Hủy hết**, thanh toán cũng rollback | Đơn vẫn nguyên, việc này được gọi lại |
| Dùng cho | Việc phải đúng cùng nhau: tiền, đơn, kho | Việc phụ: trừ hàng khỏi giỏ, gửi xác nhận |

**Vì sao `payment` phát event thay vì gọi thẳng `ordering`?** `ordering` đã gọi `payment` rồi. `payment` gọi ngược lại thì hai module phụ thuộc vòng; `ArchitectureTest` chặn điều đó.

Kết quả: không có chuyện thanh toán `PAID` mà đơn vẫn chờ, vì tiền, đơn, kho cùng commit hoặc cùng không.

### Bước 4 — Trang của An

Trang xác nhận hỏi `GET /api/v1/checkout/orders/{mã đơn}` mỗi 2 giây, tối đa 30 giây, tới khi thấy `PAID`. Webhook thường tới trong vài giây.

Thẻ bị từ chối thì Stripe gửi `payment_intent.payment_failed`: server chỉ ghi log, PaymentIntent vẫn mở, An thử thẻ khác ngay trên trang đó.

---

## 12. Khách xem lại đơn, không cần đăng nhập

**Vấn đề:** mã đơn `SS-2026-000123` đoán được. Chỉ cần mã là xem được thì ai cũng đọc được địa chỉ của An.

Lúc đặt đơn:

```java
String token = SecretTokens.newToken();                // 32 byte ngẫu nhiên → cookie order_access
order.grantGuestAccess(SecretTokens.hash(token));      // DB chỉ lưu bản băm SHA-256
```

Lúc xem: 📄 [OrderAccess.java:38](../backend/src/main/java/com/strideshop/ordering/application/service/OrderAccess.java#L38) · [Order.java:295](../backend/src/main/java/com/strideshop/ordering/domain/model/Order.java#L295)

```java
return parse(orderNumber)
        .flatMap(orders::findByNumber)
        .filter(order -> mayOpen(order, viewer))      // chủ đơn, hoặc đúng token của đơn guest
        .orElseThrow(() -> new OrderNotFoundException(orderNumber));
```

1. Cần **cả** mã đơn lẫn cookie, trong vòng 1 giờ.
2. Không có đơn, sai cookie, hết giờ: **cùng một câu 404**. Trả 403 là thừa nhận "đơn này có thật".
3. DB chỉ giữ bản băm: lộ database cũng không dựng lại được cookie.
4. `isViewableWith` so sánh bằng `MessageDigest.isEqual`, thời gian chạy không phụ thuộc sai ở ký tự nào, nên không đoán dần từng ký tự được.

**Đặt lúc đã đăng nhập thì sao?** (ORD-08) Đơn ghi `customer_id` và **không có cookie**: `isPlacedBy` so tài khoản trong access token với chủ đơn. Không cấp cookie vì cookie sống 1 giờ kể cả sau khi đăng xuất, người sau trên máy chung sẽ mở được đơn có địa chỉ nhà. `GET /orders/{mã}` dùng lại đúng chỗ kiểm này. Đơn Lan đặt **trước** khi có tài khoản không tự về tài khoản: email trên đơn là gõ tay, chưa ai xác nhận đó là email của Lan (BD-15).

**Trên trình duyệt** (WEB-13): `/account/orders` liệt kê đơn của tài khoản, mới nhất trước, bấm vào là `/account/orders/{mã}` với trạng thái, lịch sử, địa chỉ, tiền. Hai lớp chặn người chưa đăng nhập: 📄 [proxy.ts](../frontend/src/proxy.ts) xem cookie `signed_in` **trước khi tải trang** và chuyển sang `/login?next=…`; `AccountGate` bắt trường hợp cookie còn mà phiên đã hết (hoặc hết phiên lúc đang xem) thì ẩn trang và cũng về đăng nhập. Cả hai chỉ là giao diện: quyền thật vẫn do `isPlacedBy` ở server quyết, mở đơn người khác là 404. Hai trang luôn tải lại khi mở (`staleTime: 0`), vì đơn đổi trạng thái ở nơi khác: nhân viên vừa đóng gói, job vừa hoàn tiền.

---

## 13. Đơn thẻ quá 15 phút không trả

An đặt đơn thẻ rồi bỏ đi. 2 đôi đang bị giữ phải được nhả.

**Ai chạy:** 📄 [ReservationExpiryJob.java:43](../backend/src/main/java/com/strideshop/ordering/infrastructure/scheduler/ReservationExpiryJob.java#L43), mỗi phút. `@SchedulerLock` (ShedLock) bảo đảm có nhiều máy chủ thì mỗi lượt chỉ một máy làm.

📄 [ExpireOverdueOrdersService.java:45](../backend/src/main/java/com/strideshop/ordering/application/service/ExpireOverdueOrdersService.java#L45)

```java
List<UUID> orderIds = overdueHolds.overdueOrderIds(now, limit);    // ① tối đa 50 đơn quá hạn
for (UUID orderId : orderIds) {
    try {
        switch (expireOne(orderId, now)) { … }
    } catch (RuntimeException e) {                                 // ② một đơn lỗi không chặn các đơn kia
        failed++;
        deferQuietly(orderId, now);
    }
}
```

### Bước 1 — Hỏi Stripe trước khi nhả

Không được nhả ngay: An có thể **vừa trả xong** mà webhook chưa tới.

📄 [SettlePaymentService.java:73](../backend/src/main/java/com/strideshop/payment/application/service/SettlePaymentService.java#L73)

```java
status = provider.status(orderNumber, ref);             // hỏi Stripe
if (status == ProviderPaymentStatus.OPEN)
    status = provider.cancel(orderNumber, ref);         // chưa trả → hủy để không trả được nữa
```

| Stripe nói | Kết quả | Việc tiếp theo |
|---|---|---|
| Đã hủy | `CLOSABLE` | Đóng đơn, nhả hàng |
| **Đã thu tiền** | `PAID` | Ghi nhận như webhook: đơn `PAID` |
| Đang xử lý, hoặc Stripe không trả lời | `UNDECIDED` | Không đụng gì, 5 phút sau xem lại |

Luật ở đây: **chỉ cho đơn hết hạn khi chắc chắn tiền không thể về nữa.** Không chắc thì chờ.

### Bước 2 — Đóng đơn, trong một transaction

📄 [PendingOrderCloser.java:102](../backend/src/main/java/com/strideshop/ordering/application/service/PendingOrderCloser.java#L102)

```java
if (order.getStatus() != OrderStatus.PENDING_PAYMENT) return …;   // ① kiểm lại
lockStock.lock(/* mọi SKU của đơn */);                            // ② khóa kho trước, xem mục 14
PaymentClosing payment = closePayment.close(order.getId());       // ③ thanh toán AWAITING → CLOSED
if (payment != PaymentClosing.CLOSED) return …;                   //    vừa được trả, hoặc khách vừa mở lần thử mới
releaseReservation.release(order.getId());                        // ④ kho 10|2 → 10|0
transition.accept(order);                                         // ⑤ đơn → EXPIRED
orders.save(order);
```

Vì sao ① kiểm lại điều vừa biết? Giữa lúc hỏi Stripe và lúc mở transaction có một khoảng trống, webhook có thể chen vào. Quy tắc chung: **mọi điều biết được ở ngoài transaction đều có thể đã cũ khi vào trong.** Nếu cả hai vẫn lọt qua cùng lúc thì cột `version` làm bên lưu sau thất bại và rollback.

---

## 14. Đặt lại từ cùng giỏ

An đặt đơn thẻ, chưa trả, bấm quay lại, đổi địa chỉ rồi đặt lần nữa. Giỏ vẫn còn (mục 9). Không xử lý thì kho giữ 4 đôi cho một người mua 2.

**Luật:** mỗi giỏ chỉ một đơn chờ trả. Đơn mới thay đơn cũ.

📄 [PlaceOrderService.java:38](../backend/src/main/java/com/strideshop/ordering/application/service/PlaceOrderService.java#L38)

```java
for (Order previous : orders.findPendingByCartId(command.cartId())) {
    switch (settlePayment.settle(previous.getId())) {                         // cùng hàm hỏi Stripe ở mục 13
        case CLOSABLE  -> superseded.add(previous.getId());
        case PAID      -> throw new PreviousOrderPaidException(…);            // đã trả đơn cũ rồi
        case UNDECIDED -> throw new PreviousOrderPaymentPendingException(…);  // chưa biết, thử lại sau
    }
}
return placer.place(command, superseded);
```

Rồi trong transaction của `OrderPlacer`:

```java
lockStock.lock(skusOf(quote, superseded));                      // ①
superseded.forEach(orderId -> closer.supersede(orderId, now));  // ② đơn cũ CANCELLED, nhả 2 đôi
…                                                               // ③ giữ 2 đôi cho đơn mới
```

- ② đứng trước ③: kho chỉ có đúng 2 đôi thì đơn mới vẫn giữ được, nhờ đơn cũ vừa nhả.
- Đơn mới thiếu hàng: rollback cả ②, đơn cũ vẫn ở trạng thái chờ như trước.
- ① Nhả rồi giữ là hai lượt khóa, nối lại thì không còn đúng thứ tự SKU, có thể deadlock. Nên khóa trước tất cả SKU của cả hai đơn theo thứ tự.

**Deadlock lọt tới tận REV-06.** An hủy đơn chờ ở tab 1, đúng lúc đặt lại cùng giỏ ở tab 2. Cả hai đều phải đóng **cùng một đơn cũ**, nhưng trước đây khóa ngược chiều nhau:

```
Tab 1 (hủy):     khóa thanh toán cũ, chờ dòng kho
Tab 2 (đặt lại): khóa dòng kho (①),  chờ thanh toán cũ
```

PostgreSQL hủy một bên và An nhận lỗi 500. Nhìn riêng từng đường thì đường nào cũng khóa SKU đúng thứ tự; lỗi chỉ hiện ra khi đặt hai đường cạnh nhau. Cách chữa là dòng ② ở mục 13: đường đóng đơn cũng khóa **kho trước, thanh toán sau**. Test `OrderCancellationIT.Races.cancelWhileTheCartIsPlacedAgain_doesNotDeadlock` đỏ nếu bỏ dòng đó. Bảng đủ các đường ở [05 §5](05-database-design.md#5-concurrency-cho-tồn-kho-trái-tim-của-hệ-thống).

**Hai tab cùng đặt một lúc thì sao?** Cả hai cùng thấy "chưa có đơn chờ", cùng định tạo đơn. Chốt cuối nằm ở database: `uk_orders_pending_cart` là index UNIQUE trên `cart_id` của các đơn đang chờ. Tab chậm nhận 409 `CHECKOUT_IN_PROGRESS`.

---

## 15. Tiền về muộn

Đơn đã `EXPIRED`, hàng có thể đã bán cho người khác, rồi Stripe mới báo thu được tiền. Hiếm, vì mục 13 đã hủy PaymentIntent trước, nhưng vẫn phải có đường xử lý.

📄 [Payment.java:168](../backend/src/main/java/com/strideshop/payment/domain/model/Payment.java#L168)

```java
if (status != PaymentStatus.AWAITING) return PaymentConfirmation.REFUND_REQUIRED;
```

📄 [HandleProviderEventService.java:33](../backend/src/main/java/com/strideshop/payment/application/service/HandleProviderEventService.java#L33) → [LatePaymentRefunder.java:26](../backend/src/main/java/com/strideshop/payment/application/service/LatePaymentRefunder.java#L26)

```java
if (recorder.confirm(command.providerRef(), command)                     // transaction 1
        == PaymentConfirmation.REFUND_REQUIRED)
    refunder.refund(command.providerRef());

// bên trong refunder:
providers.forAttempt(attempt).refund(payment.getOrderNumber(), providerRef);   // gọi Stripe, ngoài transaction
recorder.refunded(providerRef);                                                // transaction 2
```

**Không mở lại đơn, hoàn toàn bộ tiền.** Hàng có thể không còn; mở lại là hứa điều chưa chắc làm được.

Gọi Stripe hoàn tiền bị lỗi thì sao? Webhook trả lỗi, Stripe gửi lại sau. Vì vậy ở `confirm`, trường hợp này **cố ý không** ghi "đã xử lý sự kiện": ghi rồi thì lần gửi lại bị bỏ qua và tiền không được hoàn. Trạng thái `REFUNDED` của lần thử chặn việc hoàn hai lần.

---

## 16. Hai việc xảy ra cùng lúc thì sao

| Tình huống | Cái gì chặn | Kết quả |
|---|---|---|
| Hai người mua đôi cuối | `UPDATE … WHERE on_hand - reserved >= qty` | Một người mua được, người kia 409 |
| An bấm "Đặt hàng" hai lần | Khóa chính `common.idempotency_key` | Một đơn |
| Hai tab cùng giỏ, đều đặt thẻ | Index UNIQUE `uk_orders_pending_cart` | Một đơn chờ, tab kia 409 |
| Stripe gửi trùng sự kiện | Khóa chính `payment.processed_provider_event` | Xử lý một lần |
| Webhook và job hết hạn cùng đụng một đơn | Cột `version` của đơn và thanh toán | Một bên thắng, bên kia rollback rồi thử lại sau |
| Hai đơn mua {A, B} và {B, A} | Luôn khóa SKU theo thứ tự | Xếp hàng, không deadlock |
| Hủy đơn chờ ở tab này, đặt lại cùng giỏ ở tab kia | Cả hai khóa kho trước, thanh toán sau | Xếp hàng; đơn cũ đóng một lần |
| Hai tab sửa cùng giỏ | Cột `version` của giỏ | Tab sau 409, tải lại giỏ |
| Nhiều máy chủ cùng tới giờ chạy job | ShedLock, bảng `common.shedlock` | Một máy chạy |
| Hai tab cùng đổi một refresh token | Khóa dòng `identity.refresh_token` | Một tab được token mới, tab kia 409 rồi thử lại |
| Số đơn cùng lúc nhiều hơn số kết nối DB | Việc phụ chạy ở thread khác, mỗi máy chủ một lượt giao | Xếp hàng rồi qua hết |
| An bấm hủy hai lần, hoặc hủy đúng lúc nhân viên bấm "đóng gói" | Lưu đơn là bước ghi đầu tiên + cột `version` của đơn (mục 19) | Một bên thắng; bên kia 409, chưa đụng kho hay tiền |
| Lần hoàn ngay sau khi hủy và job hoàn tiền chạy chồng nhau | Idempotency key `refund-<PaymentIntent>` của Stripe | Tiền về thẻ một lần |

Nhìn cột giữa: gần như mọi dòng đều do **database** quyết định, không phải một câu `if` trong Java. Câu `if` chỉ đúng khi chạy một mình; database đúng cả khi đông người.

### Tự kiểm tra

1. Vì sao `PlaceOrderService` không có `@Transactional` còn `OrderPlacer` thì có?
2. Đổi `PurchasedItemsConsumer` thành `@EventListener` thường, rồi sửa giỏ bị lỗi: chuyện gì xảy ra với đơn?
3. Đổi `PaymentEventsListener` thành `AFTER_COMMIT` thì có thể sinh ra dữ liệu sai nào?
4. An trả tiền ở giây 899, job chạy ở giây 901, webhook tới ở giây 905. Kể lại từng bước.
5. Câu `UPDATE` giữ hàng mà bỏ `AND on_hand - reserved >= :qty` thì hỏng ở đâu?
6. Ghi `published_at` **trước** khi gọi bên nhận thì hỏng ở đâu? Ghi sau thì vì sao giỏ vẫn không bị trừ hai lần?

<details><summary>Gợi ý trả lời</summary>

1. Nó có thể phải gọi Stripe cho đơn cũ; gọi mạng không được nằm trong transaction.
2. Lỗi bay ra trong transaction đặt đơn nên đơn bị rollback: khách mất đơn chỉ vì không xóa được giỏ.
3. Thanh toán `PAID` đã commit nhưng đơn vẫn `PENDING_PAYMENT`, nếu bước sau đó lỗi hoặc app chết.
4. Job thấy quá hạn, hỏi Stripe, Stripe nói đã thu, nên ghi `PAID`: đơn `PAID`, bán kho. Webhook tới sau thấy lần thử đã được ghi nhận, trả 200, không làm gì thêm.
5. Không còn biết "thiếu hàng" qua số dòng trúng. Bảng có ràng buộc `ck_stock_item_available` nên vẫn không bán quá, nhưng khách nhận lỗi 500 thay vì "hết hàng". Ràng buộc là lưới an toàn cuối, điều kiện trong câu `UPDATE` mới là đường xử lý chính.
6. Chết ở giữa thì sự kiện đã đánh dấu xong mà việc chưa làm: mất luôn. Ghi sau thì chết ở giữa sẽ bị giao lại, nhưng dấu ở `processed_event` đã commit cùng việc trừ giỏ, nên lần hai bị bỏ qua.

</details>

---

## 17. Đăng nhập và giữ phiên

**Hai món đồ cần nhớ:**

| Tên dễ nhớ | Tên thật | Dùng để | Sống | Nằm ở đâu |
|---|---|---|---|---|
| **Vòng tay** | access token | Gọi API | 15 phút | Bộ nhớ của trang web |
| **Phiếu đổi** | refresh token | Đổi lấy vòng tay mới, chỉ dùng **một lần** | 7 ngày | Cookie mà JavaScript không đọc được |

### Bước 0 — Trước đó, An tạo tài khoản

`POST /api/v1/auth/register` · 📄 [RegisterAccountService.java:44](../backend/src/main/java/com/strideshop/identity/application/service/RegisterAccountService.java#L44)

```java
if (commonPasswords.contains(command.password())) throw new PasswordTooCommonException(); // ①
if (accounts.existsByEmail(command.email()))      throw new EmailTakenException();        // ②
String hash = passwordHasher.hash(command.password());                                     // ③
Account saved = accounts.save(Account.registerCustomer(command.email(), hash));           // ④
```

- Trước cả ①, `RawPassword` đã kiểm: ít nhất 8 ký tự, nhiều nhất 72 byte (BCrypt bỏ qua phần sau, hai mật khẩu khác đuôi sẽ thành một), và chuẩn hóa Unicode NFKC: "ế" gõ ở máy này có thể là một ký tự, ở máy khác là hai, không chuẩn hóa thì đổi máy là đăng nhập sai.
- ① Rẻ nhất nên làm trước: mật khẩu nằm trong danh sách phổ biến thì 400 `PASSWORD_TOO_COMMON`. Không bắt chữ hoa, ký tự đặc biệt: luật đó chỉ đẩy người ta tới "Matkhau1!".
- ② Chỉ để **khỏi băm vô ích**, không phải chỗ chống trùng: hai người đăng ký cùng email cùng lúc đều thấy "chưa có".
- ③ BCrypt cost 12, khoảng 250 ms CPU. Service **không có `@Transactional`**: băm trong transaction là giữ kết nối DB suốt lúc đó. Băm chạy trên một nhóm thread riêng bằng nửa số nhân CPU, không trên virtual thread của request: virtual thread không bị ép nhường, vài chục người đăng ký cùng lúc sẽ chiếm hết CPU của mọi request khác.
- ④ `uk_account_email` mới là chỗ chống trùng thật: người thua nhận 409 `EMAIL_TAKEN`. Đăng ký xong **chưa** đăng nhập; trang web gọi tiếp `login`.

### Bước 1 — 8:00, An đăng nhập

`POST /api/v1/auth/login` · 📄 [LoginService.java:36](../backend/src/main/java/com/strideshop/identity/application/service/LoginService.java#L36)

```java
Account account = accounts.findByEmail(command.email()).orElse(null);
String hash = account == null ? null : account.getPasswordHash();
if (!passwordHasher.matches(command.password(), hash))      // ①
    throw new InvalidCredentialsException();                //   401
String refreshToken = sessions.open(account.getId());       // ②
return new SignedInView(accessTokens.issue(account), refreshToken, …);   // ③
```

- ① Email không có tài khoản **vẫn kiểm mật khẩu một lần** với một bản băm giả. Bỏ qua thì trả lời nhanh hơn hẳn, chỉ cần bấm giờ là biết email nào có tài khoản. Câu báo lỗi cũng giống hệt nhau.
- ② Mở một **phiên** và phiếu đầu tiên R1. Database chỉ giữ SHA-256 của R1.
- ③ Làm vòng tay: ghi "id của An, CUSTOMER, hết hạn 8:15" rồi **ký** bằng khóa riêng. Không lưu ở đâu cả.

### Bước 2 — 8:05, An gọi API

`GET /api/v1/me` kèm `Authorization: Bearer <vòng tay>`. Spring Security kiểm chữ ký và hạn trước khi vào controller, **không hỏi database**. Sửa `CUSTOMER` thành `ADMIN` trong vòng tay thì chữ ký không còn khớp → 401.

### Bước 3 — 8:20, vòng tay hết hạn

API trả 401, trình duyệt tự gọi `POST /api/v1/auth/refresh` kèm cookie R1. Toàn bộ luật nằm ở 📄 [Session.java:75](../backend/src/main/java/com/strideshop/identity/domain/model/Session.java#L75):

```java
if (!isActive(now))        return SESSION_ENDED;                  // ①
if (!token.isUsed()) {                                            // ②
    token.markUsed(now);
    expiresAt = now.plus(LIFETIME);
    return ACCEPTED;
}
if (token.usedWithin(RACE_WINDOW, now)) return RACED;             // ③
revoke(now);                                                      // ④
return REUSED;
```

- ① Phiên đã hết hạn hoặc đã đăng xuất: phiếu nào cũng vô giá trị.
- ② Phiếu chưa dùng: đánh dấu đã dùng, tính lại 7 ngày, rồi An nhận **cả vòng tay mới lẫn phiếu mới** R2.
- ③ Phiếu vừa dùng chưa tới 10 giây: An mở hai tab, cả hai cùng gửi R1. Tab chậm nhận 409 "thử lại", lúc đó cookie đã là R2. Không hủy gì, cũng **không cấp gì**, nên nếu đây là kẻ trộm thì nó cũng về tay không.
- ④ Phiếu đã dùng từ lâu mà quay lại: có hai người cùng giữ nó. Không biết ai là An thật, nên hủy cả phiên, đăng nhập lại.

| `refresh_token` | Lúc đăng nhập | Sau khi đổi lúc 8:20 | Kẻ trộm đưa R1 lúc 10:00 |
|---|---|---|---|
| R1 | chưa dùng | dùng lúc 8:20 | dùng lúc 8:20 |
| R2 | | chưa dùng | chưa dùng, nhưng **phiên đã hủy** |

### Bước 4 — Vì sao phải khóa dòng, và vì sao không ném lỗi

📄 [SessionLifecycle.java:64](../backend/src/main/java/com/strideshop/identity/application/service/SessionLifecycle.java#L64)

```java
@Transactional
public Exchange exchange(String rawToken) {
    RefreshToken token = sessions.findTokenForUpdate(hash)…;        // ① khóa dòng phiếu
    Session session = sessions.findForUpdate(token.getSessionId())…; // ② khóa dòng phiên
    TokenUse use = session.use(token, now);
    switch (use) {
        case ACCEPTED -> { save(token); save(session); return … issueToken(session); }
        case REUSED   -> save(session);                              // ③
        …
    }
    return Exchange.refused(use);                                    // ④
}
```

- ① Hai tab gửi cùng R1: không khóa thì cả hai cùng thấy "chưa dùng" và cùng được cấp phiếu. Có khóa thì tab sau chờ, rồi đọc thấy "đã dùng".
- ② Kẻ trộm cầm R1, An cầm R2, đến cùng lúc: hai dòng phiếu khác nhau nhưng gặp nhau ở dòng phiên, nên không có chuyện vừa hủy phiên vừa cấp thêm phiếu.
- ③④ **Trả kết quả, không ném lỗi.** Ném lỗi ở đây là rollback cả việc hủy phiên, kẻ trộm lại dùng tiếp được. `RefreshSessionService` nhận kết quả, đợi commit xong rồi mới trả 401.

### Bước 5 — 22:00, đăng xuất

`POST /api/v1/auth/logout` hủy phiên và xóa cookie. Vòng tay đang có không thu hồi được, nhưng tự hết hạn trong tối đa 15 phút. Đó là cái giá của việc không hỏi database mỗi request.

### Bước 6 — Cùng chuyện đó, nhìn từ trình duyệt

📄 [session.ts](../frontend/src/shared/lib/session.ts) giữ vòng tay, 📄 [api-client.ts](../frontend/src/shared/lib/api-client.ts) dùng nó. Các feature chỉ gọi `apiFetch`, không biết có token.

```ts
export async function renewToken(rejected) {
  if (accessToken !== null && accessToken !== rejected) return accessToken;  // ①
  if (!hasSessionCookie()) return becomeGuest();                             // ②
  renewing ??= exclusively(exchange).finally(() => { renewing = null; });    // ③ ④
  return renewing;
}
```

- ① `rejected` là vòng tay vừa bị 401. Nếu vòng tay đang có đã khác nó thì request khác vừa đổi xong: dùng luôn, đừng đổi nữa.
- ② Không có cookie `signed_in` thì là khách vãng lai, khỏi hỏi server.
- ③ **Xếp hàng trong một tab.** 5 request cùng nhận 401: cái đầu tạo `renewing`, bốn cái sau thấy đã có nên chờ chung. Một phiếu chỉ đổi được một lần, nên 5 lần đổi là 4 lần hỏng.
- ④ **Xếp hàng giữa các tab.** Biến `renewing` không dùng chung được giữa hai tab, nên cần `navigator.locks`: trình duyệt cho mỗi lúc một tab vào. Tab sau gửi phiếu mà tab trước vừa nhận, không phải phiếu cũ. Đăng nhập và đăng xuất cũng qua khóa này.

| Chuyện xảy ra | Trình duyệt làm gì |
|---|---|
| F5 | Vòng tay mất. Thấy `signed_in` → đổi phiếu lấy vòng tay mới, rồi mới gửi các request của trang |
| Vòng tay hết hạn | 401 → đổi một lần → gửi lại request một lần |
| Phiên đã hết (401 `SESSION_ENDED`) | Thành khách, xóa dữ liệu đã tải. Request đang dở báo lỗi, **không** gửi lại như khách vãng lai |
| Backend lỗi lúc đổi (5xx, mất mạng) | Báo lỗi nhưng vẫn coi là đang đăng nhập, lần sau thử lại |
| Đăng xuất | Tải lại cả trang ở **mọi** tab: quên vòng tay, dữ liệu đã tải và form đang gõ |

### Người gác cổng: ai gọi được gì

📄 [SecurityConfig.java:38](../backend/src/main/java/com/strideshop/identity/infrastructure/security/SecurityConfig.java#L38)

| API | Khách vãng lai | CUSTOMER | STAFF | ADMIN |
|---|---|---|---|---|
| Xem hàng, giỏ, đặt đơn, đăng nhập | ✅ | ✅ | ✅ | ✅ |
| `/me`, `/cart/merge`, `/orders/**` | 401 | ✅ | ✅ | ✅ |
| `/admin/orders/**` | 401 | 403 | ✅ | ✅ |
| `/admin/**` còn lại | 401 | 403 | 403 | ✅ |

**401** là "bạn là ai?", **403** là "biết bạn rồi, nhưng không được phép". URL không có trong bảng thì phải đăng nhập: quên khai báo là bị chặn, không phải bị hở.

### Tự thử

Mở `/swagger-ui.html`: gọi `login`, chép `accessToken`, bấm **Authorize** rồi dán vào, gọi `/me`. Sửa một chữ trong token rồi gọi lại để thấy 401.

Đóng vai kẻ trộm bằng Git Bash:

```bash
A=http://localhost:8081/api/v1/auth
curl -s -c tui.txt -H 'Content-Type: application/json' -d '{"email":"an@example.com","password":"giay chay bo 42"}' $A/login
cp tui.txt trom.txt                       # kẻ trộm chép phiếu R1
curl -s -b tui.txt -c tui.txt -X POST $A/refresh    # An đổi R1 lấy R2: được
curl -s -b trom.txt -X POST $A/refresh              # dưới 10 giây: 409 REFRESH_RACED
sleep 11
curl -s -b trom.txt -X POST $A/refresh              # quá 10 giây: 401, phiên bị hủy
curl -s -b tui.txt -X POST $A/refresh               # An cũng 401, phải đăng nhập lại
```

## 18. Đăng nhập thì giỏ đi theo

Lan chưa đăng nhập, bỏ 3 đôi vào giỏ. Trong tài khoản của Lan đã có sẵn 1 đôi (cùng size) từ tuần trước. Đăng nhập xong, Lan phải thấy 4 đôi.

Cộng 1 + 3 thì dễ. Khó là: **mạng chậm, trình duyệt gửi lại lần nữa, hoặc Lan đăng nhập ở hai tab cùng lúc, thì vẫn phải ra 4, không phải 7.**

### Bước 1 — Giỏ này của ai

📄 [CartFinder.java](../backend/src/main/java/com/strideshop/cart/application/service/CartFinder.java), chỗ duy nhất quyết định ai mở được giỏ nào:

| Người gọi | Tìm giỏ theo |
|---|---|
| Đã đăng nhập | Tài khoản. Cookie ghi gì cũng mặc kệ |
| Khách vãng lai | Cookie `cart_id`, và giỏ đó **chưa thuộc ai** |

Dòng thứ hai chặn chuyện Lan đăng xuất ở máy chung, người ngồi sau gửi lại cookie cũ mà thấy giỏ của Lan.

### Bước 2 — Gộp, trong một transaction

📄 [CartMerger.java](../backend/src/main/java/com/strideshop/cart/application/service/CartMerger.java)

```
tìm giỏ vãng lai
 ├─ không thấy            → không cộng gì, trả giỏ tài khoản
 ├─ tài khoản chưa có giỏ → ghi tên Lan lên giỏ vãng lai, xong
 └─ cả hai đều có         → cộng vào giỏ tài khoản + XÓA giỏ vãng lai   (cùng thành công hoặc cùng không)
```

Dòng cuối là chìa khóa. Giỏ vãng lai giống một **phiếu dùng một lần**: cộng xong là xé phiếu. Lần sau quay lại không còn phiếu thì không có gì để cộng.

### Bước 3 — Hai lần gộp cùng một lúc

Cả hai cùng đọc khi phiếu chưa bị xé, nên cả hai đều định cộng:

```
Tab A                                 Tab B
đọc: giỏ vãng lai 3, tài khoản 1      đọc: giỏ vãng lai 3, tài khoản 1
khóa giỏ vãng lai                     khóa giỏ vãng lai … phải chờ
xóa giỏ vãng lai, ghi 4, COMMIT       …
                                      tới lượt: giỏ vãng lai không còn → lỗi, HỦY HẾT
                                      thử lại từ đầu: không thấy giỏ vãng lai → không cộng
```

Kết quả: 4. Tab B thua thì cả phép cộng của nó cũng bị hủy, nên thử lại luôn an toàn. Vòng thử lại ở 📄 [MergeCartService.java](../backend/src/main/java/com/strideshop/cart/application/service/MergeCartService.java), **ngoài** transaction, để mỗi lần thử đọc lại dữ liệu mới.

Tài khoản chưa có giỏ mà hai máy đăng nhập cùng lúc thì không có dòng chung để khóa. Chốt nằm ở database: `UNIQUE (customer_id)`. Máy thứ hai bị từ chối, thử lại, lần này thấy tài khoản đã có giỏ nên cộng vào.

### Bước 4 — Deadlock gặp phải khi làm

Test "vừa gộp vừa thêm hàng ở tab khác" báo lỗi 500:

```
Gộp:   giữ dòng hàng, chờ dòng giỏ      (Hibernate xóa hàng trước, giỏ sau)
Thêm:  giữ dòng giỏ,  chờ dòng hàng     (sửa giỏ trước, hàng sau)
```

Hai bên chờ nhau mãi, PostgreSQL phải hủy một bên. Cách chữa giống lúc giữ hàng ([§8](#8-đặt-đơn-cod)): **ai cũng khóa theo cùng một thứ tự**. Trước khi xóa, `CartPersistenceAdapter.delete` khóa dòng giỏ. Giờ bên đến sau chỉ việc chờ, rồi nhận 409 nếu giỏ đã đổi.

### Bước 5 — Trình duyệt gọi lúc nào

📄 [merge-cart.ts](../frontend/src/features/cart/lib/merge-cart.ts) chạy khi đã có token nhưng trang **chưa biết** là đã đăng nhập. Báo trước rồi mới gộp thì trang đi tải giỏ ngay, thấy giỏ chưa gộp. Gộp hỏng thì Lan vẫn đăng nhập được; giỏ vãng lai còn nguyên, lần đăng nhập sau gộp tiếp.

### Tự thử

1. Trong `CartMerger`, bỏ dòng `carts.delete(guest)`: test nào đỏ, vì sao?
2. Nếu `MergeCartService` có `@Transactional` thì lần thử thứ hai thấy gì?

---

## 19. Hủy đơn, hoàn tiền

An đã trả thẻ 2.400.000 ₫ cho 2 đôi (mục 11), đơn `PAID`, kho `8 | 0`. An đổi ý và bấm "Hủy đơn hàng". Phải ra đúng ba điều, **mỗi điều đúng một lần**: đơn `CANCELLED`, 2 đôi về kho, 2.400.000 ₫ về thẻ. Kể cả khi Stripe lỗi đúng lúc đó, An bấm hai lần, hay nhân viên đúng lúc đó bấm "bắt đầu đóng gói".

**Cái khó:** đơn và kho nằm trong database của mình, còn tiền nằm ở Stripe, chỉ đổi được qua mạng. Không có transaction nào bao được cả hai ([ADR-0013](adr/0013-refund-on-cancel.md)):

| Gọi Stripe hoàn tiền… | Hỏng ở đâu |
|---|---|
| **trong** transaction hủy | Transaction rollback sau đó (ví dụ vì nhân viên vừa đổi đơn): tiền đã hoàn mà đơn chưa hủy. Trong lúc chờ mạng còn giữ kết nối DB và khóa dòng, đúng kiểu lỗi đã làm treo pool ở REV-03 |
| **trước** transaction | Stripe lỗi thì không hủy được đơn, An phải bấm lại |
| **sau** commit, không ghi lại gì | App tắt hay Stripe lỗi đúng lúc đó: đơn đã hủy mà không ai nhớ còn nợ An tiền |

Cách làm: **ghi nợ hoàn tiền** trong transaction hủy, gọi Stripe **sau** commit, lỗi thì job trả nợ mỗi phút.

### Bước 1 — Ai được hủy, hủy lúc nào

`POST /api/v1/orders/SS-2026-000123/cancel` · 📄 [Order.java:225](../backend/src/main/java/com/strideshop/ordering/domain/model/Order.java#L225)

```java
public void cancelByCustomer(Instant now) {
    if (!CUSTOMER_CANCELLABLE.contains(status))               // ① PENDING_PAYMENT, PAID, CONFIRMED_COD
        throw new InvalidOrderTransitionException(status, CANCELLED);   // 409
    cancel("cancelled by customer", customerId, now);
}
public void cancel(String reason, UUID by, Instant now) {
    transitionTo(OrderStatus.CANCELLED, now, reason, by);     // ② thêm một dòng lịch sử
    this.refundRequired = paymentRef != null;                 // ③
    registerEvent(OrderCancelledEvent.of(…));
}
```

- ① Khách chỉ tự hủy được khi đơn **chưa vào kho xử lý**. Đơn đang đóng gói hay đang giao thì phải biết hàng đang ở đâu, nên chỉ nhân viên hủy được (mục 20).
- ② Ai hủy, lúc nào, vì sao: thành một dòng trong `order_status_history`.
- ③ Có `paymentRef` nghĩa là đã thu tiền qua cổng, nên phải hoàn. Đơn COD chưa thu đồng nào.

| Đơn đang ở | Hủy thì |
|---|---|
| `PENDING_PAYMENT` | Hỏi Stripe trước, như job hết hạn (mục 13). Tiền không thể về: đóng thanh toán, nhả hàng giữ, đơn `CANCELLED`. Tiền vừa về: đơn đã `PAID`, hủy như dòng dưới. Chưa rõ: 503 `PAYMENT_NOT_SETTLED`, đơn không đổi, thử lại sau |
| `PAID` | Hủy, hàng về kho, **hoàn tiền** |
| `CONFIRMED_COD` | Hủy, hàng về kho |
| Còn lại | 409 `ORDER_INVALID_TRANSITION` |

### Bước 2 — Service: không transaction, chia ba khúc

📄 [CancelOrderService.java:53](../backend/src/main/java/com/strideshop/ordering/application/service/CancelOrderService.java#L53)

```java
Order order = access.open(orderNumber, viewer);                    // ①
if (!cancelledWhilePending(order)) {                               // ②
    boolean paid = canceller.cancelForCustomer(order.getId(), now);// ③ một transaction
    if (paid) refunds.refundAfterCommit(order);                            // ④ gọi Stripe, sau commit
}
return getOrder.get(orderNumber, viewer);
```

- ① Kiểm quyền như lúc xem đơn (mục 12): đơn của người khác là 404, không phải 403.
- ② Chỉ đơn `PENDING_PAYMENT` mới đi nhánh này (bảng trên). Hỏi Stripe là gọi mạng, nên phải nằm **ngoài** transaction.
- ③ Phần ghi database, ở bước 3.
- ④ Phần gọi Stripe, ở bước 4.

Service **không có `@Transactional`** vì có tới hai lần gọi mạng (② và ④), và chờ mạng không được giữ kết nối DB.

### Bước 3 — Một transaction: đơn → kho → nợ hoàn

📄 [OrderCanceller.java:82](../backend/src/main/java/com/strideshop/ordering/application/service/OrderCanceller.java#L82)

```java
Order order = orders.findById(orderId)…;          // ① đọc lại, trong transaction này
cancellation.accept(order);                       // ② cancelByCustomer: 409 nếu không hủy được
orders.save(order);                               // ③ ghi đơn TRƯỚC, flush ngay
restock.restock(orderId);                         // ④ hàng về kho
if (order.isRefundRequired())
    requestRefund.requestRefund(orderId);         // ⑤ chỉ GHI nợ, không gọi Stripe
events.publishAll(order.pullDomainEvents());
```

- ① Bản đọc ở bước 2 có thể đã cũ. Chỉ bản đọc **trong** transaction mới mang đúng `version` để bắt ghi chồng.
- ② Đơn đã đóng gói, đã hủy: ném lỗi ở đây, **chưa ghi gì**.
- ③ Lưu đơn là **bước ghi đầu tiên**. Từ lúc này dòng `orders` bị khóa tới hết transaction (mục 0.4). Ai muốn đổi cùng đơn phải chờ ở đây, xem bước 5.
- ④ 📄 [Reservation.java:105](../backend/src/main/java/com/strideshop/inventory/domain/model/Reservation.java#L105): lượt giữ hàng của đơn `COMMITTED → RETURNED`, rồi mỗi SKU một câu `UPDATE stock_item SET on_hand = on_hand + 2` và một dòng `RESTOCK` trong sổ kho. Lượt giữ đã `RETURNED` thì gọi lần hai sẽ lỗi, nên kho **không bao giờ cộng hai lần**. SKU vẫn khóa theo thứ tự như mọi thao tác kho khác, nên không deadlock với người đang mua.
- ⑤ Ghi `payment.refund_requested_at = now`. Cột này là **cuốn sổ nợ**: chừng nào thanh toán còn `PAID` mà có cột này, shop còn nợ An tiền.

Bước nào lỗi thì cả năm cùng rollback: không có đơn hủy mà kho chưa cộng, không có kho cộng mà không ghi nợ.

| Bảng | Trước | Sau commit |
|---|---|---|
| `orders` | `PAID`, `version` 3 | `CANCELLED`, `version` 4, `refund_required` |
| `order_status_history` | … → `PAID` | thêm `PAID → CANCELLED`, "cancelled by customer", tài khoản của An |
| `reservation` | `COMMITTED` | `RETURNED` |
| `stock_item` | `8 \| 0` | `10 \| 0` |
| `inventory_movement` | | thêm `RESTOCK +2` |
| `payment` | `PAID` | `PAID`, `refund_requested_at` = 10:00 (**đang nợ**) |

### Bước 4 — Sau commit, mới gọi Stripe

📄 [RefundPaymentService.java:33](../backend/src/main/java/com/strideshop/payment/application/service/RefundPaymentService.java#L33)

```java
if (!payment.isRefundPending()) return;                     // ① PAID + có refund_requested_at
providers.forAttempt(attempt).refund(orderNumber, paidRef); // ② key "refund-<PaymentIntent>"
recorder.refunded(paidRef);                                 // ③ transaction ngắn: REFUNDED
```

- ① Hết nợ rồi (lần chạy khác đã hoàn) thì thôi.
- ② Stripe nhận idempotency key `refund-<PaymentIntent>`: gửi lại bao nhiêu lần cũng chỉ ra **một** khoản hoàn.
- ③ Thanh toán thành `REFUNDED`, cuốn sổ nợ xóa dòng này.

Stripe lỗi ở ② thì 📄 [OrderRefunds](../backend/src/main/java/com/strideshop/ordering/application/service/OrderRefunds.java) (dùng chung cho khách hủy và nhân viên hủy) **chỉ ghi log, không ném lỗi**: đơn đã hủy thật rồi. An thấy "Đã hủy, đang hoàn tiền" (`refundStatus: PENDING`). Job 📄 [RefundRetryJob](../backend/src/main/java/com/strideshop/payment/infrastructure/scheduler/RefundRetryJob.java) chạy mỗi phút, tìm các khoản còn nợ (index một phần `ix_payment_refund_pending`) và gọi lại đúng hàm trên.

| Giờ | Chuyện gì xảy ra | An thấy |
|---|---|---|
| 10:00:00 | Transaction hủy commit, nợ được ghi | |
| 10:00:01 | Gọi Stripe: lỗi mạng. Ghi log, trả đơn | "Đã hủy" · "Đang hoàn tiền" |
| 10:01:00 | Job thấy còn nợ, gọi Stripe: được. Ghi `REFUNDED` | "Đã hoàn tiền" (lần sau mở trang) |

### Bước 5 — Hai việc cùng lúc

**An bấm hủy ở hai tab, hoặc đúng lúc nhân viên bấm "bắt đầu đóng gói":**

| # | Tab 1 (hủy) | Tab 2 (hủy lần nữa, hoặc nhân viên) |
|---|---|---|
| 1 | đọc đơn: `PAID`, `version` 3 | đọc đơn: `PAID`, `version` 3 |
| 2 | ③ `UPDATE orders … WHERE version = 3`: khóa dòng | |
| 3 | ④ ⑤ nhập kho, ghi nợ | `UPDATE orders … WHERE version = 3`: **đứng chờ** |
| 4 | commit, đơn `version` 4 | chạy tiếp: `version` đã là 4, **0 dòng** → lỗi optimistic lock → rollback → 409 |

Vì lưu đơn là bước ghi **đầu tiên**, bên thua dừng trước khi đụng tới kho hay tiền. Nếu nhập kho trước rồi mới lưu đơn, bên thua đã kịp khóa SKU, và phải nhờ rollback gỡ ra.

**Hoàn đúng một lần, nhờ ba lớp:**

1. Transaction hủy chỉ thành công **một** lần (khóa dòng đơn + `version`), nên nợ chỉ được ghi một lần.
2. Thanh toán đã `REFUNDED` thì ① ở bước 4 dừng, không gọi Stripe nữa.
3. Lần hoàn ngay sau commit và job chạy **chồng nhau** (cùng thấy còn nợ, cùng gọi Stripe): idempotency key làm Stripe trả lại cùng một khoản hoàn. Lần ghi sau thấy đã `REFUNDED` thì thôi.

📄 [OrderCancellationIT](../backend/src/test/java/com/strideshop/ordering/infrastructure/restapi/OrderCancellationIT.java) kiểm từng chuyện trên bằng database thật:

- `sameOrderCancelledManyTimesAtOnce_isCancelledOnce`: 8 lượt hủy cùng một đơn, cùng một lúc (chạy lại 3 lần). Đúng một 200, bảy 409, sổ kho đúng một dòng `RESTOCK`, cổng giả nhận đúng một khoản hoàn.
- `staffHoldsTheOrder_memberCancelsMeanwhile_staffWins_stockUntouched`: không trông vào may rủi. Test giữ transaction của nhân viên lại cho tới khi **thấy** lượt hủy của An đang đứng chờ khóa dòng (hỏi `pg_stat_activity`), rồi mới cho nhân viên commit.
- `providerDownWhileCancelling_orderStaysCancelled_andTheJobRefundsLater`: cổng giả lỗi lúc hủy, rồi job hoàn lại.
- `moreCancellationsThanPooledConnections_allSucceed`: số người hủy cùng lúc gấp 5 lần số kết nối DB, tất cả qua.

### Bước 6 — Trên trình duyệt (WEB-14)

📄 [cancel-order.tsx:29](../frontend/src/features/ordering/components/cancel-order.tsx#L29)

- Nút "Hủy đơn hàng" chỉ hiện khi đơn đang ở một trong ba trạng thái khách hủy được. Đây chỉ là giao diện: server vẫn là nơi quyết định.
- Bấm thì hỏi lại trước (`AlertDialog`), nói trước "đơn đã trả sẽ được hoàn tiền".
- Hủy xong, server trả lại cả đơn mới, trang vẽ luôn không cần tải lại.

| Server trả | Trang làm gì |
|---|---|
| 200 | "Đã hủy đơn hàng." Có thêm dòng hoàn tiền: "Đang hoàn tiền" hoặc "Đã hoàn tiền", theo `refundStatus` |
| 409 | **Tải lại đơn** rồi nói theo trạng thái mới. Đã `CANCELLED` (tab khác vừa hủy): coi như xong. Đã sang trạng thái khách không hủy được: "Đơn vừa chuyển sang "Đang xử lý" nên không hủy được nữa…". Vẫn hủy được: "Đơn vừa thay đổi trong lúc bạn hủy…" |
| 503 `PAYMENT_NOT_SETTLED` | "Cổng thanh toán chưa xác nhận khoản thanh toán của đơn này. Hãy thử lại sau ít phút." |

### Tự thử

1. Chuyển `requestRefund.requestRefund(orderId)` ra **sau** commit, cạnh `refundAfterCommit`. App tắt đúng giữa hai bước đó thì sao?
2. Gọi Stripe ngay trong `OrderCanceller`, trước `restock`. Nhân viên đổi đơn cùng lúc làm transaction rollback: tiền ở đâu, đơn ở đâu?
3. Đổi thứ tự ③ và ④ (nhập kho trước, lưu đơn sau). Hai tab cùng hủy thì kho có bị cộng hai lần không? Cái gì chặn?
4. Stripe ngừng ba ngày. Có bao nhiêu khoản nợ bị mất?

<details><summary>Gợi ý trả lời</summary>

1. Đơn đã hủy, hàng đã về kho, nhưng không còn dấu vết nào cho biết shop nợ An tiền. Job không biết để hoàn.
2. Tiền đã về thẻ An, còn đơn vẫn `PAID` và kho chưa cộng: rollback không lấy lại được tiền đã gửi qua mạng.
3. Không cộng hai lần: lượt giữ `COMMITTED → RETURNED` và cột `version` của nó chặn lần thứ hai. Nhưng bên thua đã kịp khóa và cộng SKU rồi mới bị rollback; lưu đơn trước thì nó dừng sớm hơn, ít khóa hơn.
4. Không mất khoản nào: nợ nằm trong database, job thử lại mỗi phút cho tới khi Stripe sống lại. An thấy "Đang hoàn tiền" suốt ba ngày.

</details>

---

## 20. Nhân viên xử lý đơn

Bình là nhân viên kho. Đơn của An (lần này An không hủy) phải đi từ "đã trả" tới tay An. M4 chưa có màn hình cho nhân viên: Bình dùng API qua Swagger UI (M4 plan Q-2).

```
PAID / CONFIRMED_COD ──► PROCESSING ──► SHIPPED ──► DELIVERED
        │                    │              │
        └── (khách hủy)      └── CANCELLED ─┘   (chỉ nhân viên; SHIPPED: hàng đã về lại kho)
```

### Bước 1 — Bảng chuyển trạng thái

📄 [OrderStatus.java:23](../backend/src/main/java/com/strideshop/ordering/domain/model/OrderStatus.java#L23)

```java
PENDING_PAYMENT, EnumSet.of(PAID, CONFIRMED_COD, EXPIRED, CANCELLED),
CONFIRMED_COD,   EnumSet.of(PROCESSING, CANCELLED),
PAID,            EnumSet.of(PROCESSING, CANCELLED),
PROCESSING,      EnumSet.of(SHIPPED, CANCELLED),
SHIPPED,         EnumSet.of(DELIVERED, CANCELLED),
DELIVERED,       EnumSet.of(RETURN_REQUESTED),
```

Mọi đường đi hợp lệ nằm trong **một** bảng. Đi đường không có trong bảng (ví dụ `PAID → DELIVERED`, bỏ qua đóng gói) là 409 `ORDER_INVALID_TRANSITION`, ở domain, trước khi ghi gì.

Bảng chung cho cả khách lẫn nhân viên, nên "khách chỉ hủy trước khi vào kho" không nằm ở đây mà ở `Order.cancelByCustomer` (mục 19). Lúc làm ORD-10, thêm `PROCESSING → CANCELLED` vào bảng đã làm khách hủy được cả đơn đang đóng gói. Test đua giữa khách và nhân viên của ORD-09 bắt được lỗi này.

### Bước 2 — Tìm đơn cần làm

`GET /api/v1/admin/orders?status=PAID&from=2026-12-15&to=2026-12-15&page=1`

Mọi đơn, mới nhất trước, lọc theo trạng thái và ngày đặt. Ngày tính theo **giờ cửa hàng** (`Asia/Ho_Chi_Minh`) và **cả hai đầu**: Bình hỏi "đơn hôm nay" thì đơn đặt lúc 6:30 sáng giờ Việt Nam (tức 23:30 hôm trước theo UTC) vẫn phải có mặt.

Trên web là trang `/admin/orders`, bấm vào đơn thì sang `/admin/orders/{mã}` (WEB-16). Trang đó gọi `GET /api/v1/admin/orders/{mã}`, nhận thêm mã vận đơn, ghi chú nội bộ và `nextSteps`: web vẽ đúng các nút này, không tự suy ra từ trạng thái.

### Bước 3 — Đưa đơn đi tiếp

`POST /api/v1/admin/orders/SS-2026-000123/transitions` · 📄 [TransitionOrderService.java:43](../backend/src/main/java/com/strideshop/ordering/application/service/TransitionOrderService.java#L43)

```json
{ "to": "PROCESSING" }
{ "to": "SHIPPED", "trackingNo": "GHN123456" }
{ "to": "DELIVERED" }
{ "from": "SHIPPED", "to": "CANCELLED", "reason": "Khách từ chối nhận, hàng đã về kho" }
```

```java
Order order = access.openForStaff(command.orderNumber());      // ① 404 nếu không có
if (command.to() == StaffTransition.CANCELLED) cancel(order, command, now);   // ②
else advancer.advance(order.getId(), command, now);            // ③
```

- ① Mã sai định dạng cũng là 404, như mã không có.
- ② Hủy đi qua đúng `OrderCanceller` của mục 19: lưu đơn trước, hàng về kho, ghi nợ hoàn, gọi Stripe sau commit.
- ③ 📄 [OrderAdvancer.java:33](../backend/src/main/java/com/strideshop/ordering/application/service/OrderAdvancer.java#L33): một transaction, đọc lại đơn, gọi `startProcessing` / `ship` / `deliver`, lưu. **Không đụng kho hay tiền**: hàng đã bán từ lúc đặt (COD) hoặc lúc tiền về (thẻ).

Thiếu `trackingNo` khi giao, hay thiếu `reason` khi hủy: 400 ngay ở request, chưa vào service. Mỗi lần chuyển thêm một dòng lịch sử với `changed_by` là id tài khoản của Bình, lấy từ access token, **không** từ body: không ai ghi được tên người khác vào lịch sử. Cột này không có FK sang `identity` (mỗi module một schema), và là NULL với việc do hệ thống hay khách vãng lai làm.

### Bước 4 — Hủy đơn đang xử lý, hoặc giao thất bại

| Đơn đang ở | Nhân viên hủy được? | Kho | Tiền |
|---|---|---|---|
| `PAID`, `CONFIRMED_COD` | Được | Cộng lại | Thẻ: hoàn. COD: không có gì để hoàn |
| `PROCESSING` | Được (khách thì không) | Cộng lại | Như trên |
| `SHIPPED` | Được, **khi hàng đã về tới kho** (BD-17) | Cộng ngay | Như trên. COD đã gửi đi vẫn chưa thu đồng nào |
| `PENDING_PAYMENT` | **Không** (409) | | Tiền có thể đang về. Chỉ khách hoặc job hết hạn đóng đơn này, sau khi hỏi Stripe |

Hủy đơn `SHIPPED` là **một** bước: lần bấm hủy chính là Bình xác nhận hàng đã nằm lại trên kệ, nên kho cộng ngay. Không có trạng thái "đang trả về kho": thêm nó là thêm một chỗ để đơn mắc kẹt mà M4 chưa cần.

### Bước 5 — Ai gọi được, hai người cùng bấm

- Khách vãng lai gọi `/admin/orders/**` → 401, khách có tài khoản → 403, `STAFF` và `ADMIN` → được (bảng "Người gác cổng" ở mục 17).
- Bình và một đồng nghiệp cùng bấm "giao" một đơn: cả hai đọc cùng `version`, người ghi sau chờ ở khóa dòng rồi lỗi optimistic lock → 409. Đọc lại đơn rồi mới quyết.
- Bình bấm hủy trên **màn hình đã cũ**: đơn hiện "Đang chuẩn bị hàng" nhưng đồng nghiệp đã gửi đi từ trước. `version` không bắt được vì hai lần ghi không chồng nhau, mà `SHIPPED → CANCELLED` lại hợp lệ. Vì vậy hủy phải gửi `from`, trạng thái Bình đang thấy; khác trạng thái thật thì 409, kho không cộng lại hàng đang trên đường (`TransitionOrderCommand.requireStillAt`).

📄 [AdminOrderIT](../backend/src/test/java/com/strideshop/ordering/infrastructure/restapi/AdminOrderIT.java): đơn COD đi hết tới `DELIVERED` và mỗi bước ghi tên nhân viên; hủy đơn đang đóng gói thì hàng và tiền về; hủy đơn COD đã gửi mà giao thất bại thì hàng về, không có gì để hoàn; đơn còn chờ tiền là 409; nhảy cóc là 409; hai nhân viên cùng lúc thì một 409; lọc ngày theo giờ cửa hàng, tính cả hai đầu.

### Tự thử

Tài khoản nhân viên đầu tiên tạo lúc khởi động từ `BOOTSTRAP_STAFF_EMAIL`, `BOOTSTRAP_STAFF_PASSWORD` (M4 plan D-14). Đặt hai biến đó trong `backend/.env`, khởi động lại, rồi:

```bash
A=http://localhost:8081/api/v1
T=$(curl -s -H 'Content-Type: application/json' -d '{"email":"binh@strideshop.local","password":"…"}' $A/auth/login | sed 's/.*"accessToken":"\([^"]*\)".*/\1/')
curl -s -H "Authorization: Bearer $T" "$A/admin/orders?status=CONFIRMED_COD"
curl -s -H "Authorization: Bearer $T" -H 'Content-Type: application/json' -d '{"to":"DELIVERED"}' $A/admin/orders/SS-2026-000123/transitions   # 409: chưa đóng gói
curl -s -H "Authorization: Bearer $T" -H 'Content-Type: application/json' -d '{"to":"PROCESSING"}' $A/admin/orders/SS-2026-000123/transitions # 200
```

1. Vì sao `OrderAdvancer` không cần khóa SKU, còn hủy thì cần?
2. Cho nhân viên hủy đơn `PENDING_PAYMENT` bằng cách gọi thẳng `OrderCanceller`. Khách trả tiền đúng lúc đó thì sao?
3. Lấy `changed_by` từ body request thay vì từ token thì sai ở đâu?

---

## 21. Quên mật khẩu

An quên mật khẩu. Tệ hơn, An nghi có người đã đăng nhập được vào tài khoản mình trên một máy lạ. An cần ba thứ: đặt được mật khẩu mới **chỉ bằng email**, link trong email **chỉ dùng được một lần**, và đổi xong thì **mọi máy đang đăng nhập đều bị đá ra**, kể cả máy lạ kia.

| Tên dễ nhớ | Tên thật | Sống | Nằm ở đâu |
|---|---|---|---|
| **Chìa dự phòng** | token trong link đặt lại mật khẩu | 30 phút, một lần | Email của An. Database chỉ giữ SHA-256 của nó |

### Bước 1 — 9:00, An xin link

`POST /api/v1/auth/password/forgot` `{ "email": "an@example.com" }` · 📄 [ForgotPasswordService.java:40](../backend/src/main/java/com/strideshop/identity/application/service/ForgotPasswordService.java#L40)

```java
Optional<Account> found = accounts.findByEmail(email);
if (found.isEmpty()) return;                                          // ①
String token = SecretTokens.newToken();                               // ②
resets.replace(PasswordReset.issue(id, SecretTokens.hash(token), now)); // ③ tự commit
mail.sendResetLink(account.getEmail(), token);                        // ④ @Async
```

- ① Email không có tài khoản: không làm gì, nhưng **vẫn trả 202**, như khi có. Trả 404 thì ai cũng dò được email nào là khách của shop.
- ② 32 byte ngẫu nhiên, không đoán được. Bản gốc chỉ đi vào email.
- ③ Ghi **bản băm** vào `identity.password_reset`. Bảng này mỗi tài khoản **một dòng** (khóa chính `account_id`): An bấm "gửi lại" thì dòng cũ bị ghi đè bằng `INSERT … ON CONFLICT`, nên link trong email trước chết. Service cố ý không có `@Transactional`: câu ghi tự commit **trước** khi gửi mail. Gửi trước khi commit thì An có thể bấm link khi database chưa biết nó.
- ④ Gửi mail trên thread khác, response không chờ. Gửi SMTP mất hàng trăm ms; nếu chờ thì email có tài khoản trả lời chậm hẳn, **bấm giờ** là biết email nào có tài khoản, dù câu trả lời giống nhau.

Email có link `http://localhost:3000/reset-password#token=…`. Hai chi tiết:

- Địa chỉ `http://localhost:3000` lấy từ cấu hình `WEB_BASE_URL`, **không** từ header `Host` của request. Nếu lấy từ `Host`, kẻ xấu gửi yêu cầu cho email của An kèm `Host: trang-gia.com`, và An nhận một email **thật** của shop dẫn tới trang giả. Bấm vào là chìa dự phòng rơi vào tay kẻ xấu.
- Token nằm sau dấu `#`. Trình duyệt **không bao giờ** gửi phần sau `#` lên server, nên token không lọt vào log của web hay header `Referer`. Trang web đọc nó bằng JavaScript rồi xóa khỏi thanh địa chỉ.

| `password_reset` của An | Sau 9:00 | An bấm "gửi lại" lúc 9:02 |
|---|---|---|
| `token_hash` | hash(T1) | hash(T2): **T1 chết** |
| `expires_at` | 9:30 | 9:32 |
| `used_at` | NULL | NULL |

### Bước 2 — 9:10, An gõ mật khẩu mới

`POST /api/v1/auth/password/reset` `{ "token": "T2", "password": "…" }` · 📄 [ResetPasswordService.java:45](../backend/src/main/java/com/strideshop/identity/application/service/ResetPasswordService.java#L45)

```java
boolean usable = resets.findByTokenHash(hash).filter(r -> r.isUsable(now)).isPresent(); // ①
if (!usable) throw new ResetTokenInvalidException();                                    //   400
if (commonPasswords.contains(command.newPassword())) throw new PasswordTooCommonException();
lifecycle.complete(hash, passwordHasher.hash(command.newPassword()));                   // ② ③
```

- ① Xem trước link, đọc **không khóa**, chỉ để khỏi tốn công băm cho một link chắc chắn hỏng. Đây **không** phải chỗ chặn dùng hai lần: hai tab cùng lúc đều thấy "còn dùng được".
- ② Băm mật khẩu mới bằng BCrypt, khoảng 250 ms CPU, **ngoài transaction**. Như lúc đăng ký: giữ kết nối database trong lúc băm thì vài người đổi mật khẩu cùng lúc là cạn pool, cả shop đứng chờ.
- ③ Có bản băm rồi mới mở transaction ngắn, ở bước 3.

Một mã lỗi `RESET_TOKEN_INVALID` cho mọi lý do: không có, đã dùng, hết hạn, đã bị link mới thay. Lý do nào thì An cũng chỉ làm được một việc: xin link mới.

### Bước 3 — Ba việc, một transaction, khóa theo thứ tự

📄 [PasswordResetLifecycle.java:46](../backend/src/main/java/com/strideshop/identity/application/service/PasswordResetLifecycle.java#L46)

```java
@Transactional
public void complete(String tokenHash, String newPasswordHash) {
    PasswordReset reset = resets.findByTokenHashForUpdate(tokenHash)…;  // ① khóa dòng link
    reset.redeem(now);                                                  // ② đã dùng/hết hạn → lỗi
    resets.save(reset);
    account.changePassword(newPasswordHash);                            // ③
    accounts.save(account);
    sessions.revokeAll(account.getId(), now);                           // ④
}
```

📄 [PasswordReset.java:73](../backend/src/main/java/com/strideshop/identity/domain/model/PasswordReset.java#L73)

```java
public void redeem(Instant now) {
    if (!isUsable(now)) throw new ResetTokenInvalidException();   // usedAt != null, hoặc now ≥ expiresAt
    usedAt = now;
}
```

- ① `SELECT … FOR UPDATE` dòng link. Đây mới là chỗ quyết định ai thắng.
- ② Ghi `used_at`: từ giờ link chết.
- ③ Đổi `password_hash`.
- ④ `UPDATE identity.session SET revoked_at = now WHERE account_id = …`: **mọi** phiên của An kết thúc, cả máy lạ kia. Phiếu đổi của máy đó (phần 17) giờ nhận 401 `SESSION_ENDED`.

Ba việc phải cùng thành hoặc cùng không. Thiếu ② thì link dùng lại được trong 30 phút. Thiếu ④ thì đổi mật khẩu vô ích: kẻ đang ở trong tài khoản vẫn ở lại.

**Hai tab cùng bấm "Đổi mật khẩu" với cùng một link** (An bấm hai lần, hoặc kẻ xấu cũng có email):

| # | Tab 1 | Tab 2 |
|---|---|---|
| 1 | ① xem trước: còn dùng được, băm mật khẩu A | ① xem trước: còn dùng được, băm mật khẩu B |
| 2 | `FOR UPDATE` dòng link: lấy được khóa | `FOR UPDATE` cùng dòng: **đứng chờ** |
| 3 | `redeem`, đổi mật khẩu thành A, hủy phiên, commit | |
| 4 | | chạy tiếp, đọc lại dòng: `used_at` đã có → `redeem` ném lỗi → rollback → 400 |

Mật khẩu là A, không bị B ghi đè. `PasswordResetIT` cho 8 tab cùng gửi một link: đúng một 204, bảy 400.

**Thứ tự khóa: link → tài khoản → phiên.** Đổi phiếu (phần 17) khóa phiếu → phiên. Hai luồng chỉ gặp nhau ở **phiên** và đều khóa nó cuối cùng, nên không deadlock. Nếu máy lạ đang đổi phiếu đúng lúc đó: nó khóa phiên trước thì `UPDATE` chờ nó xong rồi hủy; `UPDATE` khóa trước thì nó tới sau, thấy phiên đã hủy.

### Bước 4 — Trên trình duyệt

📄 [password-reset-forms.tsx](../frontend/src/features/identity/components/password-reset-forms.tsx)

- Trang `/reset-password` đọc token sau `#` **một lần**, rồi xóa nó khỏi thanh địa chỉ (`history.replaceState`), để token không nằm lại trong lịch sử trình duyệt.
- API trả 204 và xóa cookie phiên của trình duyệt này. Trang **tải lại** `/login?reset=1`, không chỉ chuyển trang: nếu tab này đang đăng nhập thì vòng tay vẫn nằm trong bộ nhớ, tải lại là quên sạch. Trang đăng nhập thấy `reset=1` thì báo "Đã đổi mật khẩu, hãy đăng nhập".
- **Không đăng nhập luôn** sau khi đổi: ai cầm được email cũng vẫn phải tự gõ mật khẩu mới.

| Chuyện xảy ra | An thấy gì |
|---|---|
| Link đã dùng, quá 30 phút, hay đã có link mới hơn | "Link … đã hết hạn …" và nút "Xin link mới" |
| Mật khẩu mới nằm trong danh sách phổ biến | Lỗi ngay dưới ô mật khẩu; link **vẫn dùng được** |
| Email gõ không có tài khoản | Vẫn "Nếu email có tài khoản, link đã được gửi…" |

**Chưa chặn**: vòng tay cũ còn dùng được tới 15 phút (như đăng xuất); ai cũng bấm "gửi lại" được nhiều lần vào email người khác (rate limit ở M7).

### Tự thử

Chạy `docker compose -f infra/docker/docker-compose.yml up -d` (có Mailpit), rồi trong Git Bash:

```bash
A=http://localhost:8081/api/v1/auth
curl -s -o /dev/null -w '%{http_code}\n' -H 'Content-Type: application/json' -d '{"email":"an@example.com"}' $A/password/forgot      # 202
curl -s -o /dev/null -w '%{http_code}\n' -H 'Content-Type: application/json' -d '{"email":"khong.co@example.com"}' $A/password/forgot # cũng 202
# mở http://localhost:8025, chép phần sau #token= trong email vào T
T=...
curl -s -o /dev/null -w '%{http_code}\n' -H 'Content-Type: application/json' -d "{\"token\":\"$T\",\"password\":\"giay chay bo moi\"}" $A/password/reset  # 204
curl -s -H 'Content-Type: application/json' -d "{\"token\":\"$T\",\"password\":\"mot mat khau khac\"}" $A/password/reset   # 400 RESET_TOKEN_INVALID
```

1. Trong `PasswordResetLifecycle.complete`, bỏ dòng `resets.save(reset)`: test nào đỏ? (Gợi ý: `usedLink_cannotBeUsedAgain`, và cả test 8 tab.)
2. `findByTokenHashForUpdate` có `propagation = MANDATORY`. Đổi thành mặc định thì khóa ① được giữ tới khi nào?
3. Vì sao bước ① ở bước 2 đọc không khóa mà hệ thống vẫn đúng?

---

## 22. Giá đổi và hai tab cùng đặt

Hai chuyện nhỏ của bước đặt hàng, đều làm khách mất tiền mà không biết:

1. An xem tóm tắt đơn thấy **1.830.000 ₫** (2 đôi). Trong lúc An gõ địa chỉ, giá tăng lên 950.000 ₫/đôi. An bấm "Đặt hàng". Server luôn tự tính tiền (FR-CHK-09), nên trước ORD-11 đơn ra **1.930.000 ₫**: con số An chưa từng thấy.
2. An mở thanh toán ở hai tab, chọn COD, bấm "Đặt hàng" ở cả hai gần như cùng lúc. Trước ORD-11 ra **hai đơn**, 4 đôi bị trừ kho (TD-18). Đơn thẻ không bị vì đã có `uk_orders_pending_cart` (phần 14, REV-02); đơn COD thì chưa.

| Tên dễ nhớ | Tên thật | Nằm ở đâu |
|---|---|---|
| **Con số An đã đồng ý** | `expectedTotal` trong body đặt đơn | Web lấy từ `total` của `/checkout/quote` đang hiện |
| **Số hiệu của giỏ** | `cart.cart.version` | Tăng mỗi lần giỏ đổi (thêm, sửa, xóa dòng). Đơn chép lại vào `orders.cart_version` |

### Bước 1 — Đọc giỏ: các dòng và số hiệu trong một câu SQL

📄 [CartJpaRepository.java:22](../backend/src/main/java/com/strideshop/cart/infrastructure/persistence/repository/CartJpaRepository.java#L22)

```java
@EntityGraph(attributePaths = "lines")                   // ①
Optional<CartJpaEntity> findWithLinesById(UUID id);
```

```sql
select c.…, c.version, l.sku_id, l.quantity
from cart.cart c left join cart.cart_line l on c.id = l.cart_id   -- ②
where c.id = ?
```

- ① Bảo Hibernate lấy luôn các dòng giỏ trong cùng câu. `findById` thường đọc bằng **hai** câu: `cart` trước, `cart_line` sau.
- ② PostgreSQL mặc định (READ COMMITTED) cho **mỗi câu** SQL một ảnh chụp database: một câu SELECT thấy mọi thứ ở cùng một thời điểm. Với hai câu, dù cùng một transaction, giữa câu 1 và câu 2 tab khác có thể sửa giỏ và commit: số hiệu đọc ở câu 1 là v5, các dòng đọc ở câu 2 lại là của v6. Đơn sẽ ghi "đã mua giỏ v5" trong khi thực ra mua v6, và luật ở bước 3 không còn đúng.

`QuoteCheckoutService` đưa số hiệu này vào báo giá (`CheckoutQuoteView.cartVersion`). Response của `/checkout/quote` **không** có nó: chỉ bước đặt đơn cần.

### Bước 2 — So con số An đã đồng ý

📄 [OrderPlacer.java:110](../backend/src/main/java/com/strideshop/ordering/application/service/OrderPlacer.java#L110), trong transaction đặt đơn, ngay sau khi tính tiền:

```java
Money total = money(quote.total(), currency);                  // ①
if (!total.equals(command.expectedTotal())) {                  // ②
    throw new PriceChangedException(command.expectedTotal(), total);
}
// … chỉ sau đây mới nhả đơn chờ cũ (BD-09), giữ hàng, lưu đơn          ③
```

- ① Tổng server **vừa** tính từ giá hiện tại. Không dùng số của client để tính, chỉ để so.
- ② `Money.equals` so cả số tiền lẫn loại tiền: 1.830.000 VND khác 1.830.000 USD.
- ③ So **trước** mọi việc ghi. Lỗi ở đây thì transaction rollback, nhưng thật ra chưa có gì để rollback: không đơn, không lượt giữ hàng, đơn chờ cũ của giỏ vẫn nguyên.

An nhận:

```json
409 { "code": "PRICE_CHANGED",
      "expectedTotal": { "amount": 1830000, "currency": "VND" },
      "total":         { "amount": 1930000, "currency": "VND" } }
```

Vì sao không âm thầm đặt luôn với giá mới, hay âm thầm giữ giá cũ? Đặt với giá mới là tính tiền An chưa đồng ý. Giữ giá cũ thì ai cũng gửi được `expectedTotal` tùy ý để mua rẻ. Chỉ có một cách đúng: dừng lại và hỏi An.

### Bước 3 — Hai tab, một giỏ: để database chặn

Cả hai tab đều đi hết bước 1 và 2 với **cùng** số hiệu v5: giỏ chưa đổi, vì hàng đã mua chỉ rời giỏ **sau** commit (phần 8, TD-10). Mọi câu `if` trong Java đều thấy "được đặt". Thứ duy nhất cả hai cùng phải đi qua là bảng `orders`:

```sql
-- V22__order_cart_version.sql
CREATE UNIQUE INDEX uk_orders_cart_version ON ordering.orders (cart_id, cart_version)
  WHERE status NOT IN ('CANCELLED', 'EXPIRED');
```

| Thời điểm | Tab 1 | Tab 2 |
|---|---|---|
| t1 | đọc giỏ v5, tổng khớp, giữ 2 đôi | đọc giỏ v5, tổng khớp |
| t2 | `INSERT` đơn (giỏ, v5) | chờ khóa dòng tồn kho của tab 1 (phần 0.4) |
| t3 | trừ kho, **commit** | lấy được khóa, giữ 2 đôi |
| t4 | (sau commit) bỏ 2 đôi khỏi giỏ → v6 | `INSERT` đơn (giỏ, v5) → **vấp index** → rollback cả lượt giữ hàng |
| | 201, đơn `CONFIRMED_COD` | 409 `CART_ALREADY_ORDERED` |

📄 [OrderPersistenceAdapter.java:76](../backend/src/main/java/com/strideshop/ordering/infrastructure/adapter/OrderPersistenceAdapter.java#L76) đổi lỗi vi phạm index thành `CartAlreadyOrderedException` (409).

- **Vì sao không khóa dòng giỏ** (`SELECT … FOR UPDATE`) như TD-18 định làm lúc đầu? Tab 2 sẽ chờ tab 1 commit, rồi đọc giỏ: lúc đó giỏ **vẫn còn** 2 đôi, vì việc bỏ hàng khỏi giỏ chạy sau commit trên thread khác. Tab 2 lại đặt tiếp. Khóa chỉ làm hai lần đặt nối đuôi nhau, không chặn được lần thứ hai.
- **Index một phần**: đơn đã hủy hoặc hết hạn thì không còn "giữ" số hiệu giỏ. An hủy đơn COD khi hàng vẫn trong giỏ (v5) thì đặt lại v5 được ngay.
- **Đơn thẻ**: hai tab đặt thẻ cùng v5 thì vi phạm cả `uk_orders_pending_cart` lẫn index mới. PostgreSQL kiểm index theo thứ tự đã tạo, nên lỗi vẫn là `CHECKOUT_IN_PROGRESS` như phần 14, web không phải đổi gì.
- **Đặt lại đơn thẻ** (phần 14): đơn chờ cũ (v5) bị chuyển `CANCELLED` và ghi xuống **trước** khi `INSERT` đơn mới (v5), nên không vấp index.

| `ordering.orders` | Tab 1 | Tab 2 (không lưu được) |
|---|---|---|
| `cart_id` | C | C |
| `cart_version` | 5 | 5 → trùng |
| `status` | `CONFIRMED_COD` | |

### Bước 4 — Trên trình duyệt

📄 [checkout-flow.tsx:90](../frontend/src/features/ordering/components/checkout-flow.tsx#L90)

```tsx
const submit = form.handleSubmit((values) => {
  if (!quote.data) return;
  placeOrder.mutate(toPlaceOrderRequest(checkoutSchema.parse(values), quote.data.total)); // ①
});
<Button disabled={placeOrder.isPending || !quote.data || quote.isFetching}>               // ②
```

- ① Gửi đúng con số **đang hiện** ở tóm tắt bên phải: đó là con số An đồng ý khi bấm.
- ② Báo giá đang tải lại (ví dụ An vừa quay lại tab) thì khóa nút: con số trên màn hình sắp đổi, chưa nên cho đồng ý.

| Chuyện xảy ra | An thấy gì |
|---|---|
| `PRICE_CHANGED` | Ở lại bước 3, form còn nguyên. Tóm tắt tải lại thành 1.930.000 ₫, dưới nút có câu "Tổng tiền đã đổi từ 1.830.000 ₫ thành 1.930.000 ₫…". Bấm lại là đồng ý giá mới |
| `CART_ALREADY_ORDERED` | Toast "Giỏ này vừa được đặt thành đơn ở một tab khác…", về `/cart` |

Bấm lại sau `PRICE_CHANGED` không bị 422 `IDEMPOTENCY_KEY_REUSED`: body đã có tổng mới, mà `Idempotency-Key` gắn với body (phần 7), nên tự thành key mới.

**Chưa chặn**: An sửa giỏ ở tab này **đúng lúc** tab kia đang đặt (khoảng vài chục ms). Đó là hai số hiệu khác nhau (v5 và v6), hai giỏ khác nhau theo luật này, nên ra hai đơn. Hiếm, và staff gọi xác nhận đơn COD trước khi giao.

### Tự thử

```bash
A=http://localhost:8081/api/v1
J='Content-Type: application/json'
# thêm 1 đôi vào giỏ (cookie cart_id lưu vào c.txt), xem tổng
curl -s -c c.txt -b c.txt -H "$J" -d '{"skuId":"<sku>","quantity":1}' $A/cart/items > /dev/null
curl -s -b c.txt -H "$J" -d '{"shippingMethod":"STANDARD"}' $A/checkout/quote          # "total":{"amount":…}
O='{"email":"an@example.com","shippingAddress":{"fullName":"An","phone":"0900000000","line1":"1 Le Loi","province":"Ha Noi"},"shippingMethod":"STANDARD","paymentMethod":"COD","expectedTotal":{"amount":1,"currency":"VND"}}'
curl -s -b c.txt -H "$J" -H "Idempotency-Key: $(uuidgen)" -d "$O" $A/checkout/orders   # 409 PRICE_CHANGED
```

1. Trong `OrderPlacer`, chuyển đoạn so tổng xuống **sau** bước giữ hàng. Kết quả cho An có đổi không? Còn cho người khác đang mua cùng size thì sao?
2. Bỏ `@EntityGraph` để `findContents` đọc bằng hai câu. Viết ra một thứ tự thời gian làm đơn ghi sai số hiệu giỏ.
3. Vì sao index loại `CANCELLED`, `EXPIRED` mà không loại `DELIVERED`?

## 23. Giỏ báo trước dòng thiếu hàng

An bỏ 3 đôi size 42 vào giỏ từ hôm qua. Giỏ **không giữ hàng** (BD-01), nên trong lúc đó người khác mua mất, kho chỉ còn 2. Trước CART-03, An chỉ biết khi bấm "Đặt hàng" ở bước cuối và nhận 409 `INSUFFICIENT_STOCK`. Giờ trang giỏ báo ngay.

| Tên dễ nhớ | Tên thật | Nằm ở đâu |
|---|---|---|
| **Cờ của dòng** | `stock`: `IN_STOCK`, `SHORT`, `OUT` | Mỗi dòng trong response giỏ |
| **Câu hỏi cho kho** | `CheckStockUseCase.coverageOf({ sku → số lượng })` | Port của `inventory`, `cart` gọi |

### Bước 1 — Kho trả lời "đủ / thiếu / hết", không trả con số

📄 [StockItem.java](../backend/src/main/java/com/strideshop/inventory/domain/model/StockItem.java), hàm `coverage`:

```java
public StockCoverage coverage(int quantity) {
    requirePositive(quantity);                                    // ①
    int a = available();                                          // ②
    if (a == 0) {
        return StockCoverage.OUT;
    }
    return a < quantity ? StockCoverage.SHORT : StockCoverage.IN_STOCK;   // ③
}
```

- ① Hỏi "có đủ 0 đôi không" là câu hỏi vô nghĩa; giỏ không bao giờ có dòng 0.
- ② `available = onHand - reserved`: đôi đang được giữ cho đơn chờ trả tiền không tính là còn.
- ③ `<` chứ không phải `<=`: còn đúng 3 mà An muốn 3 là **đủ**. Biên này có test riêng (`"3, 0, 3, IN_STOCK"`).

Vì sao không trả "còn 2"? Đối thủ hay bot thêm 1 SKU vào giỏ rồi đọc là biết chính xác kho ([08 §4](08-security.md#4-threat-model-stride--luồng-checkout)). Với cờ, họ chỉ biết "ít hơn số mình đang chọn". An giảm số lượng thì nhận cờ mới ngay (bước 2), tối đa 4 lần vì mỗi SKU ≤ 5.

### Bước 2 — Giỏ hỏi kho một lần cho cả giỏ

📄 [CartViewAssembler.java](../backend/src/main/java/com/strideshop/cart/application/service/CartViewAssembler.java)

```java
Map<UUID, String> coverage = stock.coverageOf(stillSold(lines, skus));     // ①
...
CartLineView view = CartLineView.of(sku, line.quantity(), coverage.get(line.skuId()));   // ②
```

- ① Một câu SQL cho mọi dòng (`findBySkuIds`), không phải mỗi dòng một câu. Dòng đã ngừng bán (không có trong `skus`) không hỏi: không có gì để mua, cờ là `null`.
- ② Assembler dùng chung cho `GET /cart`, thêm, sửa, xóa, gộp. An đổi 3 → 2, response của `PATCH` đã có cờ `IN_STOCK`, web không cần gọi thêm.

`cart` chỉ thấy chuỗi `"SHORT"`, không thấy enum `StockCoverage`: module khác chỉ được dùng `application` của `inventory`, không dùng `domain` (ArchUnit).

### Bước 3 — Web khóa nút

📄 [cart-summary.tsx](../frontend/src/features/cart/components/cart-summary.tsx)

```tsx
const hasShortage = cart.lines.some((line) => line.stock === 'SHORT' || line.stock === 'OUT');
const canCheckout = !hasUnavailable && !hasShortage;
```

Cờ là ảnh chụp lúc đọc. An thấy `IN_STOCK`, bấm thanh toán, mà người khác mua mất ngay lúc đó thì vẫn 409 `INSUFFICIENT_STOCK` ở bước đặt (phần 9). Web đưa An về giỏ, giỏ tải lại và lần này có cờ `SHORT`. Chốt chặn thật vẫn là câu `UPDATE` có điều kiện lúc giữ hàng; cờ chỉ để An biết sớm.

### Tự thử

```bash
A=http://localhost:8081/api/v1
J='Content-Type: application/json'
curl -s -c c.txt -b c.txt -H "$J" -d '{"skuId":"<sku>","quantity":3}' $A/cart/items > /dev/null
# giảm kho của SKU đó xuống 2 (psql: UPDATE inventory.stock_item SET on_hand = 2 WHERE sku_id = '<sku>')
curl -s -b c.txt $A/cart                                    # "stock":"SHORT"
curl -s -b c.txt -X PATCH -H "$J" -d '{"quantity":2}' $A/cart/items/<sku>   # "stock":"IN_STOCK"
```

1. Đổi ③ thành `<=`. Test nào đỏ? An còn đặt được 3 đôi khi kho có đúng 3 không?
2. Vì sao assembler không hỏi kho từng dòng một, dù code ngắn hơn?
3. Giả sử trả thêm "còn N" chỉ khi `SHORT`. Người ngoài dò được gì, và cần bao nhiêu request?

## 24. Sổ địa chỉ

An đã có tài khoản. Lần nào thanh toán cũng gõ lại tên, số điện thoại, địa chỉ. Giờ An lưu được tối đa **10 địa chỉ**, một cái là **mặc định**, và bước thanh toán điền sẵn cái đó.

Sổ địa chỉ nằm ở module mới `customer`, không nằm ở `identity`: `identity` lo "anh là ai, có được vào không", `customer` lo "anh là khách thế nào" ([ADR-0011](adr/0011-bounded-contexts.md)).

| Tên dễ nhớ | Tên thật | Nằm ở đâu |
|---|---|---|
| **Sổ** | `AddressBook` (aggregate, id = `accountId`) | `customer.address_book`, một dòng mỗi tài khoản |
| **Một địa chỉ** | `Address` (entity con trong sổ) | `customer.address` |
| **Mặc định** | `defaultAddressId` của sổ | Cột `default_address_id` |

### Bước 1 — Luật nằm trong sổ, không nằm trong từng địa chỉ

📄 [AddressBook.java](../backend/src/main/java/com/strideshop/customer/domain/model/AddressBook.java)

```java
public Address add(AddressDetails details, boolean makeDefault, Instant now) {
    if (addresses.size() >= MAX_ADDRESSES) {                       // ①
        throw new AddressBookFullException(MAX_ADDRESSES);
    }
    Address address = Address.create(details, now);
    addresses.add(address);
    if (makeDefault || defaultAddressId == null) {                 // ②
        defaultAddressId = address.getId();
    }
    …
}

public void remove(UUID addressId, Instant now) {
    …
    if (address.getId().equals(defaultAddressId)) {               // ③
        defaultAddressId = addresses.isEmpty() ? null : addresses.getFirst().getId();
    }
}
```

- ① "Tối đa 10" là luật trên **cả sổ**, nên sổ là aggregate. Nếu mỗi địa chỉ là aggregate riêng, không ai đứng ra đếm.
- ② Địa chỉ đầu tiên luôn thành mặc định, An không cần tích ô. Sửa địa chỉ với `makeDefault: false` **không** bỏ mặc định: sổ không bao giờ rơi vào cảnh có địa chỉ mà không có mặc định.
- ③ Xóa địa chỉ mặc định thì cái cũ nhất còn lại lên thay. Xóa hết thì không còn mặc định.

Mặc định là **một cột trên sổ**, không phải cờ `is_default` trên từng địa chỉ. Một cột thì không thể có hai mặc định. Kế hoạch ban đầu định dùng partial unique index trên cờ, nhưng đổi mặc định là hai câu `UPDATE` (tắt cái cũ, bật cái mới) mà Hibernate có thể chạy theo thứ tự ngược lại, index không hoãn được nên báo trùng giữa chừng ([05](05-database-design.md)).

### Bước 2 — Hai request cùng thêm: khóa dòng sổ

📄 [AddAddressService.java](../backend/src/main/java/com/strideshop/customer/application/service/AddAddressService.java), [AddressBookPersistenceAdapter.java](../backend/src/main/java/com/strideshop/customer/infrastructure/adapter/AddressBookPersistenceAdapter.java)

```java
// service, trong @Transactional
AddressBook book = books.lockOrOpen(command.accountId(), now);     // ①
Address added = book.add(command.details(), command.makeDefault(), now);
AddressBook saved = books.save(book);

// adapter
public AddressBook lockOrOpen(UUID accountId, Instant now) {
    books.insertIfAbsent(accountId, now);    // ② INSERT … ON CONFLICT (account_id) DO NOTHING
    books.lockRow(accountId);                // ③ SELECT … FOR UPDATE
    return books.findById(accountId).map(this::toDomain).orElseThrow();   // ④
}
```

- ① An mở hai tab, cả hai thêm địa chỉ thứ 10. Không khóa thì cả hai cùng đọc "có 9", cùng thêm, sổ có 11.
- ② Sổ chưa có (lần đầu An lưu địa chỉ) thì tạo. `ON CONFLICT DO NOTHING`: hai request cùng tạo thì một cái tạo, cái kia không làm gì, không ai lỗi.
- ③ Giữ dòng sổ tới hết transaction. Request thứ hai đứng chờ ở đây cho tới khi request đầu commit.
- ④ Đọc **sau** khi đã khóa, nên request thứ hai thấy "có 10" và nhận 409 `ADDRESS_BOOK_FULL`.

Giống giữ hàng ở [phần 0](#0-nền-cần-có-trước-khi-đọc): khóa một dòng "cha" để xếp hàng mọi ghi trên cùng một sổ. Hai tài khoản khác nhau khóa hai dòng khác nhau, không chờ nhau. `AddressBookIT` thử cả hai: 20 request cùng thêm vào một sổ → đúng 10 cái 201, 10 cái 409, một mặc định; nhiều tài khoản cùng lúc (nhiều hơn số kết nối trong pool) → tất cả 201.

Đọc sổ (`GET`) không gọi `lockOrOpen`: An chưa có sổ thì trả sổ rỗng, không ghi gì vào database.

### Bước 3 — Database chặn lần cuối

📄 [V23__customer_address_book.sql](../backend/src/main/resources/db/migration/V23__customer_address_book.sql)

```sql
CONSTRAINT uk_address_account_id UNIQUE (account_id, id),             -- ①
CONSTRAINT ck_address_phone CHECK (phone ~ '^0[0-9]{9,10}$')           -- ②

ALTER TABLE customer.address_book
  ADD CONSTRAINT fk_address_book_default FOREIGN KEY (account_id, default_address_id)
  REFERENCES customer.address (account_id, id) DEFERRABLE INITIALLY DEFERRED;   -- ③
```

- ① Đích cho khóa ngoại ③. Index của nó cũng dùng cho "các địa chỉ của tài khoản này".
- ② Số điện thoại lưu dạng đã chuẩn hóa (`0901234567`, không có `+84`, dấu cách, gạch).
- ③ FK **hai cột**: mặc định phải là địa chỉ **của chính sổ này**, không thể trỏ sang địa chỉ của Bình. `DEFERRED`: đổi hay xóa mặc định là vài câu (`UPDATE` sổ, `INSERT`/`DELETE` địa chỉ) trong một transaction. Kiểm lúc commit thì đúng hay sai chỉ phụ thuộc kết quả cuối, không phụ thuộc thứ tự Hibernate gửi từng câu.

### Bước 4 — Một luật số điện thoại cho cả sổ và đơn

📄 [PhoneNumber.java](../backend/src/main/java/com/strideshop/common/domain/model/PhoneNumber.java), [address-fields.ts](../frontend/src/shared/lib/address-fields.ts)

Địa chỉ trong sổ sẽ được điền vào form thanh toán. Nếu sổ nhận `+84 901 234 567` mà đơn hàng chê, An lưu xong lại bị báo lỗi lúc đặt. Nên luật chuẩn hóa số điện thoại chuyển lên `common.PhoneNumber`, `ShippingAddress` (đơn) và `AddressDetails` (sổ) cùng dùng. Phía web cũng vậy: `shared/lib/address-fields.ts` là schema chung cho form thanh toán và form sổ.

### Bước 5 — Thanh toán điền sẵn

📄 [saved-address-picker.tsx](../frontend/src/features/customer/components/saved-address-picker.tsx)

- Đã đăng nhập và có sổ: bước liên hệ hiện danh sách địa chỉ đã lưu. Form còn trống thì điền sẵn địa chỉ mặc định (đứng đầu danh sách), **một lần**; An đã gõ gì thì không ghi đè.
- Chọn địa chỉ khác thì điền lại cả form. Địa chỉ đang được chọn suy ra từ chính giá trị form (mọi ô khớp), không giữ state riêng: An sửa một ô thì tự thành "địa chỉ khác".
- Khách chưa đăng nhập: không gọi API sổ, không hiện gì.

Đơn hàng **chép** địa chỉ vào `ordering` lúc đặt. An sửa hay xóa địa chỉ trong sổ sau đó, đơn cũ không đổi.

### Tự thử

```bash
A=http://localhost:8081/api/v1
J='Content-Type: application/json'
T="Authorization: Bearer <access token>"
D='{"fullName":"An","phone":"+84 901 234 567","line1":"1 Lê Lợi","province":"TP.HCM"}'
curl -s -H "$T" $A/me/addresses                               # {"data":{"addresses":[],"maxAddresses":10}}
curl -s -H "$T" -H "$J" -d "$D" $A/me/addresses               # 201, phone "0901234567", isDefault true
for i in $(seq 2 11); do curl -s -o /dev/null -w '%{http_code} ' -H "$T" -H "$J" -d "$D" $A/me/addresses; done
# 201 … 201 409   (cái thứ 11: ADDRESS_BOOK_FULL)
curl -s -X DELETE -H "$T" $A/me/addresses/<id mặc định>       # cái cũ nhất còn lại thành mặc định
```

1. Bỏ ③ ở bước 2 (không `FOR UPDATE`). Test nào trong `AddressBookIT` đỏ, và sổ có thể có bao nhiêu địa chỉ?
2. Vì sao FK mặc định phải có `account_id`, chỉ `default_address_id → address(id)` thì sao?
3. Bỏ `DEFERRABLE INITIALLY DEFERRED`. Thứ tự Hibernate gửi `INSERT`/`UPDATE`/`DELETE` lúc flush giờ quan trọng ra sao? Câu nào phải chạy trước câu nào khi An xóa địa chỉ mặc định?

---

## 25. Hai admin cùng sửa một sản phẩm

Bình và Cường cùng mở trang "Aero Runner" lúc 9:00. Bình đổi giá, lưu. Cường vẫn nhìn giá cũ trên màn hình, sửa tên rồi lưu. Không xử lý thì form của Cường ghi đè giá của Bình mà không ai biết.

**Luật:** màn hình gửi kèm số `version` nó đã đọc. Số đó không còn đúng thì từ chối, 409 `CONCURRENT_MODIFICATION`.

### Bước 1 — Giành quyền sửa bằng một câu UPDATE

📄 [ProductJpaRepository.java](../backend/src/main/java/com/strideshop/catalog/infrastructure/persistence/repository/ProductJpaRepository.java), hàm `claim`:

```java
@Modifying(flushAutomatically = true, clearAutomatically = true)
@Query("UPDATE ProductJpaEntity e SET e.version = e.version + 1, …, e.updatedBy = :editorId"   // ①
        + " WHERE e.id = :id AND e.version = :version")                                          // ②
int claim(UUID id, long version, UUID editorId);                                                 // ③
```

- ① Tăng số trước cả khi sửa gì. Đồng thời ghi ai sửa, để màn hình của người thua nói được "Bình vừa sửa".
- ② `version` là số Cường **đã nhìn thấy**, không phải số vừa đọc lại từ DB.
- ③ Trả số dòng đổi được. 1 là được sửa; 0 là có người sửa trước.

Hai người bấm đúng cùng lúc: PostgreSQL khóa dòng cho Bình, Cường chờ. Bình commit, PostgreSQL xét lại ② trên số mới, không khớp, Cường nhận 0.

**Vì sao `@Version` của JPA chưa đủ?** Nó so số lúc *nạp* với số lúc *ghi*, cả hai trong cùng một request. Request của Cường nạp bản mới của Bình rồi ghi đè, `@Version` thấy khớp. Nó cũng không biết gì khi chỉ sửa phối màu hay size, vì đó là dòng của bảng khác.

### Bước 2 — Mọi lần sửa đi qua một cửa

📄 [ProductEditor.java](../backend/src/main/java/com/strideshop/catalog/application/service/ProductEditor.java)

```java
@Transactional(propagation = Propagation.MANDATORY)                          // ①
public AdminProductView edit(UUID productId, long version, UUID adminId, String action, Consumer<Product> change) {
    Product product = products.claimForEdit(productId, version, adminId)     // ②
            .orElseThrow(() -> new ProductNotFoundException(productId));
    change.accept(product);                                                  // ③
    return AdminProductView.of(products.save(product));
}
```

- ① Bắt buộc đang trong transaction của service gọi nó. Bước ③ lỗi thì số `version` đã tăng cũng quay lại.
- ② Giành trước, đọc sau: bản đọc được chắc chắn là bản mới nhất.
- ③ Sửa tên, phối màu, size, ảnh, đưa ra bán đều là một `change` khác nhau. Không chỗ nào quên kiểm `version`.

### Tự thử

1. Cường sửa **size**, Bình sửa **tên**, hai việc không đụng nhau. Vẫn 409. Vì sao chấp nhận được?
2. Đổi ② ở bước 1 thành chỉ `e.id = :id`. Chuyện gì xảy ra với giá của Bình? Test nào trong `AdminCatalogIT` đỏ?

---

## 26. Admin chỉnh kho trong lúc khách đang mua

Kho có 10 đôi, 3 đôi đang giữ cho đơn chờ trả tiền. Bình kiểm kho thấy hỏng 8 đôi, bớt 8. Nếu cho, kho còn 2 mà đã hứa 3: có khách trả tiền xong không có hàng.

### Bước 1 — Kiểm và trừ trong cùng một câu

📄 [StockAdjustmentJdbcAdapter.java](../backend/src/main/java/com/strideshop/inventory/infrastructure/adapter/StockAdjustmentJdbcAdapter.java)

```sql
UPDATE inventory.stock_item
SET on_hand = on_hand + :delta, version = version + 1     -- ①
WHERE sku_id = :skuId AND on_hand + :delta >= reserved    -- ②
RETURNING on_hand, reserved                               -- ③
```

- ① Cộng thêm, không gán số mới. `SET on_hand = 2` sẽ xóa mất đôi vừa bán giữa lúc Bình nhìn và lúc bấm.
- ② `10 - 8 = 2`, nhỏ hơn 3 đang giữ: 0 dòng, không đổi gì. Khách đang giữ hàng đúng lúc này thì câu lệnh chờ họ commit rồi mới xét lại.
- ③ Trả số vừa ghi, khỏi đọc lần nữa.

Viết thành hai bước (đọc, so trong Java, rồi ghi) thì khách chen vào giữa được. `StockAdjustmentConcurrencyIT` thử đúng tình huống đó.

### Bước 2 — Sổ kho

Đổi được thì ghi một dòng `inventory_movement`: bao nhiêu, vì sao, ai, ghi chú. Cùng transaction (`MANDATORY`), nên số tồn và sổ luôn cùng có hoặc cùng không.

### Bước 3 — Mạng chập chờn, Bình bấm hai lần

Nhập 50 đôi, mạng đứt trước khi có trả lời, Bình bấm lại. Cộng thêm thì gọi hai lần là 100. API này bắt buộc `Idempotency-Key` và dùng lại đúng filter ở [§7](#7-chống-đặt-trùng): lần hai nhận lại câu trả lời của lần một.

### Tự thử

1. Đổi ② thành `on_hand + :delta >= 0`. Với ví dụ ở đầu phần, ai là người chịu thiệt, và khi nào mới lộ ra?
2. Sửa tên sản phẩm (§25) không cần `Idempotency-Key`. Vì sao nhập kho thì cần?

---

## 27. Admin tải ảnh sản phẩm

Ảnh 4 MB. Đi qua backend thì backend giữ kết nối và bộ nhớ suốt lúc tải. Nên trình duyệt gửi **thẳng lên kho ảnh**, backend chỉ cấp giấy phép.

```
trình duyệt ──① xin phép──────────► backend
            ◄─② địa chỉ có chữ ký──
            ──③ PUT file──────────► kho ảnh (R2)
            ──④ gắn ảnh vào màu───► backend ──⑤ kiểm file──► kho ảnh
```

### Bước 1 — Cấp giấy phép (①②)

📄 [RequestImageUploadService.java](../backend/src/main/java/com/strideshop/catalog/application/service/RequestImageUploadService.java)

```java
ImageKey key = ImageKey.generate(ImageFormat.ofContentType(command.contentType()));   // ①
PresignedUpload upload = storage.presignUpload(key, command.sizeBytes());             // ②
```

- ① Backend đặt tên file bằng UUID. Người gửi không chọn được tên, nên không ghi đè được ảnh khác.
- ② Chữ ký sống 10 phút, gắn với đúng tên, loại và số byte. Không ghi gì vào DB: ảnh chưa thuộc về ai.

### Bước 2 — Gắn ảnh (④⑤)

📄 [ChangeColorwayImagesService.java](../backend/src/main/java/com/strideshop/catalog/application/service/ChangeColorwayImagesService.java)

```java
command.images().stream().filter(url -> !attached.contains(url))
        .forEach(this::requireUploadedImage);                        // ①
return transaction.execute(status -> editor.edit(… , command.version(), …));   // ②
```

`requireUploadedImage` hỏi kho: file có đó không, có quá 5 MB không, và **vài byte đầu có đúng là ảnh loại đó không**. Trình duyệt khai `image/png` nhưng gửi file khác thì lộ ở đây.

- ① Hỏi kho **trước** khi mở transaction. Hỏi qua mạng, kho chậm 5 giây mà đang giữ kết nối DB thì vài admin là hết pool.
- ② Giữa ① và ② có người khác sửa thì `version` không khớp nữa, 409 như [§25](#25-hai-admin-cùng-sửa-một-sản-phẩm).

Backend chỉ nhận URL dạng `/media/products/<uuid>.<đuôi>` của chính nó. Nếu nhận URL bất kỳ rồi tải về kiểm, người gửi có thể bắt backend gọi vào địa chỉ nội bộ (SSRF).

### Bước 3 — Khách thấy ngay

Trang danh sách và chi tiết nằm trong cache của Next. Lưu xong, trang admin gọi `POST /admin/products/{id}/refresh-shop` để bỏ bản cũ. E2E-06 cho khách mở danh sách *trước* khi đưa ra bán, để chắc bước này có làm việc.

### Tự thử

1. Đưa ① ở bước 2 vào trong `transaction.execute`. Bình thường vẫn chạy đúng. Khi nào thì hỏng?
2. Admin tải ảnh lên rồi đóng trình duyệt, không gắn. File đó đi đâu? Vì sao chấp nhận được lúc này?
