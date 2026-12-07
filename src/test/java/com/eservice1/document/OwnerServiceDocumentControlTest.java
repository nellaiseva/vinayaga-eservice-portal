package com.eservice1.document;

import com.eservice1.admin.controller.AdminDocumentController;
import com.eservice1.admin.controller.AdminServiceController;
import com.eservice1.common.exception.GlobalExceptionHandler;
import com.eservice1.common.exception.InvalidOperationException;
import com.eservice1.config.SecurityConfig;
import com.eservice1.document.dto.DocumentRequest;
import com.eservice1.document.dto.RequestDocumentStatusSummaryDTO;
import com.eservice1.document.entity.RequiredDocument;
import com.eservice1.document.repository.RequiredDocumentRepository;
import com.eservice1.document.service.DocumentService;
import com.eservice1.employee.entity.Task;
import com.eservice1.employee.repository.TaskRepository;
import com.eservice1.customer.entity.CustomerProfile;
import com.eservice1.customer.repository.CustomerProfileRepository;
import com.eservice1.feedback.repository.FeedbackRepository;
import com.eservice1.service.controller.ServiceController;
import com.eservice1.service.dto.CreateServiceRequest;
import com.eservice1.service.entity.PortalService;
import com.eservice1.service.repository.PortalServiceRepository;
import com.eservice1.service.service.PortalServiceService;
import com.eservice1.servicecategory.entity.ServiceCategory;
import com.eservice1.servicecategory.repository.ServiceCategoryRepository;
import com.eservice1.servicecategory.service.ServiceCategoryService;
import com.eservice1.storage.StorageService;
import com.eservice1.submission.dto.CustomerRequestDTO;
import com.eservice1.submission.entity.CustomerRequest;
import com.eservice1.submission.entity.UploadedDocument;
import com.eservice1.submission.repository.CustomerRequestRepository;
import com.eservice1.submission.repository.PaymentAuditLogRepository;
import com.eservice1.submission.repository.UploadedDocumentRepository;
import com.eservice1.submission.service.CustomerRequestService;
import com.eservice1.submission.service.RealFileUploadService;
import com.eservice1.submission.service.RequestAccessService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class OwnerServiceDocumentControlTest {

    @Mock
    private RequiredDocumentRepository requiredDocumentRepository;
    @Mock
    private PortalServiceRepository portalServiceRepository;
    @Mock
    private CustomerRequestRepository customerRequestRepository;
    @Mock
    private UploadedDocumentRepository uploadedDocumentRepository;
    @Mock
    private ServiceCategoryRepository serviceCategoryRepository;
    @Mock
    private TaskRepository taskRepository;
    @Mock
    private FeedbackRepository feedbackRepository;
    @Mock
    private CustomerProfileRepository customerProfileRepository;
    @Mock
    private RequestAccessService requestAccessService;
    @Mock
    private PaymentAuditLogRepository paymentAuditLogRepository;
    @Mock
    private StorageService storageService;

    private DocumentService documentService;
    private PortalServiceService portalServiceService;
    private ServiceCategoryService serviceCategoryService;
    private AdminDocumentController adminDocumentController;
    private ServiceController serviceController;
    private CustomerRequestService customerRequestService;
    private RealFileUploadService realFileUploadService;

    private final List<RequiredDocument> docStore = new ArrayList<>();
    private final AtomicLong docIdSeq = new AtomicLong(10L);
    private PortalService communityService;

    @BeforeEach
    void setUp() {
        docStore.clear();
        communityService = new PortalService();
        communityService.setId(1L);
        communityService.setServiceName("Community Certificate");
        communityService.setDescription("Official community certificate");
        communityService.setActive(true);

        documentService = new DocumentService(
                requiredDocumentRepository,
                portalServiceRepository,
                customerRequestRepository,
                uploadedDocumentRepository
        );
        portalServiceService = new PortalServiceService(
                portalServiceRepository,
                requiredDocumentRepository,
                customerRequestRepository
        );
        serviceCategoryService = new ServiceCategoryService(
                serviceCategoryRepository,
                portalServiceRepository
        );
        adminDocumentController = new AdminDocumentController(documentService);
        serviceController = new ServiceController(portalServiceService, documentService);
        customerRequestService = new CustomerRequestService(
                customerRequestRepository,
                portalServiceRepository,
                taskRepository,
                feedbackRepository,
                customerProfileRepository,
                requestAccessService,
                paymentAuditLogRepository
        );
        realFileUploadService = new RealFileUploadService(
                uploadedDocumentRepository,
                customerRequestRepository,
                storageService
        );
        ReflectionTestUtils.setField(realFileUploadService, "maxFileSize", 20971520L);

        lenient().when(portalServiceRepository.findById(1L)).thenReturn(Optional.of(communityService));
        lenient().when(portalServiceRepository.existsById(1L)).thenReturn(true);

        lenient().when(requiredDocumentRepository.save(any(RequiredDocument.class))).thenAnswer(inv -> {
            RequiredDocument d = inv.getArgument(0);
            if (d.getId() == null) {
                ReflectionTestUtils.setField(d, "id", docIdSeq.incrementAndGet());
                docStore.add(d);
            }
            return d;
        });

        lenient().when(requiredDocumentRepository.saveAll(anyList())).thenAnswer(inv -> {
            List<RequiredDocument> list = inv.getArgument(0);
            return list;
        });

        lenient().when(requiredDocumentRepository.findByServiceIdOrderByDisplayOrderAscIdAsc(1L))
                .thenAnswer(inv -> docStore.stream()
                        .filter(d -> d.getService() != null && Long.valueOf(1L).equals(d.getService().getId()))
                        .sorted(Comparator
                                .comparing((RequiredDocument d) -> d.getDisplayOrder() != null ? d.getDisplayOrder() : 0)
                                .thenComparing(d -> d.getId() != null ? d.getId() : 0L))
                        .toList());

        lenient().when(requiredDocumentRepository.findByServiceIdAndActiveTrueOrderByDisplayOrderAscIdAsc(1L))
                .thenAnswer(inv -> docStore.stream()
                        .filter(d -> d.getService() != null
                                && Long.valueOf(1L).equals(d.getService().getId())
                                && Boolean.TRUE.equals(d.getActive()))
                        .sorted(Comparator
                                .comparing((RequiredDocument d) -> d.getDisplayOrder() != null ? d.getDisplayOrder() : 0)
                                .thenComparing(d -> d.getId() != null ? d.getId() : 0L))
                        .toList());

        lenient().when(requiredDocumentRepository.findById(anyLong())).thenAnswer(inv -> {
            Long targetId = inv.getArgument(0);
            return docStore.stream().filter(d -> targetId.equals(d.getId())).findFirst();
        });
    }

    @Test
    @DisplayName("1. Create service initializes documents as mandatory, active, and ordered")
    void testCreateServiceWithMultipleDocuments() {
        when(portalServiceRepository.save(any(PortalService.class))).thenReturn(communityService);

        CreateServiceRequest req = new CreateServiceRequest();
        req.setServiceName("Community Certificate");
        req.setDescription("Official community certificate");
        req.setActive(true);
        req.setDocuments(List.of("Aadhaar Card", "Address Proof", "Photograph", "Income Certificate"));

        portalServiceService.createService(req);

        assertEquals(4, docStore.size());
        for (int i = 0; i < 4; i++) {
            assertTrue(docStore.get(i).getMandatory());
            assertTrue(docStore.get(i).getActive());
            assertEquals(i, docStore.get(i).getDisplayOrder());
        }
    }

    @Test
    @DisplayName("2 & 3. Set mandatory/optional and disable document hides it from customer endpoint")
    void testMandatoryOptionalAndDisableVisibility() {
        DocumentRequest aadhaar = new DocumentRequest();
        aadhaar.setDocumentName("Aadhaar Card");
        aadhaar.setMandatory(true);
        aadhaar.setActive(true);

        DocumentRequest income = new DocumentRequest();
        income.setDocumentName("Income Certificate");
        income.setMandatory(false);
        income.setActive(true);

        DocumentRequest legacy = new DocumentRequest();
        legacy.setDocumentName("Old Ration Card");
        legacy.setMandatory(true);
        legacy.setActive(false);

        adminDocumentController.addDocument(1L, aadhaar);
        adminDocumentController.addDocument(1L, income);
        adminDocumentController.addDocument(1L, legacy);

        List<RequiredDocument> ownerView = adminDocumentController.getDocuments(1L);
        assertEquals(3, ownerView.size());

        List<RequiredDocument> customerView = serviceController.getDocuments(1L);
        assertEquals(2, customerView.size());
        assertEquals("Aadhaar Card", customerView.get(0).getDocumentName());
        assertTrue(customerView.get(0).getMandatory());
        assertEquals("Income Certificate", customerView.get(1).getDocumentName());
        assertFalse(customerView.get(1).getMandatory());
    }

    @Test
    @DisplayName("4 & 5. Edit document name and reorder documents persist accurately")
    void testEditDocumentNameAndReorder() {
        DocumentRequest d1 = new DocumentRequest();
        d1.setDocumentName("Aadhaar");
        d1.setMandatory(true);
        d1.setActive(true);
        RequiredDocument saved1 = adminDocumentController.addDocument(1L, d1);

        DocumentRequest d2 = new DocumentRequest();
        d2.setDocumentName("Photograph");
        d2.setMandatory(false);
        d2.setActive(true);
        RequiredDocument saved2 = adminDocumentController.addDocument(1L, d2);

        DocumentRequest rename = new DocumentRequest();
        rename.setDocumentName("Aadhaar Card");
        rename.setMandatory(true);
        rename.setActive(true);
        RequiredDocument updated = adminDocumentController.updateDocument(1L, saved1.getId(), rename);
        assertEquals("Aadhaar Card", updated.getDocumentName());

        List<RequiredDocument> reordered = adminDocumentController.reorderDocuments(
                1L, List.of(saved2.getId(), saved1.getId()));
        assertEquals(saved2.getId(), reordered.get(0).getId());
        assertEquals(0, reordered.get(0).getDisplayOrder());
        assertEquals(saved1.getId(), reordered.get(1).getId());
        assertEquals(1, reordered.get(1).getDisplayOrder());

        List<RequiredDocument> customerOrder = serviceController.getDocuments(1L);
        assertEquals("Photograph", customerOrder.get(0).getDocumentName());
        assertEquals("Aadhaar Card", customerOrder.get(1).getDocumentName());
    }

    @Test
    @DisplayName("6. Customer can submit request without uploading any documents")
    void testSubmitApplicationWithoutUploadingDocuments() {
        CustomerProfile profile = new CustomerProfile();
        profile.setCustomerName("Ravi Kumar");
        profile.setPhoneNumber("9876543210");

        when(customerProfileRepository.findByPhoneNumber("9876543210")).thenReturn(profile);
        when(customerRequestRepository.save(any(CustomerRequest.class))).thenAnswer(inv -> {
            CustomerRequest r = inv.getArgument(0);
            ReflectionTestUtils.setField(r, "id", 500L);
            return r;
        });
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        CustomerRequestDTO dto = new CustomerRequestDTO();
        dto.setCustomerName("Ravi Kumar");
        dto.setPhoneNumber("9876543210");
        dto.setServiceId(1L);

        CustomerRequest created = customerRequestService.createRequest(dto, "9876543210");
        assertNotNull(created);
        assertEquals(500L, created.getId());
        assertEquals("Community Certificate", created.getService().getServiceName());
    }

    @Test
    @DisplayName("9. Delete document disables instead of deleting when referenced by existing requests")
    void testDeleteDocumentSafeguardWhenReferencedByExistingRequests() {
        DocumentRequest d1 = new DocumentRequest();
        d1.setDocumentName("Income Certificate");
        d1.setMandatory(true);
        d1.setActive(true);
        RequiredDocument saved = adminDocumentController.addDocument(1L, d1);

        when(customerRequestRepository.existsByService_Id(1L)).thenReturn(true);

        Map<String, Object> result = adminDocumentController.deleteDocument(1L, saved.getId());

        assertEquals(false, result.get("deleted"));
        assertEquals(true, result.get("disabled"));
        assertFalse(saved.getActive());
        verify(requiredDocumentRepository, never()).delete(any());
        assertTrue(serviceController.getDocuments(1L).isEmpty());
        assertEquals(1, adminDocumentController.getDocuments(1L).size());
    }

    @Test
    @DisplayName("Category assignment updates only the target service without affecting other services")
    void testSafeCategoryAssignment() {
        ServiceCategory catA = new ServiceCategory();
        ReflectionTestUtils.setField(catA, "id", 10L);
        catA.setName("Certificates");
        catA.setServiceIds(new ArrayList<>(List.of(1L, 99L)));

        ServiceCategory catB = new ServiceCategory();
        ReflectionTestUtils.setField(catB, "id", 20L);
        catB.setName("Licenses");
        catB.setServiceIds(new ArrayList<>(List.of(88L)));

        when(serviceCategoryRepository.existsById(20L)).thenReturn(true);
        when(serviceCategoryRepository.findAll()).thenReturn(List.of(catA, catB));

        serviceCategoryService.assignServiceCategory(1L, 20L);

        assertEquals(List.of(99L), catA.getServiceIds());
        assertEquals(List.of(88L, 1L), catB.getServiceIds());
    }

    @Test
    @DisplayName("10. Owner-only authorization is enforced on AdminDocumentController & AdminServiceController")
    void testOwnerAuthorizationAnnotationsAndSecurityConfig() {
        PreAuthorize docPreAuth = AdminDocumentController.class.getAnnotation(PreAuthorize.class);
        assertNotNull(docPreAuth);
        assertEquals("hasAuthority('OWNER')", docPreAuth.value());

        PreAuthorize svcPreAuth = AdminServiceController.class.getAnnotation(PreAuthorize.class);
        assertNotNull(svcPreAuth);
        assertEquals("hasAuthority('OWNER')", svcPreAuth.value());

        assertTrue(Arrays.stream(SecurityConfig.PUBLIC_URL_PATTERNS)
                .noneMatch(p -> p.startsWith("/admin")));
    }

    @Test
    @DisplayName("Upload validation rejects dangerous extensions and GlobalExceptionHandler handles >20MB")
    void testUploadExtensionAndOversizeHandling() {
        CustomerRequest req = new CustomerRequest();
        ReflectionTestUtils.setField(req, "id", 10L);
        when(customerRequestRepository.findById(10L)).thenReturn(Optional.of(req));

        MockMultipartFile spoofedExe = new MockMultipartFile(
                "file", "payload.exe", "application/pdf", "MZ".getBytes());
        assertThrows(InvalidOperationException.class, () ->
                realFileUploadService.uploadFile(10L, "Aadhaar Card", "Aadhaar Card", spoofedExe, false));

        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        var response = handler.handleMaxUploadSize(new MaxUploadSizeExceededException(20L * 1024 * 1024));
        assertEquals(413, response.getStatusCode().value());
    }

    @Test
    @DisplayName("Document status calculation distinguishes PENDING mandatory, OPTIONAL_SKIPPED, UPLOADED, and historical uploads")
    void testDocumentStatusCalculationSourceOfTruth() {
        DocumentRequest d1 = new DocumentRequest();
        d1.setDocumentName("Aadhaar");
        d1.setMandatory(true);
        d1.setActive(true);
        adminDocumentController.addDocument(1L, d1);

        DocumentRequest d2 = new DocumentRequest();
        d2.setDocumentName("Aadhaar Card");
        d2.setMandatory(false);
        d2.setActive(true);
        adminDocumentController.addDocument(1L, d2);

        DocumentRequest d3 = new DocumentRequest();
        d3.setDocumentName("Disabled Doc");
        d3.setMandatory(true);
        d3.setActive(false);
        adminDocumentController.addDocument(1L, d3);

        CustomerRequest req = new CustomerRequest();
        ReflectionTestUtils.setField(req, "id", 77L);
        req.setService(communityService);
        when(customerRequestRepository.findById(77L)).thenReturn(Optional.of(req));

        UploadedDocument optUpload = new UploadedDocument();
        ReflectionTestUtils.setField(optUpload, "id", 901L);
        optUpload.setDocumentName("Aadhaar Card");
        optUpload.setDocumentType("Aadhaar Card");

        UploadedDocument historicalUpload = new UploadedDocument();
        ReflectionTestUtils.setField(historicalUpload, "id", 902L);
        historicalUpload.setDocumentName("Disabled Doc");
        historicalUpload.setDocumentType("Disabled Doc");

        when(uploadedDocumentRepository.findByRequest_IdAndResultDocument(77L, false))
                .thenReturn(List.of(optUpload, historicalUpload));

        RequestDocumentStatusSummaryDTO summary = documentService.getRequestDocumentStatus(77L);
        assertEquals(2, summary.getTotalActiveDocuments());
        assertEquals(1, summary.getUploadedCount());
        assertEquals(1, summary.getPendingMandatoryCount());
        assertEquals(0, summary.getSkippedOptionalCount());
        assertEquals("PENDING", summary.getDocuments().get(0).getStatus());
        assertEquals("UPLOADED", summary.getDocuments().get(1).getStatus());
        assertEquals(1, summary.getHistoricalOrAdditionalDocuments().size());
        assertEquals(902L, summary.getHistoricalOrAdditionalDocuments().get(0).getId());
    }
}
