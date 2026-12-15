package com.strideshop.ordering.infrastructure.adapter;

import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
import com.strideshop.common.jpa.ConstraintViolations;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.domain.exception.CartAlreadyOrderedException;
import com.strideshop.ordering.domain.exception.CheckoutInProgressException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderCharges;
import com.strideshop.ordering.domain.model.OrderLine;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.ordering.domain.model.StatusChange;
import com.strideshop.ordering.infrastructure.persistence.entity.OrderJpaEntity;
import com.strideshop.ordering.infrastructure.persistence.entity.OrderLineJpaEmbeddable;
import com.strideshop.ordering.infrastructure.persistence.entity.StatusChangeJpaEmbeddable;
import com.strideshop.ordering.infrastructure.persistence.repository.OrderJpaRepository;

import lombok.RequiredArgsConstructor;

/**
 * Lưu và dựng lại {@link Order} (TD-06): tự map entity ↔ domain, không class mapper. Dòng hàng chỉ
 * ghi lúc tạo (ảnh chụp, FR-ORD-02); lịch sử trạng thái chỉ thêm vào cuối (FR-ORD-03).
 */
@Component
@RequiredArgsConstructor
public class OrderPersistenceAdapter implements OrderRepositoryPort {

    private static final String PENDING_CART_CONSTRAINT = "uk_orders_pending_cart";
    private static final String CART_VERSION_CONSTRAINT = "uk_orders_cart_version";

    private final OrderJpaRepository orders;

    @Override
    @Transactional
    public Order save(Order order) {
        OrderJpaEntity entity = orders.findById(order.getId()).orElseGet(OrderJpaEntity::new);
        if (entity.getId() == null) {
            copyPlacedFields(order, entity);
        }
        entity.setStatus(order.getStatus());
        entity.setPaymentRef(order.getPaymentRef());
        entity.setTrackingNo(order.getTrackingNo());
        entity.setDeliveredAt(order.getDeliveredAt());
        entity.setRefundRequired(order.isRefundRequired());
        List<StatusChange> history = order.getHistory();
        for (int i = entity.getHistory().size(); i < history.size(); i++) {
            StatusChange change = history.get(i);
            entity.getHistory()
                    .add(
                            new StatusChangeJpaEmbeddable(
                                    change.from(),
                                    change.to(),
                                    change.at(),
                                    change.note(),
                                    change.by()));
        }
        try {
            // Flush ngay: thay đơn (BD-09) UPDATE đơn cũ rồi INSERT đơn mới trong một transaction,
            // còn Hibernate để tới commit thì INSERT trước UPDATE và vấp uk_orders_pending_cart.
            return toDomain(orders.saveAndFlush(entity));
        } catch (DataIntegrityViolationException e) {
            if (ConstraintViolations.isViolationOf(e, PENDING_CART_CONSTRAINT)) {
                throw new CheckoutInProgressException(order.getCartId());
            }
            if (ConstraintViolations.isViolationOf(e, CART_VERSION_CONSTRAINT)) {
                throw new CartAlreadyOrderedException(order.getCartId());
            }
            throw e;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Order> findByNumber(OrderNumber number) {
        return orders.findByOrderNumber(number.value()).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Order> findById(UUID id) {
        return orders.findById(id).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Order> findPendingByCartId(UUID cartId) {
        return orders.findPendingByCartId(cartId).stream().map(this::toDomain).toList();
    }

    /** Những gì cố định từ lúc đặt: mã, khách, địa chỉ, tiền, dòng hàng, quyền xem của guest. */
    private static void copyPlacedFields(Order order, OrderJpaEntity entity) {
        entity.setId(order.getId());
        entity.setOrderNumber(order.getNumber().value());
        entity.setCustomerId(order.getCustomerId());
        entity.setCartId(order.getCartId());
        entity.setCartVersion(order.getCartVersion());
        entity.setEmail(order.getEmail().value());
        ShippingAddress address = order.getShippingAddress();
        entity.setShipFullName(address.fullName());
        entity.setShipPhone(address.phone());
        entity.setShipLine1(address.line1());
        entity.setShipLine2(address.line2());
        entity.setShipWard(address.ward());
        entity.setShipDistrict(address.district());
        entity.setShipProvince(address.province());
        OrderCharges charges = order.getCharges();
        entity.setCurrency(charges.total().currency().getCurrencyCode());
        entity.setSubtotal(charges.subtotal().amountMinor());
        entity.setDiscount(charges.discount().amountMinor());
        entity.setShippingFee(charges.shippingFee().amountMinor());
        entity.setTotal(charges.total().amountMinor());
        entity.setPaymentMethod(order.getPaymentMethod());
        entity.setPlacedAt(order.getPlacedAt());
        entity.setAccessTokenHash(order.getAccessTokenHash());
        order.getLines()
                .forEach(
                        line ->
                                entity.getLines()
                                        .add(
                                                new OrderLineJpaEmbeddable(
                                                        line.skuId(),
                                                        line.productName(),
                                                        line.colorName(),
                                                        line.sizeLabel(),
                                                        line.imageUrl(),
                                                        line.unitPrice().amountMinor(),
                                                        line.quantity())));
    }

    private Order toDomain(OrderJpaEntity entity) {
        Currency currency = Currency.getInstance(entity.getCurrency());
        return Order.builder()
                .id(entity.getId())
                .number(new OrderNumber(entity.getOrderNumber()))
                .customerId(entity.getCustomerId())
                .cartId(entity.getCartId())
                .cartVersion(entity.getCartVersion())
                .email(new Email(entity.getEmail()))
                .shippingAddress(
                        new ShippingAddress(
                                entity.getShipFullName(),
                                entity.getShipPhone(),
                                entity.getShipLine1(),
                                entity.getShipLine2(),
                                entity.getShipWard(),
                                entity.getShipDistrict(),
                                entity.getShipProvince()))
                .lines(
                        entity.getLines().stream()
                                .map(
                                        row ->
                                                new OrderLine(
                                                        row.getSkuId(),
                                                        row.getProductName(),
                                                        row.getColorName(),
                                                        row.getSizeLabel(),
                                                        row.getImageUrl(),
                                                        Money.ofMinor(row.getUnitPrice(), currency),
                                                        row.getQuantity()))
                                .toList())
                .charges(
                        new OrderCharges(
                                Money.ofMinor(entity.getSubtotal(), currency),
                                Money.ofMinor(entity.getDiscount(), currency),
                                Money.ofMinor(entity.getShippingFee(), currency),
                                Money.ofMinor(entity.getTotal(), currency)))
                .paymentMethod(entity.getPaymentMethod())
                .placedAt(entity.getPlacedAt())
                .status(entity.getStatus())
                .paymentRef(entity.getPaymentRef())
                .trackingNo(entity.getTrackingNo())
                .deliveredAt(entity.getDeliveredAt())
                .refundRequired(entity.isRefundRequired())
                .accessTokenHash(entity.getAccessTokenHash())
                .history(
                        entity.getHistory().stream()
                                .map(
                                        row ->
                                                new StatusChange(
                                                        row.getFromStatus(),
                                                        row.getToStatus(),
                                                        row.getChangedAt(),
                                                        row.getNote(),
                                                        row.getChangedBy()))
                                .toList())
                .build();
    }
}
