package care.queue.controller;

import care.queue.auth.RequireAuth;
import care.queue.db_models.EmergencyRepository;
import care.queue.db_models.Employee;
import care.queue.db_models.EmployeeRepository;
import care.queue.db_models.Ticket;
import care.queue.db_models.TicketRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/employees")
@Tag(name = "Employees", description = "REST API for employee accounts, roles, and authentication")
public class EmployeeController {

    private final EmployeeRepository employeeRepository;
    private final EmergencyRepository emergencyRepository;
    private final TicketRepository ticketRepository;

    public EmployeeController(
            EmployeeRepository employeeRepository,
            EmergencyRepository emergencyRepository,
            TicketRepository ticketRepository) {
        this.employeeRepository = employeeRepository;
        this.emergencyRepository = emergencyRepository;
        this.ticketRepository = ticketRepository;
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate employee", description = "Verifies userName and password (plus ticketId and ticketNumber for Patient) and saves user info in HTTP session")
    public ResponseEntity<?> login(
            @RequestBody Map<String, Object> credentials,
            HttpSession session) {
        try {
            String userName = getStringField(credentials, "userName");
            if (userName == null) {
                userName = getStringField(credentials, "username");
            }
            String password = getStringField(credentials, "password");

            if (userName == null || userName.isBlank() || password == null || password.isBlank()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Both 'userName' and 'password' are required"));
            }

            String cleanUserName = userName.replace('\u00A0', ' ').trim();
            Optional<Employee> found = employeeRepository.findByUserNameIgnoreCase(cleanUserName);
            if (found.isEmpty()) {
                found = employeeRepository.findAll().stream()
                        .filter(emp -> emp.getUserName() != null
                                && emp.getUserName().replace('\u00A0', ' ').trim().equalsIgnoreCase(cleanUserName))
                        .findFirst();
            }
            if (found.isEmpty() || !Objects.equals(found.get().getPassword(), password)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Invalid userName or password"));
            }

            Employee employee = found.get();
            if ("Patient".equalsIgnoreCase(employee.getRole())) {
                Integer ticketId = parsePositiveInt(credentials.get("ticketId"));
                Integer ticketNumber = parsePositiveInt(credentials.get("ticketNumber"));
                if (ticketId == null || ticketNumber == null) {
                    return ResponseEntity.badRequest()
                            .body(Map.of("error", "Patient login requires both positive 'ticketId' and 'ticketNumber'"));
                }
                Optional<Ticket> ticketOpt = ticketRepository.findById(ticketId);
                if (ticketOpt.isEmpty() || ticketOpt.get().getTicketNumber() != ticketNumber) {
                    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                            .body(Map.of("error", "Invalid ticketId or ticketNumber"));
                }
                Ticket ticket = ticketOpt.get();
                session.setAttribute("EMPLOYEE_ID", employee.getId());
                session.setAttribute("USER", employee.getUserName());
                session.setAttribute("ROLE", employee.getRole());
                session.setAttribute("EMERGENCY_ID", ticket.getEmergencyId());
                session.setAttribute("TICKET_ID", ticket.getId());
                session.setAttribute("TICKET_NUMBER", ticket.getTicketNumber());

                Map<String, Object> body = new LinkedHashMap<>();
                body.put("id", employee.getId());
                body.put("emergencyId", ticket.getEmergencyId());
                body.put("name", employee.getName());
                body.put("userName", employee.getUserName());
                body.put("role", employee.getRole());
                body.put("ticketId", ticket.getId());
                body.put("ticketNumber", ticket.getTicketNumber());
                return ResponseEntity.ok(body);
            }

            session.setAttribute("EMPLOYEE_ID", employee.getId());
            session.setAttribute("USER", employee.getUserName());
            session.setAttribute("ROLE", employee.getRole());
            session.setAttribute("EMERGENCY_ID", employee.getEmergencyId());
            session.removeAttribute("TICKET_ID");
            session.removeAttribute("TICKET_NUMBER");

            return ResponseEntity.ok(employee);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to authenticate employee: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration", "Nurse", "Doctor"})
    @GetMapping
    @Operation(summary = "Get all employees", description = "Returns all employees sorted alphabetically by name")
    public ResponseEntity<?> getAll() {
        try {
            List<Employee> employees = employeeRepository.findAllByOrderByNameAsc();
            return ResponseEntity.ok(employees);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to load employees: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration", "Nurse", "Doctor"})
    @GetMapping("/{id}")
    @Operation(summary = "Get employee by ID")
    public ResponseEntity<?> getById(@PathVariable int id) {
        try {
            Optional<Employee> employee = employeeRepository.findById(id);
            if (employee.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Employee with id=" + id + " not found"));
            }
            return ResponseEntity.ok(employee.get());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to get employee: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration", "Nurse", "Doctor"})
    @GetMapping("/emergency/{emergencyId}")
    @Operation(summary = "Get employees by department ID", description = "Returns all employees assigned to the given Emergency department")
    public ResponseEntity<?> getByEmergencyId(
            @Parameter(description = "Emergency department ID", example = "1")
            @PathVariable int emergencyId) {
        try {
            List<Employee> employees = employeeRepository.findByEmergencyIdOrderByNameAsc(emergencyId);
            return ResponseEntity.ok(employees);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to load employees by emergencyId: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration", "Nurse", "Doctor"})
    @GetMapping("/search")
    @Operation(summary = "Search employees by name", description = "Returns all employees whose name contains the given substring")
    public ResponseEntity<?> searchByName(
            @Parameter(description = "Substring to match in employee name", example = "Olena")
            @RequestParam(name = "name") String name) {
        try {
            List<Employee> employees = employeeRepository.findByNameContainingIgnoreCaseOrderByNameAsc(name.trim());
            return ResponseEntity.ok(employees);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to search employees: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration"})
    @PostMapping
    @Operation(summary = "Create a new employee")
    public ResponseEntity<?> create(
            @Valid @RequestBody Employee employee,
            BindingResult bindingResult) {
        try {
            if (bindingResult.hasErrors()) {
                return ResponseEntity.badRequest().body(Map.of("error", formatValidationErrors(bindingResult)));
            }
            if (!emergencyRepository.existsById(employee.getEmergencyId())) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Emergency department with id=" + employee.getEmergencyId() + " not found"));
            }
            String normalizedUserName = employee.getUserName().trim();
            if (employeeRepository.existsByUserNameIgnoreCase(normalizedUserName)) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("error", "Employee with userName '" + normalizedUserName + "' already exists"));
            }
            if ("Patient".equalsIgnoreCase(employee.getRole().trim())
                    && employeeRepository.existsByRoleIgnoreCase("Patient")) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("error", "Only one user with role 'Patient' is allowed in the system"));
            }

            Employee entity = new Employee();
            copyFields(entity, employee);
            Employee saved = employeeRepository.save(entity);
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to create employee: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration"})
    @PutMapping("/{id}")
    @Operation(summary = "Update an employee by ID")
    public ResponseEntity<?> update(
            @PathVariable int id,
            @Valid @RequestBody Employee employee,
            BindingResult bindingResult) {
        try {
            if (bindingResult.hasErrors()) {
                return ResponseEntity.badRequest().body(Map.of("error", formatValidationErrors(bindingResult)));
            }
            Optional<Employee> existing = employeeRepository.findById(id);
            if (existing.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Employee with id=" + id + " not found"));
            }
            if (!emergencyRepository.existsById(employee.getEmergencyId())) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Emergency department with id=" + employee.getEmergencyId() + " not found"));
            }
            String normalizedUserName = employee.getUserName().trim();
            if (employeeRepository.existsByUserNameIgnoreCaseAndIdNot(normalizedUserName, id)) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("error", "Employee with userName '" + normalizedUserName + "' already exists"));
            }
            if ("Patient".equalsIgnoreCase(employee.getRole().trim())
                    && employeeRepository.existsByRoleIgnoreCaseAndIdNot("Patient", id)) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("error", "Only one user with role 'Patient' is allowed in the system"));
            }

            Employee entity = existing.get();
            copyFields(entity, employee);
            Employee updated = employeeRepository.save(entity);
            return ResponseEntity.ok(updated);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to update employee: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration"})
    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an employee by ID")
    public ResponseEntity<?> delete(@PathVariable int id) {
        try {
            Optional<Employee> existing = employeeRepository.findById(id);
            if (existing.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Employee with id=" + id + " not found"));
            }
            employeeRepository.delete(existing.get());
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Cannot delete employee id=" + id + " because they are assigned as a doctor to an office"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to delete employee: " + e.getMessage()));
        }
    }

    private String formatValidationErrors(BindingResult bindingResult) {
        return bindingResult.getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining("; "));
    }

    private String getStringField(Map<String, Object> map, String key) {
        Object val = map.get(key);
        return val != null ? String.valueOf(val) : null;
    }

    private Integer parsePositiveInt(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number number) {
            int value = number.intValue();
            return value > 0 ? value : null;
        }
        try {
            int value = Integer.parseInt(String.valueOf(raw).trim());
            return value > 0 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void copyFields(Employee target, Employee source) {
        target.setEmergencyId(source.getEmergencyId());
        target.setName(source.getName().trim());
        target.setUserName(source.getUserName().trim());
        target.setRole(source.getRole().trim());
        target.setPassword(source.getPassword());
    }
}