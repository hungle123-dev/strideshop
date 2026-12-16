package com.strideshop.catalog.application.service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.dto.CategoryNodeView;
import com.strideshop.catalog.application.port.driven.CategoryRepositoryPort;
import com.strideshop.catalog.application.port.driving.CategoryQueryUseCase;
import com.strideshop.catalog.domain.model.Category;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CategoryQueryService implements CategoryQueryUseCase {

    /** Thứ tự anh em: {@code sortOrder}, bằng nhau thì theo tên để kết quả luôn cố định. */
    private static final Comparator<Category> SIBLING_ORDER =
            Comparator.comparingInt(Category::getSortOrder).thenComparing(Category::getName);

    private final CategoryRepositoryPort categories;

    /**
     * Đọc mọi danh mục một lần rồi dựng cây trong bộ nhớ: cây menu chỉ vài trăm nút, một câu SQL rẻ
     * hơn đệ quy từng cấp.
     */
    @Override
    @Transactional(readOnly = true)
    public List<CategoryNodeView> getTree() {
        // Cha bị ẩn thì cả cây con biến mất theo: không có đường nào từ gốc tới nó.
        List<Category> all =
                categories.findAll().stream().filter(category -> !category.isHidden()).toList();
        Map<UUID, List<Category>> childrenByParent =
                all.stream()
                        .filter(category -> !category.isRoot())
                        .collect(Collectors.groupingBy(Category::getParentId));
        return all.stream()
                .filter(Category::isRoot)
                .sorted(SIBLING_ORDER)
                .map(root -> toNode(root, childrenByParent))
                .toList();
    }

    private static CategoryNodeView toNode(
            Category category, Map<UUID, List<Category>> childrenByParent) {
        List<CategoryNodeView> children =
                childrenByParent.getOrDefault(category.getId(), List.of()).stream()
                        .sorted(SIBLING_ORDER)
                        .map(child -> toNode(child, childrenByParent))
                        .toList();
        return new CategoryNodeView(
                category.getId(),
                category.getSlug(),
                category.getName(),
                category.getPath(),
                children);
    }
}
