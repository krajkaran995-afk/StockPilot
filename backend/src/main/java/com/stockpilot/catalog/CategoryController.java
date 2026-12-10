package com.stockpilot.catalog;

import jakarta.validation.Valid;
import jakarta.transaction.Transactional;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {
    private final CategoryRepository categories;
    public CategoryController(CategoryRepository categories) { this.categories = categories; }

    @GetMapping
    Page<CategoryResponse> findAll(@RequestParam(required = false) String search, Pageable pageable) {
        Page<Category> result = search == null || search.isBlank()
                ? categories.findAll(PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100), pageable.getSort()))
                : categories.findByNameContainingIgnoreCase(search.trim(),
                        PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100), pageable.getSort()));
        return result
                .map(CategoryResponse::from);
    }

    @GetMapping("/{id}")
    CategoryResponse findById(@PathVariable Long id) {
        return CategoryResponse.from(categories.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found.")));
    }

    @PostMapping
    @PreAuthorize("@rbac.canManageCatalog(authentication)")
    CategoryResponse create(@Valid @RequestBody CategoryRequest request) {
        if (categories.existsByNameIgnoreCase(request.name().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A category with this name already exists.");
        }
        return CategoryResponse.from(categories.save(new Category(request.name().trim(), request.description())));
    }

    @PutMapping("/{id}")
    @Transactional
    @PreAuthorize("@rbac.canManageCatalog(authentication)")
    CategoryResponse update(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        Category category = categories.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "Category not found."));
        category.update(request.name().trim(), request.description());
        return CategoryResponse.from(category);
    }

    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("@rbac.canManageCatalog(authentication)")
    void deactivate(@PathVariable Long id) {
        categories.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "Category not found.")).deactivate();
    }

    public record CategoryRequest(@NotBlank @Size(max = 100) String name, @Size(max = 500) String description) {}
    public record CategoryResponse(Long id, String name, String description, boolean active) {
        static CategoryResponse from(Category category) { return new CategoryResponse(category.getId(), category.getName(), category.getDescription(), category.isActive()); }
    }
}
