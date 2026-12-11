package com.strideshop.ordering.application.port.driving;

import com.strideshop.ordering.application.dto.CheckoutQuoteView;
import com.strideshop.ordering.application.dto.QuoteCheckoutCommand;

/** Tính thử tổng tiền của giỏ hiện tại trước khi đặt (ORD-02). Không giữ hàng, không ghi gì. */
public interface QuoteCheckoutUseCase {

    /**
     * @throws com.strideshop.ordering.domain.exception.CartEmptyException giỏ rỗng hoặc không có
     * @throws com.strideshop.ordering.domain.exception.CartItemUnavailableException giỏ có dòng của
     *     sản phẩm đã ngừng bán
     */
    CheckoutQuoteView quote(QuoteCheckoutCommand command);
}
