package com.strideshop.common.domain.model;

/** Entity so sánh bằng id: hai object cùng id là cùng một thực thể. */
public abstract class Entity<ID> {

    public abstract ID getId();

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        Entity<?> other = (Entity<?>) o;
        ID id = getId();
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        ID id = getId();
        return id != null ? id.hashCode() : 0;
    }
}
