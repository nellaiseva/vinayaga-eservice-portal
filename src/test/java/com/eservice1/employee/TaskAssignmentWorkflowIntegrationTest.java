package com.eservice1.employee;

import com.eservice1.common.Role;
import com.eservice1.common.exception.InvalidOperationException;
import com.eservice1.customer.entity.CustomerProfile;
import com.eservice1.customer.repository.CustomerProfileRepository;
import com.eservice1.employee.dto.EmployeeDashboardStatsDTO;
import com.eservice1.employee.dto.EmployeePerformanceDTO;
import com.eservice1.employee.entity.Employee;
import com.eservice1.employee.entity.Priority;
import com.eservice1.employee.entity.Task;
import com.eservice1.employee.entity.TaskStatus;
import com.eservice1.employee.repository.EmployeeRepository;
import com.eservice1.employee.repository.TaskRepository;
import com.eservice1.employee.service.EmployeeService;
import com.eservice1.employee.service.TaskService;
import com.eservice1.service.entity.PortalService;
import com.eservice1.service.repository.PortalServiceRepository;
import com.eservice1.submission.dto.CustomerRequestDTO;
import com.eservice1.submission.entity.CustomerRequest;
import com.eservice1.submission.entity.PaymentStatus;
import com.eservice1.submission.entity.RequestStatus;
import com.eservice1.submission.repository.CustomerRequestRepository;
import com.eservice1.submission.repository.PaymentAuditLogRepository;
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
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class TaskAssignmentWorkflowIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CustomerRequestService requestService;
    @Autowired private CustomerRequestRepository requestRepository;
    @Autowired private TaskRepository taskRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CustomerProfileRepository customerProfileRepository;
    @Autowired private PortalServiceRepository serviceRepository;
    @Autowired private PaymentAuditLogRepository paymentAuditLogRepository;
    @Autowired private TaskService taskService;
    @Autowired private EmployeeService employeeService;
    @Autowired private PasswordEncoder passwordEncoder;

    private static final String OWNER_PHONE    = "6666666001";
    private static final String EMP_A_PHONE    = "6666666002";
    private static final String EMP_B_PHONE    = "6666666003";
    private static final String CUSTOMER_PHONE = "6666666004";
    private static final String EMP_INACTIVE   = "6666666005";

    private Employee employeeA;
    private Employee employeeB;
    private Employee inactiveEmployee;
    private PortalService testService;

    @BeforeEach
    void setUp() {
        cleanTestData();

        testService = new PortalService();
        testService.setServiceName("AssignWorkflowSvc " + System.nanoTime());
        testService.setActive(true);
        testService = serviceRepository.save(testService);

        createUser(EMP_A_PHONE, Role.EMPLOYEE);
        createUser(EMP_B_PHONE, Role.EMPLOYEE);
        createUser(CUSTOMER_PHONE, Role.CUSTOMER);
        createUser(EMP_INACTIVE, Role.EMPLOYEE);

        employeeA = createEmployee("Assign Worker A", EMP_A_PHONE, true);
        employeeB = createEmployee("Assign Worker B", EMP_B_PHONE, true);
        inactiveEmployee = createEmployee("Inactive Worker", EMP_INACTIVE, false);

        CustomerProfile customerProfile = new CustomerProfile();
        customerProfile.setPhoneNumber(CUSTOMER_PHONE);
        customerProfile.setCustomerName("Workflow Customer");
        customerProfile.setDob("1995-05-15");
        customerProfileRepository.save(customerProfile);
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    private void cleanTestData() {
        for (CustomerRequest req : requestRepository.findAll()) {
            if (CUSTOMER_PHONE.equals(req.getPhoneNumber())) {
                paymentAuditLogRepository.deleteAll(
                        paymentAuditLogRepository.findByRequestIdOrderByPerformedAtAsc(req.getId()));
                taskRepository.findAll().stream()
                        .filter(t -> t.getRequest() != null && req.getId().equals(t.getRequest().getId()))
                        .forEach(taskRepository::delete);
                requestRepository.delete(req);
            }
        }
        for (String phone : List.of(EMP_A_PHONE, EMP_B_PHONE, CUSTOMER_PHONE, EMP_INACTIVE)) {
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
                serviceRepository.deleteById(testService.getId());
            } catch (Exception ignored) {
            }
            testService = null;
        }
    }

    private void createUser(String phone, Role role) {
        User user = new User();
        user.setName("User " + phone);
        user.setPhoneNumber(phone);
        user.setPassword(passwordEncoder.encode("Password@123"));
        user.setRole(role);
        userRepository.save(user);
    }

    private Employee createEmployee(String name, String phone, boolean active) {
        Employee emp = new Employee();
        emp.setName(name);
        emp.setPhoneNumber(phone);
        emp.setActive(active);
        return employeeRepository.save(emp);
    }

    private CustomerRequest createPendingRequest() {
        CustomerRequestDTO dto = new CustomerRequestDTO();
        dto.setCustomerName("Workflow Customer");
        dto.setPhoneNumber(CUSTOMER_PHONE);
        dto.setServiceId(testService.getId());
        return requestService.createRequest(dto, CUSTOMER_PHONE);
    }

    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor asOwner() {
        return SecurityMockMvcRequestPostProcessors.user(OWNER_PHONE)
                .authorities(new SimpleGrantedAuthority("OWNER"));
    }

    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor asEmployee(String phone) {
        return SecurityMockMvcRequestPostProcessors.user(phone)
                .authorities(new SimpleGrantedAuthority("EMPLOYEE"));
    }

    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor asCustomer() {
        return SecurityMockMvcRequestPostProcessors.user(CUSTOMER_PHONE)
                .authorities(new SimpleGrantedAuthority("CUSTOMER"));
    }

    @Test
    @DisplayName("1. Owner assignment and employee self-assignment both set Task and CustomerRequest to IN_PROGRESS")
    void ownerAssignAndSelfAssignProduceIdenticalInProgressStatuses() throws Exception {
        CustomerRequest ownerAssignedReq = createPendingRequest();
        CustomerRequest selfAssignedReq = createPendingRequest();

        assertEquals(RequestStatus.PENDING, ownerAssignedReq.getStatus());
        assertEquals(TaskStatus.PENDING, taskRepository.findByRequestId(ownerAssignedReq.getId()).getStatus());

        // Owner assigns Employee A
        mockMvc.perform(post("/employee/tasks/" + ownerAssignedReq.getId() + "/assign/" + employeeA.getId())
                        .with(asOwner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // Employee B self-assigns second request
        mockMvc.perform(post("/employee/tasks/" + selfAssignedReq.getId() + "/self-assign")
                        .with(asEmployee(EMP_B_PHONE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        CustomerRequest reloadedOwnerReq = requestRepository.findById(ownerAssignedReq.getId()).orElseThrow();
        Task reloadedOwnerTask = taskRepository.findByRequestId(ownerAssignedReq.getId());
        CustomerRequest reloadedSelfReq = requestRepository.findById(selfAssignedReq.getId()).orElseThrow();
        Task reloadedSelfTask = taskRepository.findByRequestId(selfAssignedReq.getId());

        assertEquals(RequestStatus.IN_PROGRESS, reloadedOwnerReq.getStatus());
        assertEquals(TaskStatus.IN_PROGRESS, reloadedOwnerTask.getStatus());
        assertEquals(employeeA.getId(), reloadedOwnerTask.getEmployee().getId());

        assertEquals(RequestStatus.IN_PROGRESS, reloadedSelfReq.getStatus());
        assertEquals(TaskStatus.IN_PROGRESS, reloadedSelfTask.getStatus());
        assertEquals(employeeB.getId(), reloadedSelfTask.getEmployee().getId());

        // Identical statuses regardless of assignment source
        assertEquals(reloadedOwnerReq.getStatus(), reloadedSelfReq.getStatus());
        assertEquals(reloadedOwnerTask.getStatus(), reloadedSelfTask.getStatus());
    }

    @Test
    @DisplayName("2. Completed tasks cannot be reassigned or self-assigned, and inactive employees are rejected")
    void completedTasksCannotBeReassignedOrSelfAssigned() throws Exception {
        CustomerRequest req = createPendingRequest();
        Task assigned = taskService.assignEmployee(req.getId(), employeeA.getId());
        taskService.completeTask(assigned.getId(),
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        EMP_A_PHONE, null, List.of(new SimpleGrantedAuthority("EMPLOYEE"))));

        // Reassigning a completed task fails
        assertThrows(InvalidOperationException.class,
                () -> taskService.assignEmployee(req.getId(), employeeB.getId()));

        // Self-assigning a completed task fails
        assertThrows(InvalidOperationException.class,
                () -> taskService.selfAssign(req.getId(), EMP_B_PHONE));

        // Assigning to an inactive employee fails
        CustomerRequest req2 = createPendingRequest();
        assertThrows(InvalidOperationException.class,
                () -> taskService.assignEmployee(req2.getId(), inactiveEmployee.getId()));
    }

    @Test
    @DisplayName("3. Unauthorized roles cannot assign employees; only assigned employee or owner can operate on assigned task")
    void authorizationAndOwnershipEnforced() throws Exception {
        CustomerRequest req = createPendingRequest();

        // EMPLOYEE and CUSTOMER cannot call owner assign endpoint
        mockMvc.perform(post("/employee/tasks/" + req.getId() + "/assign/" + employeeA.getId())
                        .with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/employee/tasks/" + req.getId() + "/assign/" + employeeA.getId())
                        .with(asCustomer()))
                .andExpect(status().isForbidden());

        // Owner assigns to Employee A
        mockMvc.perform(post("/employee/tasks/" + req.getId() + "/assign/" + employeeA.getId())
                        .with(asOwner()))
                .andExpect(status().isOk());

        Task task = taskRepository.findByRequestId(req.getId());

        // Unassigned Employee B cannot update payment, accept, set priority, or complete
        mockMvc.perform(post("/requests/" + req.getId() + "/payment")
                        .with(asEmployee(EMP_B_PHONE))
                        .param("status", "PAID")
                        .param("amount", "500"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/employee/tasks/" + task.getId() + "/accept")
                        .with(asEmployee(EMP_B_PHONE)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/employee/tasks/" + task.getId() + "/complete")
                        .with(asEmployee(EMP_B_PHONE)))
                .andExpect(status().isForbidden());

        // Assigned employee calling accept on an already IN_PROGRESS task is idempotent (200 OK, stays IN_PROGRESS)
        mockMvc.perform(post("/employee/tasks/" + task.getId() + "/accept")
                        .with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // Owner cannot accidentally self-assign an already-assigned task via /self-assign
        mockMvc.perform(post("/employee/tasks/" + req.getId() + "/self-assign")
                        .with(asOwner()))
                .andExpect(status().isForbidden());

        // Another employee cannot self-assign an already-assigned task
        mockMvc.perform(post("/employee/tasks/" + req.getId() + "/self-assign")
                        .with(asEmployee(EMP_B_PHONE)))
                .andExpect(status().isBadRequest());

        assertEquals(employeeA.getId(), taskRepository.findByRequestId(req.getId()).getEmployee().getId());
    }

    @Test
    @DisplayName("4. Payment and completion workflows succeed after owner assignment and self-assignment")
    void paymentAndCompletionWorkAfterOwnerAndSelfAssignment() throws Exception {
        CustomerRequest ownerReq = createPendingRequest();
        CustomerRequest selfReq = createPendingRequest();

        // Workflow 1: Owner assign -> Payment -> Complete
        mockMvc.perform(post("/employee/tasks/" + ownerReq.getId() + "/assign/" + employeeA.getId())
                        .with(asOwner()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/requests/" + ownerReq.getId() + "/payment")
                        .with(asEmployee(EMP_A_PHONE))
                        .param("status", "PAID")
                        .param("amount", "250"))
                .andExpect(status().isOk());

        Task ownerTask = taskRepository.findByRequestId(ownerReq.getId());
        mockMvc.perform(post("/employee/tasks/" + ownerTask.getId() + "/complete")
                        .with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Workflow 2: Self assign -> Payment -> Complete
        mockMvc.perform(post("/employee/tasks/" + selfReq.getId() + "/self-assign")
                        .with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/requests/" + selfReq.getId() + "/payment")
                        .with(asEmployee(EMP_A_PHONE))
                        .param("status", "PAID")
                        .param("amount", "300"))
                .andExpect(status().isOk());

        Task selfTask = taskRepository.findByRequestId(selfReq.getId());
        mockMvc.perform(post("/employee/tasks/" + selfTask.getId() + "/complete")
                        .with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        assertEquals(RequestStatus.COMPLETED, requestRepository.findById(ownerReq.getId()).orElseThrow().getStatus());
        assertEquals(RequestStatus.COMPLETED, requestRepository.findById(selfReq.getId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("5. Dashboard stats count IN_PROGRESS and legacy ACCEPTED records consistently without double counting")
    void dashboardStatsCountInProgressAndLegacyAcceptedConsistently() throws Exception {
        // 1. Newly owner-assigned task (IN_PROGRESS)
        CustomerRequest activeReq = createPendingRequest();
        taskService.assignEmployee(activeReq.getId(), employeeA.getId());

        // 2. Legacy ACCEPTED task (simulated historical DB record)
        CustomerRequest legacyReq = new CustomerRequest();
        legacyReq.setCustomerName("Legacy Customer");
        legacyReq.setPhoneNumber(CUSTOMER_PHONE);
        legacyReq.setService(testService);
        legacyReq.setStatus(RequestStatus.IN_PROGRESS);
        legacyReq.setPaymentStatus(PaymentStatus.UNPAID);
        legacyReq.setAmount(0.0);
        legacyReq.setCreatedAt(LocalDateTime.now());
        legacyReq = requestRepository.saveAndFlush(legacyReq);

        Task legacyTask = new Task();
        legacyTask.setRequest(legacyReq);
        legacyTask.setEmployee(employeeA);
        legacyTask.setStatus(TaskStatus.ACCEPTED);
        legacyTask.setPriority(Priority.MEDIUM);
        legacyTask = taskRepository.save(legacyTask);

        // Employee dashboard stats must include both IN_PROGRESS and legacy ACCEPTED in inProgressTasks, with 0 double-counting
        EmployeeDashboardStatsDTO empStats = taskService.getDashboardStats(EMP_A_PHONE);
        assertEquals(0L, empStats.getPendingTasks());
        assertEquals(0L, empStats.getAssignedTasks());
        assertEquals(2L, empStats.getInProgressTasks());
        assertEquals(0L, empStats.getCompletedTasks());
        assertEquals(2L, empStats.getPendingTasks() + empStats.getAssignedTasks()
                + empStats.getInProgressTasks() + empStats.getCompletedTasks());

        mockMvc.perform(get("/employee/tasks/dashboard/stats")
                        .with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inProgressTasks").value(2))
                .andExpect(jsonPath("$.assignedTasks").value(0));

        // EmployeePerformanceDTO also counts IN_PROGRESS + legacy ACCEPTED consistently
        EmployeePerformanceDTO perf = employeeService.getEmployeePerformance(employeeA.getId());
        assertEquals(2L, perf.getAssignedTasks());
        assertEquals(2L, perf.getInProgressTasks());
        assertEquals(0L, perf.getPendingTasks());
        assertEquals(0L, perf.getCompletedTasks());

        // Legacy ACCEPTED task can still complete cleanly through payment & completion
        mockMvc.perform(post("/requests/" + legacyReq.getId() + "/payment")
                        .with(asEmployee(EMP_A_PHONE))
                        .param("status", "PAID")
                        .param("amount", "100"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/employee/tasks/" + legacyTask.getId() + "/complete")
                        .with(asEmployee(EMP_A_PHONE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }
}
