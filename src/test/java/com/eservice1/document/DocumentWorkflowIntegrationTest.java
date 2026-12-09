package com.eservice1.document;

import com.eservice1.common.Role;
import com.eservice1.customer.entity.CustomerProfile;
import com.eservice1.customer.repository.CustomerProfileRepository;
import com.eservice1.document.entity.RequiredDocument;
import com.eservice1.document.repository.RequiredDocumentRepository;
import com.eservice1.employee.entity.Employee;
import com.eservice1.employee.entity.Task;
import com.eservice1.employee.entity.TaskStatus;
import com.eservice1.employee.repository.EmployeeRepository;
import com.eservice1.employee.repository.TaskRepository;
import com.eservice1.service.entity.PortalService;
import com.eservice1.service.repository.PortalServiceRepository;
import com.eservice1.servicecategory.entity.ServiceCategory;
import com.eservice1.servicecategory.repository.ServiceCategoryRepository;
import com.eservice1.submission.entity.CustomerRequest;
import com.eservice1.submission.entity.UploadedDocument;
import com.eservice1.submission.repository.CustomerRequestRepository;
import com.eservice1.submission.repository.UploadedDocumentRepository;
import com.eservice1.user.entity.User;
import com.eservice1.user.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class DocumentWorkflowIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PortalServiceRepository serviceRepository;
    @Autowired private RequiredDocumentRepository requiredDocumentRepository;
    @Autowired private ServiceCategoryRepository categoryRepository;
    @Autowired private CustomerRequestRepository requestRepository;
    @Autowired private UploadedDocumentRepository uploadedDocumentRepository;
    @Autowired private TaskRepository taskRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CustomerProfileRepository customerProfileRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private static final String OWNER_PHONE = "7777777001";
    private static final String CUST1_PHONE = "7777777002";
    private static final String CUST2_PHONE = "7777777003";
    private static final String EMP_ASSIGNED_PHONE = "7777777004";
    private static final String EMP_UNASSIGNED_PHONE = "7777777005";
    private static final String TEST_CATEGORY_NAME = "Test Integration Cat " + DocumentWorkflowIntegrationTest.class.getSimpleName();

    private final List<Long> createdServiceIds = new ArrayList<>();
    private final List<Long> createdCategoryIds = new ArrayList<>();
    private final List<Path> createdDiskPaths = new ArrayList<>();
    private Employee assignedEmployee;

    @BeforeEach
    void setUp() {
        cleanTestData();
        createCustomer(CUST1_PHONE, "Integration Customer 1");
        createCustomer(CUST2_PHONE, "Integration Customer 2");
        assignedEmployee = createEmployee(EMP_ASSIGNED_PHONE, "Integration Emp Assigned");
        createEmployee(EMP_UNASSIGNED_PHONE, "Integration Emp Unassigned");
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    private void createCustomer(String phone, String name) {
        User u = new User();
        u.setName(name);
        u.setPhoneNumber(phone);
        u.setPassword(passwordEncoder.encode("Pass123!"));
        u.setRole(Role.CUSTOMER);
        userRepository.save(u);

        CustomerProfile p = new CustomerProfile();
        p.setCustomerName(name);
        p.setPhoneNumber(phone);
        p.setDob("1995-01-01");
        customerProfileRepository.save(p);
    }

    private Employee createEmployee(String phone, String name) {
        User u = new User();
        u.setName(name);
        u.setPhoneNumber(phone);
        u.setPassword(passwordEncoder.encode("Pass123!"));
        u.setRole(Role.EMPLOYEE);
        userRepository.save(u);

        Employee e = new Employee();
        e.setName(name);
        e.setPhoneNumber(phone);
        e.setUsername(phone);
        e.setActive(true);
        return employeeRepository.save(e);
    }

    private void cleanTestData() {
        for (CustomerRequest req : requestRepository.findAll()) {
            if (CUST1_PHONE.equals(req.getPhoneNumber()) || CUST2_PHONE.equals(req.getPhoneNumber())) {
                List<UploadedDocument> docs = uploadedDocumentRepository.findByRequest_Id(req.getId());
                for (UploadedDocument doc : docs) {
                    if (doc.getFilePath() != null) {
                        try {
                            Files.deleteIfExists(Path.of("/app/uploads").resolve(doc.getFilePath()).normalize());
                            Files.deleteIfExists(Path.of(System.getProperty("user.dir"), "uploads").resolve(doc.getFilePath()).normalize());
                        } catch (Exception ignored) {
                        }
                    }
                }
                uploadedDocumentRepository.deleteAll(docs);
                Task t = taskRepository.findByRequestId(req.getId());
                if (t != null) taskRepository.delete(t);
                requestRepository.delete(req);
            }
        }

        for (Path p : createdDiskPaths) {
            try {
                Files.deleteIfExists(p);
            } catch (Exception ignored) {
            }
        }
        createdDiskPaths.clear();

        for (Long catId : createdCategoryIds) {
            categoryRepository.findById(catId).ifPresent(categoryRepository::delete);
        }
        createdCategoryIds.clear();
        for (ServiceCategory cat : categoryRepository.findAll()) {
            if (TEST_CATEGORY_NAME.equals(cat.getName())) {
                categoryRepository.delete(cat);
            }
        }

        for (Long svcId : createdServiceIds) {
            if (serviceRepository.existsById(svcId)) {
                requiredDocumentRepository.deleteByService_Id(svcId);
                serviceRepository.deleteById(svcId);
            }
        }
        createdServiceIds.clear();

        for (String phone : List.of(CUST1_PHONE, CUST2_PHONE, EMP_ASSIGNED_PHONE, EMP_UNASSIGNED_PHONE)) {
            CustomerProfile p = customerProfileRepository.findByPhoneNumber(phone);
            if (p != null) customerProfileRepository.delete(p);
            Employee e = employeeRepository.findByPhoneNumber(phone);
            if (e != null) employeeRepository.delete(e);
            userRepository.findByPhoneNumber(phone).ifPresent(userRepository::delete);
        }
    }

    @Test
    @DisplayName("End-to-End: Owner Edit Service controls, Customer all/partial/zero submissions, late upload, historical preservation & employee access")
    void testCompleteDocumentWorkflowAgainstPostgres() throws Exception {
        // 1. Create a category and a service as OWNER
        ServiceCategory cat = new ServiceCategory();
        cat.setName(TEST_CATEGORY_NAME);
        cat.setActive(true);
        cat = categoryRepository.save(cat);
        createdCategoryIds.add(cat.getId());

        String createServiceJson = """
                {
                  "serviceName": "E2E Community Cert",
                  "description": "Initial desc",
                  "active": true,
                  "documents": ["Aadhaar", "Income Certificate", "Legacy Doc"]
                }
                """;

        MvcResult svcRes = mockMvc.perform(post("/admin/services")
                        .with(SecurityMockMvcRequestPostProcessors.user(OWNER_PHONE).authorities(() -> "OWNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createServiceJson))
                .andExpect(status().isOk())
                .andReturn();

        Long serviceId = objectMapper.readTree(svcRes.getResponse().getContentAsString()).get("id").asLong();
        createdServiceIds.add(serviceId);

        // Assign category safely
        mockMvc.perform(put("/admin/services/" + serviceId + "/category")
                        .with(SecurityMockMvcRequestPostProcessors.user(OWNER_PHONE).authorities(() -> "OWNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":" + cat.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").value(cat.getId()));

        // Fetch owner docs -> all 3 should be mandatory=true, active=true, ordered 0,1,2
        MvcResult docsRes = mockMvc.perform(get("/admin/services/" + serviceId + "/documents")
                        .with(SecurityMockMvcRequestPostProcessors.user(OWNER_PHONE).authorities(() -> "OWNER")))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode docsJson = objectMapper.readTree(docsRes.getResponse().getContentAsString());
        assertEquals(3, docsJson.size());
        Long aadhaarId = docsJson.get(0).get("id").asLong();
        Long incomeId = docsJson.get(1).get("id").asLong();
        Long legacyId = docsJson.get(2).get("id").asLong();

        // 2. Owner edits: rename Aadhaar -> Aadhaar Card, set Income Certificate Optional, disable Legacy Doc, reorder
        mockMvc.perform(put("/admin/services/" + serviceId + "/documents/" + aadhaarId)
                        .with(SecurityMockMvcRequestPostProcessors.user(OWNER_PHONE).authorities(() -> "OWNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentName\":\"Aadhaar Card\",\"mandatory\":true,\"active\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentName").value("Aadhaar Card"));

        mockMvc.perform(put("/admin/services/" + serviceId + "/documents/" + incomeId)
                        .with(SecurityMockMvcRequestPostProcessors.user(OWNER_PHONE).authorities(() -> "OWNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentName\":\"Income Certificate\",\"mandatory\":false,\"active\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mandatory").value(false));

        mockMvc.perform(put("/admin/services/" + serviceId + "/documents/reorder")
                        .with(SecurityMockMvcRequestPostProcessors.user(OWNER_PHONE).authorities(() -> "OWNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[" + incomeId + "," + aadhaarId + "," + legacyId + "]"))
                .andExpect(status().isOk());

        // Customer/Employee cannot modify admin document configuration -> 403
        mockMvc.perform(put("/admin/services/" + serviceId + "/documents/" + incomeId)
                        .with(SecurityMockMvcRequestPostProcessors.user(CUST1_PHONE).authorities(() -> "CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentName\":\"Hacked\",\"mandatory\":false,\"active\":true}"))
                .andExpect(status().isForbidden());

        // 3. Customer submits request with ZERO documents (must succeed!)
        String reqPayload = "{\"customerName\":\"Integration Customer 1\",\"phoneNumber\":\"" + CUST1_PHONE + "\",\"serviceId\":" + serviceId + "}";
        MvcResult zeroReqRes = mockMvc.perform(post("/requests")
                        .with(SecurityMockMvcRequestPostProcessors.user(CUST1_PHONE).authorities(() -> "CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reqPayload))
                .andExpect(status().isOk())
                .andReturn();
        Long zeroReqId = objectMapper.readTree(zeroReqRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/documents/request/" + zeroReqId)
                        .with(SecurityMockMvcRequestPostProcessors.user(CUST1_PHONE).authorities(() -> "CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // 4. Customer uploads a document for Legacy Doc BEFORE owner deletes/disables Legacy Doc (simulating historical upload)
        MockMultipartFile legacyFile = new MockMultipartFile("file", "legacy.pdf", "application/pdf", "legacy-pdf-bytes".getBytes());
        MvcResult uploadLegacyRes = mockMvc.perform(multipart("/documents/upload")
                        .file(legacyFile)
                        .param("requestId", String.valueOf(zeroReqId))
                        .param("documentName", "Legacy Doc")
                        .param("documentType", "Legacy Doc")
                        .with(SecurityMockMvcRequestPostProcessors.user(CUST1_PHONE).authorities(() -> "CUSTOMER")))
                .andExpect(status().isOk())
                .andReturn();
        Long uploadedLegacyDocId = objectMapper.readTree(uploadLegacyRes.getResponse().getContentAsString()).get("id").asLong();

        // 5. Owner attempts to DELETE Legacy Doc -> because service has existing requests, it must DISABLE instead of deleting!
        mockMvc.perform(delete("/admin/services/" + serviceId + "/documents/" + legacyId)
                        .with(SecurityMockMvcRequestPostProcessors.user(OWNER_PHONE).authorities(() -> "OWNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(false))
                .andExpect(jsonPath("$.disabled").value(true));

        // Public customer endpoint /services/{id}/documents must return ONLY the 2 active docs in reordered order
        MvcResult publicDocsRes = mockMvc.perform(get("/services/" + serviceId + "/documents"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode publicDocs = objectMapper.readTree(publicDocsRes.getResponse().getContentAsString());
        assertEquals(2, publicDocs.size());
        assertEquals("Income Certificate", publicDocs.get(0).get("documentName").asText());
        assertFalse(publicDocs.get(0).get("mandatory").asBoolean());
        assertEquals("Aadhaar Card", publicDocs.get(1).get("documentName").asText());
        assertTrue(publicDocs.get(1).get("mandatory").asBoolean());

        // 6. Customer uploads missing mandatory document later ("Aadhaar Card")
        MockMultipartFile aadhaarFile = new MockMultipartFile("file", "aadhaar.pdf", "application/pdf", "aadhaar-pdf-bytes".getBytes());
        mockMvc.perform(multipart("/documents/upload")
                        .file(aadhaarFile)
                        .param("requestId", String.valueOf(zeroReqId))
                        .param("documentName", "Aadhaar Card")
                        .param("documentType", "Aadhaar Card")
                        .with(SecurityMockMvcRequestPostProcessors.user(CUST1_PHONE).authorities(() -> "CUSTOMER")))
                .andExpect(status().isOk());

        // 7. Assign task to EMP_ASSIGNED_PHONE; verify assigned employee can view & download historical disabled doc, while CUST2 & unassigned emp get 403
        Task task = taskRepository.findByRequestId(zeroReqId);
        task.setEmployee(assignedEmployee);
        task.setStatus(TaskStatus.ACCEPTED);
        taskRepository.save(task);

        mockMvc.perform(get("/documents/request/" + zeroReqId)
                        .with(SecurityMockMvcRequestPostProcessors.user(EMP_ASSIGNED_PHONE).authorities(() -> "EMPLOYEE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/documents/download/" + uploadedLegacyDocId)
                        .with(SecurityMockMvcRequestPostProcessors.user(EMP_ASSIGNED_PHONE).authorities(() -> "EMPLOYEE")))
                .andExpect(status().isOk())
                .andExpect(content().bytes("legacy-pdf-bytes".getBytes()));

        mockMvc.perform(get("/documents/download/" + uploadedLegacyDocId)
                        .with(SecurityMockMvcRequestPostProcessors.user(CUST2_PHONE).authorities(() -> "CUSTOMER")))
                .andExpect(status().isForbidden());

        // Unassigned active employee CAN view & download historical documents (global read access),
        // while modification actions (upload/delete) remain forbidden.
        mockMvc.perform(get("/documents/request/" + zeroReqId)
                        .with(SecurityMockMvcRequestPostProcessors.user(EMP_UNASSIGNED_PHONE).authorities(() -> "EMPLOYEE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/documents/download/" + uploadedLegacyDocId)
                        .with(SecurityMockMvcRequestPostProcessors.user(EMP_UNASSIGNED_PHONE).authorities(() -> "EMPLOYEE")))
                .andExpect(status().isOk())
                .andExpect(content().bytes("legacy-pdf-bytes".getBytes()));

        mockMvc.perform(multipart("/documents/upload")
                        .file(new MockMultipartFile("file", "unauth.pdf", "application/pdf", "x".getBytes()))
                        .param("requestId", String.valueOf(zeroReqId))
                        .param("documentName", "Aadhaar Card")
                        .with(SecurityMockMvcRequestPostProcessors.user(EMP_UNASSIGNED_PHONE).authorities(() -> "EMPLOYEE")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Regression: All optional skipped, mandatory skipped->pending, optional uploaded, disabled excluded")
    void testOptionalMandatoryAndDisabledDocumentStatusRegression() throws Exception {
        // Create service with 1 Mandatory, 2 Optional, and 1 Disabled document
        MvcResult svcRes = mockMvc.perform(post("/admin/services")
                        .with(SecurityMockMvcRequestPostProcessors.user(OWNER_PHONE).authorities(() -> "OWNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "serviceName": "Regression Doc Service",
                                  "description": "Regression test service",
                                  "active": true,
                                  "documents": ["Aadhaar", "Aadhaar Card", "Passport Photo", "Disabled Form"]
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        Long serviceId = objectMapper.readTree(svcRes.getResponse().getContentAsString()).get("id").asLong();
        createdServiceIds.add(serviceId);

        JsonNode docs = objectMapper.readTree(mockMvc.perform(get("/admin/services/" + serviceId + "/documents")
                        .with(SecurityMockMvcRequestPostProcessors.user(OWNER_PHONE).authorities(() -> "OWNER")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());

        Long aadhaarId = docs.get(0).get("id").asLong();
        Long aadhaarCardId = docs.get(1).get("id").asLong();
        Long photoId = docs.get(2).get("id").asLong();
        Long disabledId = docs.get(3).get("id").asLong();

        // Aadhaar = Mandatory, Aadhaar Card = Optional, Passport Photo = Optional, Disabled Form = Disabled
        mockMvc.perform(put("/admin/services/" + serviceId + "/documents/" + aadhaarId)
                        .with(SecurityMockMvcRequestPostProcessors.user(OWNER_PHONE).authorities(() -> "OWNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentName\":\"Aadhaar\",\"mandatory\":true,\"active\":true}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/admin/services/" + serviceId + "/documents/" + aadhaarCardId)
                        .with(SecurityMockMvcRequestPostProcessors.user(OWNER_PHONE).authorities(() -> "OWNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentName\":\"Aadhaar Card\",\"mandatory\":false,\"active\":true}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/admin/services/" + serviceId + "/documents/" + photoId)
                        .with(SecurityMockMvcRequestPostProcessors.user(OWNER_PHONE).authorities(() -> "OWNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentName\":\"Passport Photo\",\"mandatory\":false,\"active\":true}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/admin/services/" + serviceId + "/documents/" + disabledId)
                        .with(SecurityMockMvcRequestPostProcessors.user(OWNER_PHONE).authorities(() -> "OWNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentName\":\"Disabled Form\",\"mandatory\":true,\"active\":false}"))
                .andExpect(status().isOk());

        // Disabled document must be excluded from customer application documents endpoint
        mockMvc.perform(get("/services/" + serviceId + "/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[?(@.documentName=='Disabled Form')]").isEmpty());

        // Case A: Mandatory skipped + All optional skipped -> submission succeeds, mandatory is PENDING, optionals are OPTIONAL_SKIPPED
        String reqPayload = "{\"customerName\":\"Integration Customer 1\",\"phoneNumber\":\"" + CUST1_PHONE + "\",\"serviceId\":" + serviceId + "}";
        MvcResult reqARes = mockMvc.perform(post("/requests")
                        .with(SecurityMockMvcRequestPostProcessors.user(CUST1_PHONE).authorities(() -> "CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reqPayload))
                .andExpect(status().isOk())
                .andReturn();
        Long reqAId = objectMapper.readTree(reqARes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/documents/request/" + reqAId + "/status")
                        .with(SecurityMockMvcRequestPostProcessors.user(CUST1_PHONE).authorities(() -> "CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalActiveDocuments").value(3))
                .andExpect(jsonPath("$.uploadedCount").value(0))
                .andExpect(jsonPath("$.pendingMandatoryCount").value(1))
                .andExpect(jsonPath("$.skippedOptionalCount").value(2))
                .andExpect(jsonPath("$.documents[0].status").value("PENDING"))
                .andExpect(jsonPath("$.documents[1].status").value("OPTIONAL_SKIPPED"))
                .andExpect(jsonPath("$.documents[2].status").value("OPTIONAL_SKIPPED"));

        // Case B: Upload optional document "Aadhaar Card" ONLY -> must NOT falsely mark Mandatory "Aadhaar" as uploaded!
        MockMultipartFile optFile = new MockMultipartFile("file", "opt_aadhaar_card.pdf", "application/pdf", "opt-pdf".getBytes());
        mockMvc.perform(multipart("/documents/upload")
                        .file(optFile)
                        .param("requestId", String.valueOf(reqAId))
                        .param("documentName", "Aadhaar Card")
                        .param("documentType", "Aadhaar Card")
                        .with(SecurityMockMvcRequestPostProcessors.user(CUST1_PHONE).authorities(() -> "CUSTOMER")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/documents/request/" + reqAId + "/status")
                        .with(SecurityMockMvcRequestPostProcessors.user(CUST1_PHONE).authorities(() -> "CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uploadedCount").value(1))
                .andExpect(jsonPath("$.pendingMandatoryCount").value(1))
                .andExpect(jsonPath("$.skippedOptionalCount").value(1))
                .andExpect(jsonPath("$.documents[0].status").value("PENDING"))
                .andExpect(jsonPath("$.documents[1].status").value("UPLOADED"))
                .andExpect(jsonPath("$.documents[2].status").value("OPTIONAL_SKIPPED"));

        // Case C: Upload missing mandatory document later -> pendingMandatoryCount becomes 0
        MockMultipartFile mandFile = new MockMultipartFile("file", "aadhaar.pdf", "application/pdf", "mand-pdf".getBytes());
        mockMvc.perform(multipart("/documents/upload")
                        .file(mandFile)
                        .param("requestId", String.valueOf(reqAId))
                        .param("documentName", "Aadhaar")
                        .param("documentType", "Aadhaar")
                        .with(SecurityMockMvcRequestPostProcessors.user(CUST1_PHONE).authorities(() -> "CUSTOMER")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/documents/request/" + reqAId + "/status")
                        .with(SecurityMockMvcRequestPostProcessors.user(CUST1_PHONE).authorities(() -> "CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uploadedCount").value(2))
                .andExpect(jsonPath("$.pendingMandatoryCount").value(0))
                .andExpect(jsonPath("$.skippedOptionalCount").value(1))
                .andExpect(jsonPath("$.documents[0].status").value("UPLOADED"));
    }
}
