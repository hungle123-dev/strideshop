# Báo cáo mutation testing — M0 (QA-01)

> Công cụ: PIT 1.30.2 + `pitest-junit5-plugin` 1.2.3, bộ mutator `DEFAULTS`.
> Phạm vi: `com.strideshop.*.domain.*` (toàn bộ domain M0). Không tính `ArchitectureTest`.
> Chạy: `./mvnw test-compile org.pitest:pitest-maven:mutationCoverage` → báo cáo HTML ở `backend/target/pit-reports/index.html`.

## 1. Mutation testing là gì, vì sao cần

Coverage chỉ cho biết dòng code **có chạy** trong test, không cho biết test **có kiểm tra** kết quả hay không. PIT cố tình tạo lỗi nhỏ trong code (đổi `<` thành `<=`, bỏ một lệnh gọi, trả `null`…) — mỗi bản lỗi là một *mutant* — rồi chạy lại test. Test fail thì mutant bị **diệt** (tốt); test vẫn pass thì mutant **sống sót**, nghĩa là có hành vi chưa được test chặn.

## 2. Kết quả

| Lần chạy | Mutant | Bị diệt | Điểm | Line coverage (lớp bị mutate) |
|---|---|---|---|---|
| Lần đầu (sau DOM-08) | 378 | 329 | **87%** | 99% |
| Sau khi viết thêm test | 377 | 368 | **98%** | 99,9% |

Gate CI: `mutationThreshold` = **80%** (`mutation.minimum` trong `pom.xml`). Kế hoạch ban đầu đặt 60%, nhưng điểm thực tế đã cao hơn nhiều; ngưỡng 80% để bắt kịp khi chất lượng test giảm mạnh mà vẫn còn chỗ cho code mới.

Job CI `mutation` chạy song song với `verify`, khoảng 1–2 phút.

## 3. Lỗ hổng test đã tìm ra và vá

Coverage của các lớp này vốn đã 97–99%, nhưng PIT vẫn chỉ ra những chỗ test **chạy qua mà không kiểm tra**:

| Lớp | Lỗ hổng | Test thêm |
|---|---|---|
| `StockItem` | Không test điều chỉnh tồn kho đúng bằng `available` (biên); `requested` trong exception bị đảo dấu cũng không ai biết | `Boundaries.adjust_downToExactlyAvailable…` |
| `StockItem` | `level` khi `available == lowThreshold` | `Boundaries.level_atThreshold_isLow` |
| `Cart` | `isEmpty()` luôn `true` vẫn pass; cộng số âm vào dòng đã có; merge vừa đúng 5 bị báo là "bị cắt"; `removeItem` không cập nhật `updatedAt` | `CartTest.Boundaries` |
| `Cart` | `other == this` thừa (phép so sánh id đã bao gồm) → **xóa khỏi code** | — |
| `Money` | `discountPercentFrom` không kiểm tra cùng loại tiền; `times(0)` | `MoneyTest.Boundaries` |
| `Email`, `ShippingAddress` | Biên độ dài (254 / 100 ký tự) | `exactly254Chars…`, `optionalField_ofExactly100Chars…` |
| `OrderNumber` | Biên năm 2000/9999 và sequence 1/999999 qua `of()` | `of_acceptsRangeEdges…` |
| `OrderLine`, `StatusChange` | Số lượng đúng 5; text được `strip()`; note `null` → `""` | `OrderTest.Boundaries` |
| `PromoCode`, `PromoRules` | Giảm 1%, `maxUses = 1` (biên dưới) | `edgeValues_areAccepted` |
| `ShippingPolicy` | Ngưỡng và phí khác loại tiền | `shippingPolicy_requiresOneCurrency` |
| `PriceBreakdown.Builder` | Các setter trả `null` thay vì `this` (gọi nối chuỗi sẽ NPE) | `breakdownBuilder_isFluent…` |
| `Reservation` | TTL bằng 0 / âm, danh sách rỗng khi gọi `create` trực tiếp | `create_validatesLinesAndTtl` |
| `StockReserver` | Reservation đã kết thúc phải bị từ chối **trước** khi tra kho | `finishedReservation_isRejected…` |
| `Product`, `Colorway` | Getter chưa từng được kiểm tra; `colorway(code)` luôn trả dòng đầu vẫn pass | `ProductTest.Lookup`, `salePrice_isExposedWhenSet` |

## 4. Mutant còn sống — chấp nhận (tương đương)

Đây là những mutant **không đổi hành vi quan sát được**, nên không có test nào diệt được:

| Lớp | Mutant | Vì sao tương đương |
|---|---|---|
| `StockItem.adjust` | `delta < 0` → `delta <= 0` | `delta == 0` đã bị từ chối ở dòng trên |
| `Money.times` | Bỏ kiểm tra `factor < 0` | Kết quả âm bị constructor `Money` từ chối với cùng loại exception |
| `Product` | Bỏ kiểm tra tên rỗng | `Slug.fromName` từ chối tên rỗng với cùng exception |
| `OrderNumber` | Bỏ `validate()` trong `of()`; bỏ `year > 9999`, `seq > MAX` | Constructor gọi lại `validate`; format 4 và 6 chữ số khiến hai điều kiện trên không thể xảy ra |
| `StockReserver.index` | Hàm gộp khi trùng `StockItem` | Dữ liệu từ DB không có SKU trùng |
| `Sku`, `SkuId` | `toString()` trả `""` | Chỉ dùng trong message lỗi/log |

## 5. Cách dùng tiếp

- Khi CI job `mutation` đỏ: mở artifact `mutation-report`, xem các dòng đỏ trong HTML, viết test chặn hành vi đó (không chỉnh ngưỡng).
- Mở rộng phạm vi sang `application` khi có use case (M3).
