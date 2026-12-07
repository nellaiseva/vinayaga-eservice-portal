package com.eservice1.servicecategory.service;

import com.eservice1.common.exception.ResourceNotFoundException;
import com.eservice1.service.entity.PortalService;
import com.eservice1.service.repository.PortalServiceRepository;
import com.eservice1.servicecategory.entity.ServiceCategory;
import com.eservice1.servicecategory.repository.ServiceCategoryRepository;
import org.springframework.stereotype.Service;
import com.eservice1.common.exception.ResourceNotFoundException;
import com.eservice1.common.exception.DuplicateResourceException;
import java.util.List;

@Service
public class ServiceCategoryService {

    private final ServiceCategoryRepository categoryRepository;

    private final PortalServiceRepository serviceRepository;

    public ServiceCategoryService(
            ServiceCategoryRepository categoryRepository,
            PortalServiceRepository serviceRepository
    ) {
        this.categoryRepository = categoryRepository;
        this.serviceRepository = serviceRepository;
    }

    public List<ServiceCategory> getAllCategories() {

        return categoryRepository.findAll();

    }

    public ServiceCategory getCategory(Long id) {

        return categoryRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Service category not found."
                        )
                );

    }

    public ServiceCategory createCategory(
            ServiceCategory category
    ) {
        if (categoryRepository.existsByName(category.getName())) {

            throw new DuplicateResourceException(
                    "Category already exists."
            );

        }

        return categoryRepository.save(category);

    }

    public ServiceCategory updateCategory(
            Long id,
            ServiceCategory request
    ) {

        ServiceCategory category =
                categoryRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Service category not found."
                                )
                        );

        category.setName(
                request.getName()
        );

        category.setActive(
                request.getActive()
        );

        category.setServiceIds(
                request.getServiceIds()
        );

        return categoryRepository.save(category);

    }
    public void deleteCategory(Long id) {

        ServiceCategory category = getCategory(id);

        categoryRepository.delete(category);

    }
    public List<ServiceCategory> getActiveCategories() {

        return categoryRepository.findByActiveTrue();

    }

    public Long getCategoryIdForService(Long serviceId) {
        if (!serviceRepository.existsById(serviceId)) {
            throw new ResourceNotFoundException("Service not found.");
        }
        return categoryRepository.findAll().stream()
                .filter(cat -> cat.getServiceIds() != null && cat.getServiceIds().contains(serviceId))
                .map(ServiceCategory::getId)
                .findFirst()
                .orElse(null);
    }

    @org.springframework.transaction.annotation.Transactional
    public Long assignServiceCategory(Long serviceId, Long categoryId) {
        if (!serviceRepository.existsById(serviceId)) {
            throw new ResourceNotFoundException("Service not found.");
        }
        if (categoryId != null && !categoryRepository.existsById(categoryId)) {
            throw new ResourceNotFoundException("Service category not found.");
        }

        List<ServiceCategory> allCategories = categoryRepository.findAll();
        for (ServiceCategory category : allCategories) {
            List<Long> ids = category.getServiceIds();
            if (ids == null) {
                continue;
            }
            boolean contains = ids.contains(serviceId);
            boolean isTarget = categoryId != null && categoryId.equals(category.getId());

            if (isTarget && !contains) {
                ids.add(serviceId);
                categoryRepository.save(category);
            } else if (!isTarget && contains) {
                ids.removeIf(id -> serviceId.equals(id));
                categoryRepository.save(category);
            }
        }
        return categoryId;
    }

}