package com.strideshop.pricing.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.common.domain.model.Money;
import com.strideshop.pricing.application.dto.PriceQuoteView;
import com.strideshop.pricing.application.dto.QuotePriceCommand;
import com.strideshop.pricing.domain.model.ShippingPolicy;

/** FR-CHK-09, FR-CHK-10: tổng tính ở server, miễn phí giao hàng từ ngưỡng (M3 plan D-5). */
class QuotePriceServiceTest {

    private static final Currency VND = Currency.getInstance("VND");
    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-12-11T00:00:00Z"), ZoneOffset.UTC);

    private final QuotePriceService service =
            new QuotePriceService(
                    new ShippingPolicy(Money.ofMinor(2_000_000, VND), Money.ofMinor(30_000, VND)),
                    CLOCK);

    @ParameterizedTest(name = "{0} × {1} → ship {2}")
    @CsvSource({
        "1999999, 1, 30000", // just under the threshold
        "2000000, 1, 0", // exactly the threshold is free
        "1000000, 3, 0", // over it through quantity
        "500000, 1, 30000",
    })
    void shippingFee_dependsOnThreshold(long unitPrice, int quantity, long expectedFee) {
        PriceQuoteView quote = service.quote(command(line(unitPrice, quantity)));

        long subtotal = unitPrice * quantity;
        assertThat(quote.subtotal()).isEqualTo(vnd(subtotal));
        assertThat(quote.discount()).isEqualTo(vnd(0));
        assertThat(quote.shippingFee()).isEqualTo(vnd(expectedFee));
        assertThat(quote.total()).isEqualTo(vnd(subtotal + expectedFee));
    }

    @Test
    void member_shipsFree() {
        PriceQuoteView quote =
                service.quote(new QuotePriceCommand(List.of(line(100_000, 1)), true));

        assertThat(quote.shippingFee()).isEqualTo(vnd(0));
        assertThat(quote.total()).isEqualTo(vnd(100_000));
    }

    @Test
    void subtotal_addsUpEveryLine() {
        PriceQuoteView quote = service.quote(command(line(700_000, 2), line(450_000, 1)));

        assertThat(quote.subtotal()).isEqualTo(vnd(1_850_000));
        assertThat(quote.total()).isEqualTo(vnd(1_880_000));
    }

    @Test
    void noLines_isRejected() {
        assertThatThrownBy(() -> service.quote(new QuotePriceCommand(List.of(), false)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static QuotePriceCommand command(QuotePriceCommand.Line... lines) {
        return new QuotePriceCommand(List.of(lines), false);
    }

    private static QuotePriceCommand.Line line(long unitPrice, int quantity) {
        return new QuotePriceCommand.Line(
                UUID.randomUUID(), UUID.randomUUID(), vnd(unitPrice), quantity, false);
    }

    private static MoneyView vnd(long amount) {
        return new MoneyView(amount, "VND");
    }
}
