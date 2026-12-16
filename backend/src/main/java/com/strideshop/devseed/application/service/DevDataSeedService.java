package com.strideshop.devseed.application.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.domain.model.Badge;
import com.strideshop.catalog.domain.model.Category;
import com.strideshop.catalog.domain.model.Colorway;
import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.Product;
import com.strideshop.catalog.domain.model.ProductLine;
import com.strideshop.catalog.domain.model.Size;
import com.strideshop.catalog.domain.model.Sku;
import com.strideshop.common.domain.model.Money;
import com.strideshop.devseed.application.dto.SeedProduct;
import com.strideshop.devseed.application.dto.SeedReport;
import com.strideshop.devseed.application.port.driven.SeedDatabasePort;
import com.strideshop.devseed.application.port.driving.SeedDevDataUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Dữ liệu giả cho dev và đo hiệu năng PLP (CAT-07): 2–4 colorway × 8 size mỗi sản phẩm, kèm tồn kho
 * (~15% SKU hết hàng), ~30% colorway sale, ~3% sản phẩm để DRAFT.
 *
 * <p>Sản phẩm dựng qua domain nên luôn hợp lệ. Ngày phát hành tính lùi từ hôm nay để luôn có sản
 * phẩm NEW. Tên, ảnh đều bịa, không dùng thương hiệu thật.
 *
 * <p>Ảnh là SVG giữ chỗ do frontend vẽ (WEB-08, D-4): {@code
 * {image-base-url}/{shoe|apparel}/{màu}/{mã colorway}/{n}.svg}, {@code màu} là các họ màu của
 * colorway nối bằng {@code -} theo thứ tự chữ cái (ví dụ {@code black-white}).
 *
 * <p>Công cụ dev, không phải module nghiệp vụ: được đọc domain của catalog và ghi bảng của catalog
 * lẫn inventory.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DevDataSeedService implements SeedDevDataUseCase {

    private static final Currency VND = Currency.getInstance("VND");
    private static final List<String> SHOE_SIZES =
            List.of("39", "40", "40 2/3", "41 1/3", "42", "42 2/3", "43 1/3", "44");
    private static final List<Integer> SHOE_ORDER = List.of(390, 400, 407, 413, 420, 427, 433, 440);
    private static final List<String> APPAREL_SIZES =
            List.of("XS", "S", "M", "L", "XL", "2XL", "3XL", "4XL");
    private static final String[] ADJECTIVES = {
        "Aero", "Swift", "Nova", "Terra", "Pulse", "Volt", "Drift", "Apex", "Flux", "Zen", "Echo",
        "Orbit"
    };
    private static final String[] SHOE_NOUNS = {
        "Runner", "Glide", "Court", "Strike", "Trail", "Dash"
    };
    private static final String[] APPAREL_NOUNS = {
        "Tee", "Hoodie", "Track Pant", "Jacket", "Short"
    };
    private static final List<Map.Entry<String, Set<String>>> COLORS =
            List.of(
                    Map.entry("Midnight Black", Set.of("black")),
                    Map.entry("Arctic White", Set.of("white")),
                    Map.entry("Black / White", Set.of("black", "white")),
                    Map.entry("Harbor Navy", Set.of("blue")),
                    Map.entry("Ember Red", Set.of("red")),
                    Map.entry("Slate Grey", Set.of("grey")),
                    Map.entry("Citrus Lime", Set.of("green", "yellow")),
                    Map.entry("Blush Pink", Set.of("pink")),
                    Map.entry("Dune Beige", Set.of("beige")),
                    Map.entry("Royal Blue / White", Set.of("blue", "white")));

    private final SeedDatabasePort database;
    private final Clock clock;

    @Value("${strideshop.seed.image-base-url:/seed-img}")
    private String imageBaseUrl;

    @Override
    @Transactional
    public SeedReport seed(int productCount, long randomSeed) {
        int existing = database.countProducts();
        if (existing > 0) {
            log.info("seed.skipped catalog already has {} products", existing);
            return SeedReport.skipped(existing);
        }
        long start = System.nanoTime();
        Random random = new Random(randomSeed);
        List<Category> categories = new ArrayList<>();
        List<Leaf> leaves = buildCategories(categories);
        database.insertCategories(categories);

        List<SeedProduct> products = new ArrayList<>(productCount);
        for (int i = 0; i < productCount; i++) {
            products.add(buildProduct(i, leaves.get(random.nextInt(leaves.size())), random));
        }
        database.insertProducts(products);

        int colorways = 0;
        int skus = 0;
        for (SeedProduct p : products) {
            colorways += p.soldCountByColorway().size();
            skus += p.onHandBySku().size();
        }
        long millis = Duration.ofNanos(System.nanoTime() - start).toMillis();
        log.info(
                "seed.done products={} colorways={} skus={} in {} ms",
                productCount,
                colorways,
                skus,
                millis);
        return new SeedReport(false, productCount, colorways, skus, millis);
    }

    String imageUrl(boolean shoes, Set<String> colorFamilies, String code, int n) {
        String colors = colorFamilies.stream().sorted().collect(Collectors.joining("-"));
        return "%s/%s/%s/%s/%d.svg"
                .formatted(imageBaseUrl, shoes ? "shoe" : "apparel", colors, code, n);
    }

    /** Danh mục lá sản phẩm được gắn vào, kèm thông tin để chọn size và sport. */
    private record Leaf(Category category, Gender gender, boolean shoes, String sport) {}

    /** Tên hiển thị. Slug vẫn sinh từ tên tiếng Anh, nên URL và liên kết trên web không đổi. */
    private static final Map<String, String> CATEGORY_LABELS =
            Map.ofEntries(
                    Map.entry("Men", "Nam"),
                    Map.entry("Women", "Nữ"),
                    Map.entry("Kids", "Trẻ em"),
                    Map.entry("Shoes", "Giày"),
                    Map.entry("Clothing", "Quần áo"),
                    Map.entry("Running", "Giày chạy bộ"),
                    Map.entry("Lifestyle", "Giày hằng ngày"),
                    Map.entry("Football", "Giày bóng đá"),
                    Map.entry("Basketball", "Giày bóng rổ"),
                    Map.entry("Training", "Giày tập luyện"),
                    Map.entry("Tops", "Áo"),
                    Map.entry("Pants", "Quần"),
                    Map.entry("Jackets", "Áo khoác"));

    /** Men/Women/Kids › Shoes (5 môn) và Clothing (3 loại): 33 danh mục, 24 lá. */
    private static List<Leaf> buildCategories(List<Category> all) {
        List<Leaf> leaves = new ArrayList<>();
        Map<String, Gender> roots =
                Map.of("Men", Gender.MEN, "Women", Gender.WOMEN, "Kids", Gender.KIDS);
        int rootOrder = 0;
        for (String rootName : List.of("Men", "Women", "Kids")) {
            Category root = Category.root(rootName, rootOrder++);
            Category shoes = Category.childOf(root, "Shoes", 1);
            Category apparel = Category.childOf(root, "Clothing", 2);
            all.addAll(List.of(root, shoes, apparel));
            int order = 0;
            for (String sport :
                    List.of("Running", "Lifestyle", "Football", "Basketball", "Training")) {
                Category leaf = Category.childOf(shoes, sport, order++);
                all.add(leaf);
                leaves.add(new Leaf(leaf, roots.get(rootName), true, sport.toLowerCase()));
            }
            order = 0;
            for (String type : List.of("Tops", "Pants", "Jackets")) {
                Category leaf = Category.childOf(apparel, type, order++);
                all.add(leaf);
                leaves.add(new Leaf(leaf, roots.get(rootName), false, null));
            }
        }
        all.forEach(c -> c.edit(CATEGORY_LABELS.get(c.getName()), c.getSortOrder(), false));
        return leaves;
    }

    private SeedProduct buildProduct(int index, Leaf leaf, Random random) {
        String[] nouns = leaf.shoes() ? SHOE_NOUNS : APPAREL_NOUNS;
        String name =
                ADJECTIVES[random.nextInt(ADJECTIVES.length)]
                        + " "
                        + nouns[random.nextInt(nouns.length)]
                        + " "
                        + (100 + index);
        Gender gender = random.nextInt(20) == 0 ? Gender.UNISEX : leaf.gender();
        ProductLine line = ProductLine.values()[random.nextInt(ProductLine.values().length)];
        Product product = Product.draft(name, line, gender, leaf.category().getId());
        product.describe("Seed product " + (index + 1) + ".");
        String sport =
                leaf.sport() != null
                        ? leaf.sport()
                        : List.of("running", "training", "lifestyle").get(random.nextInt(3));
        product.setAttribute("sport", sport);

        long basePrice =
                leaf.shoes()
                        ? 1_500_000 + 10_000L * random.nextInt(351)
                        : 500_000 + 10_000L * random.nextInt(151);
        int colorwayCount = 2 + random.nextInt(3);
        for (int c = 0; c < colorwayCount; c++) {
            Map.Entry<String, Set<String>> color = COLORS.get(random.nextInt(COLORS.size()));
            String code = "SX%05d%d".formatted(index, c);
            Colorway colorway =
                    product.addColorway(
                            code, color.getKey(), color.getValue(), Money.ofMinor(basePrice, VND));
            if (random.nextInt(10) < 3) {
                long sale = basePrice * (50 + random.nextInt(41)) / 100 / 10_000 * 10_000;
                colorway.changePrice(Money.ofMinor(basePrice, VND), Money.ofMinor(sale, VND));
            }
            int images = 2 + random.nextInt(3);
            for (int n = 1; n <= images; n++) {
                colorway.addImage(imageUrl(leaf.shoes(), color.getValue(), code, n));
            }
            if (random.nextInt(10) == 0) {
                colorway.addBadge(Badge.BEST_SELLER);
            }
            if (random.nextInt(20) == 0) {
                colorway.addBadge(Badge.TRENDING);
            }
            for (int s = 0; s < 8; s++) {
                colorway.addSku(
                        leaf.shoes()
                                ? new Size(SHOE_SIZES.get(s), SHOE_ORDER.get(s))
                                : new Size(APPAREL_SIZES.get(s), s));
            }
        }
        if (random.nextInt(100) >= 3) { // ~3% stay DRAFT so the PLP has something to hide
            product.publish(Instant.now(clock).minus(Duration.ofDays(random.nextInt(730))));
        }
        return withMetrics(product, random);
    }

    private static SeedProduct withMetrics(Product product, Random random) {
        BigDecimal avgRating = BigDecimal.valueOf(30 + random.nextInt(21), 1);
        int reviewCount = random.nextInt(500);
        Map<UUID, Integer> sold = new HashMap<>();
        Map<UUID, Integer> onHand = new HashMap<>();
        for (Colorway c : product.getColorways()) {
            sold.put(
                    c.getId(),
                    random.nextInt(10) == 0 ? random.nextInt(5_000) : random.nextInt(300));
            for (Sku s : c.getSkus()) {
                onHand.put(s.getId(), random.nextInt(100) < 15 ? 0 : 1 + random.nextInt(30));
            }
        }
        return new SeedProduct(product, avgRating, reviewCount, sold, onHand);
    }
}
