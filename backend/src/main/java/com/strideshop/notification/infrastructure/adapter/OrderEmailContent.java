package com.strideshop.notification.infrastructure.adapter;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Locale;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.notification.application.dto.OrderEmail;
import com.strideshop.ordering.application.dto.OrderEmailView;

/**
 * Lời của một email đơn hàng (NOTI-01): mọi câu chữ nằm ở đây, mẫu {@code mail/order-update.html}
 * chỉ xếp chỗ. Câu đầu nói chuyện gì vừa xảy ra, câu sau nói khách cần làm gì (hoặc không cần làm
 * gì). Chuỗi ở đây là chữ thường, mẫu escape khi in ra HTML (tên khách tự gõ).
 *
 * @param buttonNote dòng nhỏ dưới nút; {@code null} khi không cần
 * @param trackingNo {@code null} trừ email đã gửi hàng
 */
record OrderEmailContent(
        String subject,
        String headline,
        List<String> paragraphs,
        String trackingNo,
        String link,
        String buttonNote,
        List<Line> lines,
        List<Total> totals,
        String supportEmail) {

    static final Locale VIETNAMESE = Locale.forLanguageTag("vi-VN");

    record Line(String name, String detail, int quantity, String total) {}

    record Total(String label, String amount, boolean grand) {}

    static OrderEmailContent of(OrderEmail email, String linkBase, String supportEmail) {
        OrderEmailView order = email.order();
        String number = order.orderNumber();
        String total = money(order.total());
        boolean cod = "COD".equals(order.paymentMethod());
        String hello = "Chào " + order.recipientName() + ", ";
        List<String> paragraphs = new ArrayList<>();
        String subject;
        String headline;
        switch (email.update()) {
            case CONFIRMED -> {
                subject = "Đã xác nhận đơn hàng " + number;
                headline = "Cảm ơn bạn đã đặt hàng!";
                paragraphs.add(
                        cod
                                ? hello
                                        + "chúng tôi đã nhận đơn "
                                        + number
                                        + " và đang chuẩn bị hàng. Bạn trả "
                                        + total
                                        + " bằng tiền mặt khi nhận hàng."
                                : hello
                                        + "chúng tôi đã nhận thanh toán "
                                        + total
                                        + " cho đơn "
                                        + number
                                        + " và đang chuẩn bị hàng.");
                paragraphs.add("Chúng tôi sẽ báo bạn khi đơn được giao cho đơn vị vận chuyển.");
            }
            case SHIPPED -> {
                subject = "Đơn hàng " + number + " đã được gửi đi";
                headline = "Đơn hàng đang trên đường tới bạn";
                paragraphs.add(hello + "đơn " + number + " đã được giao cho đơn vị vận chuyển.");
                if (cod) {
                    paragraphs.add("Bạn nhớ chuẩn bị " + total + " để trả khi nhận hàng.");
                }
            }
            case DELIVERED -> {
                subject = "Đơn hàng " + number + " đã giao thành công";
                headline = "Đơn hàng đã tới nơi";
                paragraphs.add(
                        hello
                                + "đơn "
                                + number
                                + " đã được giao. Chúc bạn có những buổi tập thật vui với đồ"
                                + " mới!");
            }
            case CANCELLED -> {
                subject = "Đơn hàng " + number + " đã bị hủy";
                headline = "Đơn hàng đã bị hủy";
                paragraphs.add(hello + "đơn " + number + " đã được hủy.");
                // Lúc này tiền mới đang được hoàn, chưa chắc đã về: không viết "đã hoàn".
                paragraphs.add(
                        email.refundOwed()
                                ? "Số tiền "
                                        + total
                                        + " sẽ được hoàn về thẻ bạn đã dùng để thanh toán. Thời"
                                        + " gian tiền về tùy ngân hàng, thường trong 5–10 ngày làm"
                                        + " việc."
                                : "Bạn chưa trả tiền cho đơn này nên không có khoản nào cần"
                                        + " hoàn.");
            }
            default -> throw new IllegalArgumentException("Unknown update " + email.update());
        }
        return new OrderEmailContent(
                subject,
                headline,
                List.copyOf(paragraphs),
                email.trackingNo(),
                link(order, linkBase),
                order.forAccount() ? null : "Nhập email nhận thư này để xem đơn.",
                order.lines().stream()
                        .map(
                                line ->
                                        new Line(
                                                line.productName(),
                                                line.colorName() + " · Size " + line.sizeLabel(),
                                                line.quantity(),
                                                money(line.lineTotal())))
                        .toList(),
                totals(order),
                supportEmail);
    }

    /**
     * Đơn của tài khoản mở trang đơn trong tài khoản; đơn khách vãng lai mở trang tra cứu, có sẵn
     * mã đơn (ORD-13). Mã đơn chỉ có chữ, số và gạch ngang nên không cần mã hóa URL.
     */
    static String link(OrderEmailView order, String linkBase) {
        String base = linkBase.replaceAll("/+$", "");
        return order.forAccount()
                ? base + "/account/orders/" + order.orderNumber()
                : base + "/orders/lookup?number=" + order.orderNumber();
    }

    private static List<Total> totals(OrderEmailView order) {
        List<Total> totals = new ArrayList<>();
        totals.add(new Total("Tạm tính", money(order.subtotal()), false));
        if (order.discount() != null && order.discount().amount() > 0) {
            totals.add(new Total("Giảm giá", "−" + money(order.discount()), false));
        }
        totals.add(
                new Total(
                        "Phí giao hàng",
                        order.shippingFee().amount() == 0 ? "Miễn phí" : money(order.shippingFee()),
                        false));
        totals.add(new Total("Tổng cộng", money(order.total()), true));
        return List.copyOf(totals);
    }

    /** {@code 1830000 VND} → {@code 1.830.000 ₫}, như trang web. */
    static String money(MoneyView money) {
        Currency currency = Currency.getInstance(money.currency());
        NumberFormat format = NumberFormat.getCurrencyInstance(VIETNAMESE);
        format.setCurrency(currency);
        format.setMaximumFractionDigits(currency.getDefaultFractionDigits());
        format.setMinimumFractionDigits(currency.getDefaultFractionDigits());
        return format.format(
                BigDecimal.valueOf(money.amount(), currency.getDefaultFractionDigits()));
    }

    /** Bản chữ thường gửi kèm, cho ứng dụng mail không hiện HTML. */
    String text() {
        StringBuilder out = new StringBuilder(headline).append("\n\n");
        paragraphs.forEach(p -> out.append(p).append("\n\n"));
        if (trackingNo != null) {
            out.append("Mã vận đơn: ").append(trackingNo).append("\n\n");
        }
        out.append("Xem đơn hàng: ").append(link).append('\n');
        if (buttonNote != null) {
            out.append(buttonNote).append('\n');
        }
        out.append('\n');
        lines.forEach(
                line ->
                        out.append(line.name())
                                .append(" (")
                                .append(line.detail())
                                .append(") x")
                                .append(line.quantity())
                                .append(": ")
                                .append(line.total())
                                .append('\n'));
        totals.forEach(t -> out.append(t.label()).append(": ").append(t.amount()).append('\n'));
        out.append("\nCần hỗ trợ? Viết cho ").append(supportEmail).append("\n\nStrideShop\n");
        return out.toString();
    }
}
