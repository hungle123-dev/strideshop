package com.strideshop.catalog.domain.model;

import java.util.UUID;

import com.strideshop.catalog.domain.exception.InvalidCategoryException;
import com.strideshop.common.domain.model.AggregateRoot;
import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.common.domain.util.StringUtils;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Một nút trong cây danh mục Gender › Category › Sub-category (FR-CAT-01).
 *
 * <p>Hai khoá dẫn xuất từ tên và cha:
 *
 * <ul>
 *   <li>{@code path} = path của cha + "/" + slug của tên, ví dụ {@code men/shoes/running}: lấy cả
 *       cây con bằng {@code LIKE 'men/shoes%'}.
 *   <li>{@code slug} = slug của cha + "-" + slug của tên, ví dụ {@code men-shoes-running}: duy nhất
 *       toàn hệ thống, dùng trong URL và bộ lọc {@code ?category=}.
 * </ul>
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Category extends AggregateRoot<UUID> {

    private UUID id;

    /** {@code null} với danh mục gốc. */
    private UUID parentId;

    private String slug;
    private String name;
    private String path;
    private int sortOrder;

    /**
     * Ẩn khỏi menu cùng cả cây con. Sản phẩm bên trong không đổi: muốn ngừng bán thì ẩn sản phẩm.
     */
    private boolean hidden;

    /** Bản đang lưu trong DB; admin gửi lại số này khi sửa (ADM-01). */
    private long version;

    @Builder
    private static Category rehydrate(
            UUID id,
            UUID parentId,
            String slug,
            String name,
            String path,
            int sortOrder,
            boolean hidden,
            long version) {
        Category category = new Category();
        category.id = id;
        category.parentId = parentId;
        category.slug = slug;
        category.name = name;
        category.path = path;
        category.sortOrder = sortOrder;
        category.hidden = hidden;
        category.version = version;
        return category;
    }

    public static Category root(String name, int sortOrder) {
        String segment = segmentOf(name);
        return Category.builder()
                .id(UUID.randomUUID())
                .slug(segment)
                .name(name.strip())
                .path(segment)
                .sortOrder(sortOrder)
                .build();
    }

    public static Category childOf(Category parent, String name, int sortOrder) {
        Preconditions.requireNonNull(parent, "parent");
        String segment = segmentOf(name);
        return Category.builder()
                .id(UUID.randomUUID())
                .parentId(parent.id)
                .slug(parent.slug + "-" + segment)
                .name(name.strip())
                .path(parent.path + "/" + segment)
                .sortOrder(sortOrder)
                .build();
    }

    /**
     * Đổi tên hiển thị, thứ tự, ẩn/hiện. {@code slug} và {@code path} giữ nguyên dù tên đổi: chúng
     * nằm trong URL đã chia sẻ và trong path của cả cây con.
     */
    public void edit(String newName, int newSortOrder, boolean newHidden) {
        name = Preconditions.requireNotBlank(newName, "name").strip();
        sortOrder = newSortOrder;
        hidden = newHidden;
    }

    public boolean isRoot() {
        return parentId == null;
    }

    private static String segmentOf(String name) {
        Preconditions.requireNotBlank(name, "name");
        String segment = StringUtils.toSlug(name);
        if (segment.isEmpty()) {
            throw new InvalidCategoryException("Category name needs at least one letter or digit");
        }
        return segment;
    }
}
