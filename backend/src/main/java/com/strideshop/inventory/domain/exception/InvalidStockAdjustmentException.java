package com.strideshop.inventory.domain.exception;

import com.strideshop.common.domain.error.ValidationException;

public class InvalidStockAdjustmentException extends ValidationException {

    public InvalidStockAdjustmentException(String message) {
        super("INVALID_STOCK_ADJUSTMENT", message);
    }
}
