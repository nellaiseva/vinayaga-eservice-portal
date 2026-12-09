package com.eservice1.employee;

import com.eservice1.common.Role;
import com.eservice1.common.exception.InvalidOperationException;
import com.eservice1.customer.entity.CustomerProfile;
import com.eservice1.customer.repository.CustomerProfileRepository;
import com.eservice1.document.entity.RequiredDocument;
import com.eservice1.document.repository.RequiredDocumentRepository;
import com.eservice1.employee.entity.Employee;
import com.eservice1.employee.entity.Task;
import com.eservice1.employee.repository.EmployeeRepository;
import com.eservice1.employee.repository.TaskRepository;
import com.eservice1.employee.service.TaskService;
import com.eservice1.service.entity.PortalService;
import com.eservice1.service.repository.PortalServiceRepository;
import com.eservice1.submission.dto.CustomerRequestDTO;
import com.eservice1.submission.entity.CustomerRequest;
import com.eservice1.submission.entity.PaymentStatus;
import com.eservice1.submission.entity.RequestStatus;
import com.eservice1.submission.entity.UploadedDocument;
import com.eservice1.submission.repository.CustomerRequestRepository;
import com.eservice1.submission.repository.PaymentAuditLogRepository;
import com.eservice1.submission.repository.UploadedDocumentRepository;
import com.eservice1.submission.service.CustomerRequestService;
import com.eservice1.user.entity.User;
import com.eservice1.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class GlobalEmployeeReadAccessIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CustomerRequestService requestService;
    @Autowired private CustomerRequestRepository requestRepository;
    @Autowired private TaskRepository taskRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CustomerProfileRepository customerProfileRepository;
    @Autowired private PortalServiceRepository serviceRepository;
    @Autowired private RequiredDocumentRepository requiredDocumentRepository;
    @Autowired private UploadedDocumentRepository uploadedDocumentRepository;
    @Autowired private PaymentAuditLogRepository paymentAuditLogRepository;
    @Autowired private TaskService taskService;
    @Autowired private PasswordEncoder passwordEncoder;

    private static final String OWNER_PHONE    = "5555555001";
    private static final String EMP_A_PHONE    = "5555555002";
    private static final String EMP_B_PHONE    = "5555555003";
    private static final String EMP_INACTIVE   = "5555555004";
    private static final String CUST_1_PHONE   = "5555555005";
    private static final String CUST_2_PHONE   = "5555555006";

    private Employee employeeA;
    private Employee employeeB;
    private Employee inactiveEmployee;
    private PortalService testService;
    private CustomerRequest requestAssignedToB;
    private Task taskAssignedToB;
    private UploadedDocument customerDoc;
    private UploadedDocument resultDoc;
    private final List<Path> tempDiskFiles = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        cleanTestData();

        testService = new PortalService();
        testService.setServiceName("GlobalReadSvc " + System.nanoTime());
        testService.setDescription("Service description visible to all active employees");
        testService.setActive(true);
        testService = serviceRepository.save(testService);

        RequiredDocument mandatoryDoc = new RequiredDocument();
        mandatoryDoc.setService(testService);
        mandatoryDoc.setDocumentName("Aadhaar Card");
        mandatoryDoc.setMandatory(true);
        mandatoryDoc.setActive(true);
        mandatoryDoc.setDisplayOrder(0);
        requiredDocumentRepository.save(mandatoryDoc);

        RequiredDocument optionalDoc = new RequiredDocument();
        optionalDoc.setService(testService);
        optionalDoc.setDocumentName("Income Certificate");
        optionalDoc.setMandatory(false);
        optionalDoc.setActive(true);
        optionalDoc.setDisplayOrder(1);
        requiredDocumentRepository.save(optionalDoc);

        createUser(EMP_A_PHONE, Role.EMPLOYEE);
        createUser(EMP_B_PHONE, Role.EMPLOYEE);
        createUser(EMP_INACTIVE, Role.EMPLOYEE);
        createUser(CUST_1_PHONE, Role.CUSTOMER);
        createUser(CUST_2_PHONE, Role.CUSTOMER);

        employeeA = createEmployee("Employee A", EMP_A_PHONE, true);
        employeeB = createEmployee("Employee B", EMP_B_PHONE, true);
        inactiveEmployee = createEmployee("Inactive Emp", EMP_INACTIVE, false);

        createCustomerProfile(CUST_1_PHONE, "Customer One");
        createCustomerProfile(CUST_2_PHONE, "Customer Two");

        CustomerRequestDTO dto = new CustomerRequestDTO();
        dto.setCustomerName("Customer One");
        dto.setPhoneNumber(CUST_1_PHONE);
        dto.setServiceId(testService.getId());
        requestAssignedToB = requestService.createRequest(dto, CUST_1_PHONE);

        // Owner assigns request to Employee B
        taskAssignedToB = taskService.assignEmployee(requestAssignedToB.getId(), employeeB.getId());

        // Create physical files inside workspace uploads dir for download & preview tests
        Path uploadsDir = Path.of(System.getProperty("user.dir"), "uploads").toAbsolutePath().normalize();
        Files.createDirectories(uploadsDir);

        Path custPath = uploadsDir.resolve("test_global_cust_" + System.nanoTime() + ".pdf");
        Files.write(custPath, "customer-aadhaar-pdf-bytes".getBytes());
        tempDiskFiles.add(custPath);

        customerDoc = new UploadedDocument();
        customerDoc.setRequest(requestAssignedToB);
        customerDoc.setDocumentName("Aadhaar Card");
        customerDoc.setDocumentType("Aadhaar Card");
        customerDoc.setFileName(custPath.getFileName().toString());
        customerDoc.setFilePath(custPath.toString());
        customerDoc.setResultDocument(false);
        customerDoc.setUploadedAt(LocalDateTime.now());
        customerDoc = uploadedDocumentRepository.save(customerDoc);

        Path resPath = uploadsDir.resolve("test_global_res_" + System.nanoTime() + ".pdf");
        Files.write(resPath, "result-cert-pdf-bytes".getBytes());
        tempDiskFiles.add(resPath);

        resultDoc = new UploadedDocument();
        resultDoc.setRequest(requestAssignedToB);
        resultDoc.setDocumentName("Completion Certificate");
        resultDoc.setDocumentType("Completion Certificate");
        resultDoc.setFileName(resPath.getFileName().toString());
        resultDoc.setFilePath(resPath.toString());
        resultDoc.setResultDocument(true);
        resultDoc.setUploadedAt(LocalDateTime.now());
        resultDoc = uploadedDocumentRepository.save(resultDoc);
    }

    @AfterEach
    void tearDown() {
        for (Path p : tempDiskFiles) {
            try {
                Files.deleteIfExists(p);
            } catch (Exception ignored) {
            }
        }
        tempDiskFiles.clear();
        cleanTestData();
    }

    private void cleanTestData() {
        for (CustomerRequest req : requestRepository.findAll()) {
            if (CUST_1_PHONE.equals(req.getPhoneNumber()) || CUST_2_PHONE.equals(req.getPhoneNumber())) {
                paymentAuditLogRepository.deleteAll(
                        paymentAuditLogRepository.findByRequestIdOrderByPerformedAtAsc(req.getId()));
                uploadedDocumentRepository.deleteAll(uploadedDocumentRepository.findByRequest_Id(req.getId()));
                taskRepository.findAll().stream()
                        .filter(t -> t.getRequest() != null && req.getId().equals(t.getRequest().getId()))
                        .forEach(taskRepository::delete);
                requestRepository.delete(req);
            }
        }
        for (String phone : List.of(EMP_A_PHONE, EMP_B_PHONE, EMP_INACTIVE, CUST_1_PHONE, CUST_2_PHONE)) {
            Employee emp = employeeRepository.findByPhoneNumber(phone);
            if (emp != null) {
                employeeRepository.delete(emp);
            }
            userRepository.findByPhoneNumber(phone).ifPresent(userRepository::delete);
            CustomerProfile cp = customerProfileRepository.findByPhoneNumber(phone);
            if (cp != null) {
                customerProfileRepository.delete(cp);
            }
        }
        if (testService != null && testService.getId() != null) {
            try {
                requiredDocumentRepository.deleteAll(
                        requiredDocumentRepository.findByServiceIdOrderByDisplayOrderAscIdAsc(testService.getId()));
                serviceRepository.deleteById(testService.getId());
            } catch (Exception ignored) {
            }
            testService = null;
        }
    }

    private void createUser(String phone, Role role) {
        User u = new User();
        u.setName("User " + phone);
        u.setPhoneNumber(phone);
        u.setPassword(passwordEncoder.encode("Pass@123"));
        u.setRole(role);
        userRepository.save(u);
    }

    private Employee createEmployee(String name, String phone, boolean active) {
        Employee e = new Employee();
        e.setName(name);
        e.setPhoneNumber(phone);
        e.setActive(active);
        return employeeRepository.save(e);
    }

    private void createCustomerProfile(String phone, String name) {
        CustomerProfile cp = new CustomerProfile();
        cp.setPhoneNumber(phone);
        cp.setCustomerName(name);
        cp.setDob("1995-05-15");
        customerProfileRepository.save(cp);
    }

    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor asOwner() {
        return SecurityMockMvcRequestPostProcessors.user(OWNER_PHONE)
                .authorities(new SimpleGrantedAuthority("OWNER"));
    }

    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor asEmployee(String phone) {
        return SecurityMockMvcRequestPostProcessors.user(phone)
                .authorities(new SimpleGrantedAuthority("EMPLOYEE"));
    }

    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor asCustomer(String phone) {
        return SecurityMockMvcRequestPostProcessors.user(phone)
                .authorities(new SimpleGrantedAuthority("CUSTOMER"));
    }

    @Test
    @DisplayName("1-4. Active Employee A can view, download, preview, and inspect document status of Employee B's request")
    void activeEmployeeCanReadOtherEmployeesRequestAndDocuments() throws Exception {
        Long reqId = requestAssignedToB.getId();

        // 1. Retrieve request details & employee request lookup (assigned to Employee B)
        mockMvc.perform(get("/requests/" + reqId).with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(reqId))
                .andExpect(jsonPath("$.customerName").value("Customer One"));

        mockMvc.perform(get("/employee/requests/" + reqId).with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedEmployeeId").value(employeeB.getId()))
                .andExpect(jsonPath("$.assignedEmployeeName").value("Employee B"))
                .andExpect(jsonPath("$.taskStatus").value("IN_PROGRESS"));

        mockMvc.perform(get("/service-form-responses/request/" + reqId).with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isOk());

        // 2. View customer & result documents belonging to Employee B's request
        mockMvc.perform(get("/documents/request/" + reqId).with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(customerDoc.getId()));

        mockMvc.perform(get("/documents/request/" + reqId + "/results").with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(resultDoc.getId()));

        // 3. Download and preview documents belonging to Employee B's request
        mockMvc.perform(get("/documents/download/" + customerDoc.getId()).with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isOk())
                .andExpect(content().bytes("customer-aadhaar-pdf-bytes".getBytes()));

        mockMvc.perform(get("/documents/preview/" + customerDoc.getId()).with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.startsWith("inline;")))
                .andExpect(content().bytes("customer-aadhaar-pdf-bytes".getBytes()));

        // 4. View document status information (mandatory vs optional)
        mockMvc.perform(get("/documents/request/" + reqId + "/status").with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uploadedCount").value(1))
                .andExpect(jsonPath("$.pendingMandatoryCount").value(0))
                .andExpect(jsonPath("$.skippedOptionalCount").value(1));
    }

    @Test
    @DisplayName("5-7. Employee A cannot modify documents, complete, pay, or run actions on Employee B's request")
    void unassignedEmployeeCannotModifyOrOperateOnEmployeeBRequest() throws Exception {
        Long reqId = requestAssignedToB.getId();
        Long taskId = taskAssignedToB.getId();

        MockMultipartFile uploadFile = new MockMultipartFile(
                "file", "hack.pdf", "application/pdf", "hack".getBytes());

        // Cannot upload customer document or result document for Employee B's request
        mockMvc.perform(multipart("/documents/upload")
                        .file(uploadFile)
                        .param("requestId", String.valueOf(reqId))
                        .param("documentName", "Aadhaar Card")
                        .param("isResult", "false")
                        .with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isForbidden());

        mockMvc.perform(multipart("/documents/upload")
                        .file(uploadFile)
                        .param("requestId", String.valueOf(reqId))
                        .param("documentName", "Result")
                        .param("isResult", "true")
                        .with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isForbidden());

        // Cannot delete customer documents
        mockMvc.perform(delete("/documents/" + customerDoc.getId()).with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isForbidden());

        // Cannot process payment, complete task, update priority, accept, upload result, upload receipt, or assign
        mockMvc.perform(post("/requests/" + reqId + "/payment")
                        .param("status", "PAID")
                        .param("amount", "500")
                        .with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/employee/tasks/" + taskId + "/complete").with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/employee/tasks/" + taskId + "/priority")
                        .param("priority", "HIGH")
                        .with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/employee/tasks/" + taskId + "/accept").with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isForbidden());

        mockMvc.perform(multipart("/employee/tasks/upload-result")
                        .file(uploadFile)
                        .param("taskId", String.valueOf(taskId))
                        .with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isForbidden());

        mockMvc.perform(multipart("/receipts/" + taskId + "/upload")
                        .file(uploadFile)
                        .with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/employee/tasks/" + reqId + "/assign/" + employeeA.getId())
                        .with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("8-9. OWNER retains full administrative access; CUSTOMER cannot access another customer's request")
    void ownerAccessPreservedAndCustomerIsolationEnforced() throws Exception {
        Long reqId = requestAssignedToB.getId();

        // Owner can read all & modify
        mockMvc.perform(get("/requests/" + reqId).with(asOwner()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/employee/requests/" + reqId).with(asOwner()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/documents/request/" + reqId).with(asOwner()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/documents/download/" + customerDoc.getId()).with(asOwner()))
                .andExpect(status().isOk());

        // Customer 1 (owner of request) can read their own request & documents, but not /employee/requests
        mockMvc.perform(get("/requests/" + reqId).with(asCustomer(CUST_1_PHONE)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/documents/download/" + customerDoc.getId()).with(asCustomer(CUST_1_PHONE)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/employee/requests/" + reqId).with(asCustomer(CUST_1_PHONE)))
                .andExpect(status().isForbidden());

        // Customer 2 cannot read or download Customer 1's request/documents
        mockMvc.perform(get("/requests/" + reqId).with(asCustomer(CUST_2_PHONE)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/documents/request/" + reqId).with(asCustomer(CUST_2_PHONE)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/documents/request/" + reqId + "/status").with(asCustomer(CUST_2_PHONE)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/documents/download/" + customerDoc.getId()).with(asCustomer(CUST_2_PHONE)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/documents/preview/" + customerDoc.getId()).with(asCustomer(CUST_2_PHONE)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("10-11. Inactive employees cannot access employee request endpoints, documents, or self-assign tasks")
    void inactiveEmployeeBlockedFromEndpointsAndSelfAssign() throws Exception {
        Long reqId = requestAssignedToB.getId();

        mockMvc.perform(get("/employee/requests").with(asEmployee(EMP_INACTIVE)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/employee/requests/" + reqId).with(asEmployee(EMP_INACTIVE)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/employee/requests/stats").with(asEmployee(EMP_INACTIVE)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/employee/tasks/dashboard/stats").with(asEmployee(EMP_INACTIVE)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/employee/tasks/" + inactiveEmployee.getId()).with(asEmployee(EMP_INACTIVE)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/requests/" + reqId).with(asEmployee(EMP_INACTIVE)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/documents/request/" + reqId).with(asEmployee(EMP_INACTIVE)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/documents/download/" + customerDoc.getId()).with(asEmployee(EMP_INACTIVE)))
                .andExpect(status().isForbidden());

        // Create an unassigned PENDING request and verify inactive employee cannot self-assign
        CustomerRequestDTO dto = new CustomerRequestDTO();
        dto.setCustomerName("Customer One");
        dto.setPhoneNumber(CUST_1_PHONE);
        dto.setServiceId(testService.getId());
        CustomerRequest pendingReq = requestService.createRequest(dto, CUST_1_PHONE);

        assertThrows(InvalidOperationException.class,
                () -> taskService.selfAssign(pendingReq.getId(), EMP_INACTIVE));

        mockMvc.perform(post("/employee/tasks/" + pendingReq.getId() + "/self-assign")
                        .with(asEmployee(EMP_INACTIVE)))
                .andExpect(status().isBadRequest());

        assertNull(taskRepository.findByRequestId(pendingReq.getId()).getEmployee());
    }

    @Test
    @DisplayName("12. Assigned Employee B retains full assigned read, payment, upload, and completion permissions")
    void assignedEmployeePermissionsWorkEndToEnd() throws Exception {
        Long reqId = requestAssignedToB.getId();
        Long taskId = taskAssignedToB.getId();

        mockMvc.perform(get("/requests/" + reqId).with(asEmployee(EMP_B_PHONE)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/documents/request/" + reqId).with(asEmployee(EMP_B_PHONE)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/documents/preview/" + customerDoc.getId()).with(asEmployee(EMP_B_PHONE)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/requests/" + reqId + "/payment")
                        .param("status", "PAID")
                        .param("amount", "450")
                        .with(asEmployee(EMP_B_PHONE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("PAID"));

        mockMvc.perform(post("/employee/tasks/" + taskId + "/complete").with(asEmployee(EMP_B_PHONE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        assertEquals(RequestStatus.COMPLETED, requestRepository.findById(reqId).orElseThrow().getStatus());
    }
}
