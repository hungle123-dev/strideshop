package com.strideshop.payment.application.port.driving;

import com.strideshop.payment.application.dto.ProviderEventCommand;

/** Phản ứng với sự kiện của cổng thanh toán (ORD-06; FR-CHK-07, FR-CHK-08, BD-11, BD-14). */
public interface HandleProviderEventUseCase {

    /**
     * Gọi lại với cùng sự kiện bao nhiêu lần cũng chỉ có tác dụng một lần. Ném lỗi khi chưa xử lý
     * được (lần thử chưa thấy, cổng lỗi lúc hoàn tiền): webhook trả lỗi để cổng gửi lại sau.
     */
    void handle(ProviderEventCommand command);
}
