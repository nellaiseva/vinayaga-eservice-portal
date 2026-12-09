package com.eservice1.submission.service;

import com.eservice1.common.exception.InvalidOperationException;
import com.eservice1.common.exception.ResourceNotFoundException;
import com.eservice1.employee.entity.Employee;
import com.eservice1.employee.entity.Task;
import com.eservice1.employee.repository.EmployeeRepository;
import com.eservice1.employee.repository.TaskRepository;
import com.eservice1.submission.entity.CustomerRequest;
import com.eservice1.submission.entity.UploadedDocument;
import com.eservice1.submission.repository.CustomerRequestRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
public class RequestAccessService {

    private final CustomerRequestRepository requestRepository;
    private final TaskRepository taskRepository;
    private final EmployeeRepository employeeRepository;

    public RequestAccessService(
            CustomerRequestRepository requestRepository,
            TaskRepository taskRepository,
            EmployeeRepository employeeRepository) {

        this.requestRepository = requestRepository;
        this.taskRepository = taskRepository;
        this.employeeRepository = employeeRepository;
    }

    /**
     * Enforces READ access to a customer request and its associated read-only views
     * (documents, document status, downloads/previews, receipts, form responses).
     * Allowed for OWNER, the owning CUSTOMER, or any authenticated active EMPLOYEE.
     */
    public CustomerRequest requireRequestAccess(
            Long requestId,
            Authentication authentication) {

        CustomerRequest request = requestRepository.findById(requestId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Request not found."));

        if (hasAuthority(authentication, "OWNER")
                || isRequestCustomer(request, authentication)
                || isActiveEmployee(authentication)) {
            return request;
        }

        throw new AccessDeniedException("You are not authorized to access this request.");
    }

    /**
     * Enforces WRITE access for uploading/modifying customer-side request documents.
     * Allowed only for OWNER, the owning CUSTOMER, or the assigned active EMPLOYEE.
     */
    public CustomerRequest requireCustomerDocumentUploadAccess(
            Long requestId,
            Authentication authentication) {

        CustomerRequest request = requestRepository.findById(requestId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Request not found."));

        if (hasAuthority(authentication, "OWNER")
                || isRequestCustomer(request, authentication)
                || isAssignedEmployee(request, authentication)) {
            return request;
        }

        throw new AccessDeniedException("You are not authorized to upload documents for this request.");
    }

    /**
     * Enforces access for employee-wide endpoints (request listing, stats, details lookup).
     * Rejects unauthenticated users, customers, missing employee profiles, and inactive employees.
     */
    public Employee requireActiveEmployeeOrOwnerAccess(Authentication authentication) {
        if (hasAuthority(authentication, "OWNER")) {
            return null;
        }
        if (hasAuthority(authentication, "EMPLOYEE")) {
            Employee employee = employeeRepository.findByPhoneNumber(authentication.getName());
            if (employee != null && !Boolean.FALSE.equals(employee.getActive())) {
                return employee;
            }
        }
        throw new AccessDeniedException("Active employee or owner access is required.");
    }

    public CustomerRequest requirePaymentAccess(
            Long requestId,
            Authentication authentication) {

        CustomerRequest request = requestRepository.findById(requestId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Request not found."));

        if (hasAuthority(authentication, "OWNER")
                || isAssignedEmployee(request, authentication)) {
            return request;
        }

        throw new AccessDeniedException("You are not authorized to update this payment.");
    }

    public CustomerRequest requireCustomerRequestAccess(
            Long requestId,
            Authentication authentication) {

        CustomerRequest request = requestRepository.findById(requestId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Request not found."));

        if (isRequestCustomer(request, authentication)) {
            return request;
        }

        throw new AccessDeniedException("You are not authorized to modify this request.");
    }

    public void requireReceiptUploadAccess(
            Long taskId,
            Authentication authentication) {

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found."));

        if (hasAuthority(authentication, "OWNER")
                || isAssignedEmployee(task.getRequest(), authentication)) {
            return;
        }

        throw new AccessDeniedException("You are not authorized to upload this receipt.");
    }

    public void requireCustomerPhone(
            String phoneNumber,
            Authentication authentication) {

        if (!hasAuthority(authentication, "CUSTOMER")
                || !Objects.equals(authentication.getName(), phoneNumber)) {
            throw new AccessDeniedException("You are not authorized to access this customer data.");
        }
    }

    public void requireResultDocumentUploadAccess(
            Long requestId,
            Authentication authentication) {

        CustomerRequest request = requestRepository.findById(requestId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Request not found."));

        if (!hasAuthority(authentication, "OWNER")
                && !isAssignedEmployee(request, authentication)) {
            throw new AccessDeniedException("You are not authorized to upload a result document.");
        }
    }

    public void requireCustomerDocumentDeleteAccess(
            UploadedDocument document,
            Authentication authentication) {

        if (document == null) {
            throw new ResourceNotFoundException("Document not found.");
        }

        if (Boolean.TRUE.equals(document.getResultDocument())) {
            throw new InvalidOperationException("Result documents cannot be deleted by customers.");
        }

        CustomerRequest request = document.getRequest();
        if (request == null) {
            throw new ResourceNotFoundException("Associated request not found.");
        }

        if (hasAuthority(authentication, "CUSTOMER")) {
            if (!Objects.equals(request.getPhoneNumber(), authentication != null ? authentication.getName() : null)) {
                throw new AccessDeniedException("You are not authorized to delete another customer's document.");
            }
            return;
        }

        if (hasAuthority(authentication, "OWNER")) {
            return;
        }

        throw new AccessDeniedException("You are not authorized to delete documents.");
    }

    private boolean isRequestCustomer(
            CustomerRequest request,
            Authentication authentication) {

        return hasAuthority(authentication, "CUSTOMER")
                && Objects.equals(request.getPhoneNumber(), authentication.getName());
    }

    private boolean isActiveEmployee(Authentication authentication) {
        if (!hasAuthority(authentication, "EMPLOYEE")) {
            return false;
        }
        Employee employee = employeeRepository.findByPhoneNumber(authentication.getName());
        return employee != null && !Boolean.FALSE.equals(employee.getActive());
    }

    private boolean isAssignedEmployee(
            CustomerRequest request,
            Authentication authentication) {

        if (!hasAuthority(authentication, "EMPLOYEE")) {
            return false;
        }

        Employee employee = employeeRepository.findByPhoneNumber(authentication.getName());
        Task task = taskRepository.findByRequestId(request.getId());

        return employee != null
                && !Boolean.FALSE.equals(employee.getActive())
                && task != null
                && task.getEmployee() != null
                && Objects.equals(task.getEmployee().getId(), employee.getId());
    }

    private boolean hasAuthority(Authentication authentication, String authority) {

        return authentication != null
                && authentication.getAuthorities().stream()
                .anyMatch(grantedAuthority -> authority.equals(grantedAuthority.getAuthority()));
    }
}
