package com.strideshop.ordering.domain.model;

import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.ordering.domain.exception.OrderTotalMismatchException;

/**
 * Các khoản tiền của đơn, do module pricing tính và được kiểm lại ở đây (FR-CHK-09). Bất biến:
 * {@code discount <= subtotal} và {@code total = subtotal - discount + shippingFee}.
 */
public record OrderCharges(Money subtotal, Money discount, Money shippingFee, Money total) {

    public OrderCharges {
        Preconditions.requireNonNull(subtotal, "subtotal");
        Preconditions.requireNonNull(discount, "discount");
        Preconditions.requireNonNull(shippingFee, "shippingFee");
        Preconditions.requireNonNull(total, "total");
        if (discount.isGreaterThan(subtotal)) {
            throw new OrderTotalMismatchException(
                    "Discount " + discount + " exceeds subtotal " + subtotal);
        }
        Money expected = subtotal.minus(discount).plus(shippingFee);
        if (!expected.equals(total)) {
            throw new OrderTotalMismatchException("Total " + total + " should be " + expected);
        }
    }
}
