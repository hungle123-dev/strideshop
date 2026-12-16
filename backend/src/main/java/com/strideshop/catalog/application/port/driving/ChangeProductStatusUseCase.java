package com.strideshop.catalog.application.port.driving;

import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.dto.ChangeProductStatusCommand;

/** Đưa sản phẩm ra bán hoặc ngừng bán. */
public interface ChangeProductStatusUseCase {

    /** Từ DRAFT hoặc ARCHIVED; thiếu ảnh hay size thì 409. */
    AdminProductView publish(ChangeProductStatusCommand command);

    /** Ẩn khỏi cửa hàng; đơn đã đặt không bị ảnh hưởng, publish lại được. */
    AdminProductView archive(ChangeProductStatusCommand command);
}
