package com.strideshop.common.jpa;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

/** Nhận ra ràng buộc nào của DB vừa bị vi phạm, để đổi thành lỗi nghiệp vụ tương ứng. */
public final class ConstraintViolations {

    private ConstraintViolations() {}

    /**
     * @param constraint tên ràng buộc trong migration, ví dụ {@code uk_account_email}
     */
    public static boolean isViolationOf(DataIntegrityViolationException e, String constraint) {
        return e.getCause() instanceof ConstraintViolationException violation
                && constraint.equals(violation.getConstraintName());
    }
}
