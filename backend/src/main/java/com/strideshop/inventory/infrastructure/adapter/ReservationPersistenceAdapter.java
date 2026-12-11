package com.strideshop.inventory.infrastructure.adapter;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.inventory.application.port.driven.ReservationRepositoryPort;
import com.strideshop.inventory.domain.model.Reservation;
import com.strideshop.inventory.domain.model.ReservationLine;
import com.strideshop.inventory.infrastructure.persistence.entity.ReservationJpaEntity;
import com.strideshop.inventory.infrastructure.persistence.entity.ReservationLineJpaEmbeddable;
import com.strideshop.inventory.infrastructure.persistence.repository.ReservationJpaRepository;

import lombok.RequiredArgsConstructor;

/** Lưu và dựng lại {@link Reservation} (TD-06): tự map entity ↔ domain, không class mapper. */
@Component
@RequiredArgsConstructor
public class ReservationPersistenceAdapter implements ReservationRepositoryPort {

    private final ReservationJpaRepository reservations;

    @Override
    @Transactional
    public Reservation save(Reservation reservation) {
        ReservationJpaEntity entity =
                reservations.findById(reservation.getId()).orElseGet(ReservationJpaEntity::new);
        if (entity.getId() == null) {
            entity.setId(reservation.getId());
            entity.setOrderId(reservation.getOrderId());
            entity.setCreatedAt(reservation.getCreatedAt());
            entity.setExpiresAt(reservation.getExpiresAt());
            reservation
                    .getLines()
                    .forEach(
                            line ->
                                    entity.getLines()
                                            .add(
                                                    new ReservationLineJpaEmbeddable(
                                                            line.skuId(), line.quantity())));
        }
        entity.setStatus(reservation.getStatus());
        return toDomain(reservations.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Reservation> findByOrderId(UUID orderId) {
        return reservations.findByOrderId(orderId).map(this::toDomain);
    }

    private Reservation toDomain(ReservationJpaEntity entity) {
        return Reservation.builder()
                .id(entity.getId())
                .orderId(entity.getOrderId())
                .lines(
                        entity.getLines().stream()
                                .map(row -> new ReservationLine(row.getSkuId(), row.getQuantity()))
                                .toList())
                .createdAt(entity.getCreatedAt())
                .expiresAt(entity.getExpiresAt())
                .status(entity.getStatus())
                .build();
    }
}
