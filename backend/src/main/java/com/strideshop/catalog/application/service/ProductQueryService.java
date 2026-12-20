package com.strideshop.catalog.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.dto.ProductDetailView;
import com.strideshop.catalog.application.dto.ProductDetailView.ColorwayDetail;
import com.strideshop.catalog.application.dto.ProductDetailView.ColorwaySummary;
import com.strideshop.catalog.application.dto.ProductDetailView.PriceView;
import com.strideshop.catalog.application.dto.ProductDetailView.SizeView;
import com.strideshop.catalog.application.port.driven.ProductRepositoryPort;
import com.strideshop.catalog.application.port.driving.ProductQueryUseCase;
import com.strideshop.catalog.domain.exception.ProductNotFoundException;
import com.strideshop.catalog.domain.model.Colorway;
import com.strideshop.catalog.domain.model.Product;
import com.strideshop.catalog.domain.model.ProductStatus;
import com.strideshop.catalog.domain.model.Sku;
import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.inventory.application.dto.Availability;
import com.strideshop.inventory.application.port.driving.GetAvailabilityUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProductQueryService implements ProductQueryUseCase {

    private final ProductRepositoryPort products;
    private final GetAvailabilityUseCase availability;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<String> releasedCodes(List<String> codes) {
        return products.releasedCodes(codes);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductDetailView getByColorwayCode(String colorwayCode) {
        Product product =
                products.findByColorwayCode(colorwayCode)
                        .filter(p -> p.getStatus() == ProductStatus.PUBLISHED)
                        .orElseThrow(() -> new ProductNotFoundException(colorwayCode));
        Colorway current =
                product.findColorway(colorwayCode)
                        .filter(colorway -> !colorway.isHidden())
                        .orElseThrow(() -> new ProductNotFoundException(colorwayCode));
        // Chỉ cỡ khách thấy: cỡ đã ẩn mà còn tồn không được làm phối màu "còn nhiều" (CAT-09).
        Map<UUID, Availability> levels =
                availability.forColorway(
                        current.getSkus().stream()
                                .filter(sku -> !sku.isHidden())
                                .map(Sku::getId)
                                .toList());
        return new ProductDetailView(
                product.getSlug(),
                product.getName(),
                product.getDescription(),
                product.getLine().name(),
                product.getGender().name(),
                product.getCategoryId(),
                product.getAttributes(),
                toDetail(product, current, levels, Instant.now(clock)),
                product.getColorways().stream()
                        .filter(c -> !c.isHidden() && !c.getCode().equals(colorwayCode))
                        .map(ProductQueryService::toSummary)
                        .toList());
    }

    private static ColorwayDetail toDetail(
            Product product, Colorway colorway, Map<UUID, Availability> levels, Instant now) {
        List<SizeView> sizes =
                colorway.getSkus().stream()
                        .filter(sku -> !sku.isHidden())
                        .map(
                                sku ->
                                        new SizeView(
                                                sku.getId(),
                                                sku.getSize().label(),
                                                levels.get(sku.getId()).name()))
                        .toList();
        PriceView price =
                new PriceView(
                        MoneyView.from(colorway.getListPrice()),
                        MoneyView.from(colorway.getSalePrice()),
                        colorway.discountPercent().isPresent()
                                ? colorway.discountPercent().getAsInt()
                                : null);
        List<String> badges =
                product.badgesOf(colorway, now).stream().map(Enum::name).sorted().toList();
        return new ColorwayDetail(
                colorway.getCode(),
                colorway.getColorName(),
                colorway.getImages(),
                price,
                badges,
                sizes);
    }

    private static ColorwaySummary toSummary(Colorway colorway) {
        String firstImage = colorway.getImages().isEmpty() ? null : colorway.getImages().getFirst();
        return new ColorwaySummary(colorway.getCode(), colorway.getColorName(), firstImage);
    }
}
