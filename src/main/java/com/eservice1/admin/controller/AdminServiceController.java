package com.eservice1.admin.controller;

import com.eservice1.service.entity.PortalService;
import com.eservice1.service.service.PortalServiceService;
import com.eservice1.servicecategory.service.ServiceCategoryService;
import org.springframework.web.bind.annotation.*;
import com.eservice1.service.dto.CreateServiceRequest;
import jakarta.validation.Valid;
import com.eservice1.common.dto.PageResponseDTO;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/admin/services")
@PreAuthorize("hasAuthority('OWNER')")
public class AdminServiceController {

    private final PortalServiceService service;
    private final ServiceCategoryService categoryService;

    public AdminServiceController(
            PortalServiceService service,
            ServiceCategoryService categoryService) {
        this.service = service;
        this.categoryService = categoryService;
    }
    @PostMapping
    public PortalService createService(

            @Valid
            @RequestBody
            CreateServiceRequest request

    ) {

        return service.createService(request);

    }


    @GetMapping
    public PageResponseDTO<PortalService> getAllServices(

            @RequestParam(defaultValue = "0") int page,

            @RequestParam(defaultValue = "10") int size,

            @RequestParam(required = false) String search

    ) {

        return service.getAll(
                page,
                size,
                search
        );
    }
    @DeleteMapping("/{id}")
    public void deleteService(@PathVariable Long id) {
       // System.out.println("DELETE CONTROLLER HIT");

        service.delete(id);
    }
    @PutMapping("/{id}")
    public PortalService updateService(

            @PathVariable Long id,

            @Valid
            @RequestBody CreateServiceRequest request

    ) {

        PortalService serviceToUpdate =
                service.getById(id);

        serviceToUpdate.setServiceName(
                request.getServiceName()
        );

        serviceToUpdate.setDescription(
                request.getDescription()
        );

        serviceToUpdate.setActive(
                request.getActive()
        );

        return service.save(serviceToUpdate);

    }
    @GetMapping("/{id}")
    public PortalService getService(
            @PathVariable Long id) {

        return service.getById(id);

    }

    @GetMapping("/{id}/category")
    public Map<String, Object> getServiceCategory(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        result.put("categoryId", categoryService.getCategoryIdForService(id));
        return result;
    }

    @PutMapping("/{id}/category")
    public Map<String, Object> updateServiceCategory(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Long> payload) {
        Long categoryId = payload != null ? payload.get("categoryId") : null;
        Long assigned = categoryService.assignServiceCategory(id, categoryId);
        Map<String, Object> result = new HashMap<>();
        result.put("categoryId", assigned);
        return result;
    }
}





























































































































































































































































































