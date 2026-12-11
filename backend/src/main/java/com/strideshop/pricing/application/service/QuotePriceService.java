package com.strideshop.pricing.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Currency;
import java.util.List;

import org.springframework.stereotype.Service;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.common.domain.model.Money;
import com.strideshop.pricing.application.dto.PriceQuoteView;
import com.strideshop.pricing.application.dto.QuotePriceCommand;
import com.strideshop.pricing.application.port.driving.QuotePriceUseCase;
import com.strideshop.pricing.domain.model.PriceBreakdown;
import com.strideshop.pricing.domain.model.PricedLine;
import com.strideshop.pricing.domain.model.PricingContext;
import com.strideshop.pricing.domain.model.ShippingPolicy;
import com.strideshop.pricing.domain.service.PriceCalculator;

/**
 * Đổi lệnh tính giá sang model của pricing rồi chạy {@link PriceCalculator} (DOM-05). Điều kiện
 * giao hàng lấy từ cấu hình {@code strideshop.pricing.shipping} (M3 plan D-5).
 */
@Service
public class QuotePriceService implements QuotePriceUseCase {

    private final PriceCalculator calculator;
    private final Clock clock;

    public QuotePriceService(ShippingPolicy shippingPolicy, Clock clock) {
        this.calculator = PriceCalculator.standard(shippingPolicy);
        this.clock = clock;
    }

    @Override
    public PriceQuoteView quote(QuotePriceCommand command) {
        List<PricedLine> lines = command.lines().stream().map(QuotePriceService::toPriced).toList();
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("Nothing to price: no lines");
        }
        Currency currency = lines.getFirst().unitPrice().currency();
        PriceBreakdown breakdown =
                calculator.calculate(
                        new PricingContext(
                                lines, command.member(), null, Instant.now(clock), currency));
        return new PriceQuoteView(
                MoneyView.from(breakdown.getSubtotal()),
                MoneyView.from(breakdown.getDiscount()),
                MoneyView.from(breakdown.getShippingFee()),
                MoneyView.from(breakdown.getTotal()));
    }

    private static PricedLine toPriced(QuotePriceCommand.Line line) {
        Money unitPrice =
                Money.ofMinor(
                        line.unitPrice().amount(),
                        Currency.getInstance(line.unitPrice().currency()));
        return new PricedLine(
                line.skuId(),
                line.categoryId(),
                unitPrice,
                line.quantity(),
                line.promotionExcluded());
    }
}
