package com.strideshop.common.application;

/**
 * Một use case ghi: nhận một {@code …Command}, trả một {@code …View}. Mỗi use case ghi là một
 * interface trong {@code <module>/application/port/driving} kế thừa interface này; controller chỉ
 * phụ thuộc interface, không phụ thuộc service.
 */
@FunctionalInterface
public interface UseCase<I, O> {

    O execute(I input);
}
