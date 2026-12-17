package com.strideshop.common.domain.model;

import java.util.Objects;

/**
 * Entity so sánh bằng id: hai object cùng class, cùng id là cùng một thực thể, dù các field khác
 * lệch nhau. Chưa có id thì chỉ bằng chính nó.
 */
public abstract class Entity<T> {

    public abstract T getId();

    @Override
    public boolean equals(Object other) {
        return this == other
                || (other instanceof Entity<?> that
                        && getClass() == that.getClass()
                        && getId() != null
                        && getId().equals(that.getId()));
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(getId());
    }
}
