package care.queue.controller;

import care.queue.auth.RequireAuth;
import care.queue.db_models.Employee;
import care.queue.db_models.EmployeeRepository;
import care.queue.db_models.Ticket;
import care.queue.db_models.TicketRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Auth", description = "Cookie/session authentication using EmployeeRepository (userName, role, password)")
public class AuthController {

    private final EmployeeRepository employeeRepository;
    private final TicketRepository ticketRepository;

    public AuthController(EmployeeRepository employeeRepository, TicketRepository ticketRepository) {
        this.employeeRepository = employeeRepository;
        this.ticketRepository = ticketRepository;
    }

    @PostMapping("/login")
    @Operation(
            summary = "Log in with userName and password (plus ticketId and ticketNumber for Patient)",
            description = "Validates credentials against EmployeeRepository and starts an HTTP session cookie. For Patient role, both ticketId and ticketNumber are required and verified against TicketRepository."
    )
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
                return ResponseEntity.ok(toPatientAuthResponse(employee, ticket.getId(), ticket.getTicketNumber(), ticket.getEmergencyId()));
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
                    .body(Map.of("error", "Failed to log in: " + e.getMessage()));
        }
    }

    @PostMapping("/logout")
    @Operation(summary = "Log out", description = "Invalidates the current HTTP session")
    public ResponseEntity<?> logout(HttpServletRequest request) {
        try {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to log out: " + e.getMessage()));
        }
    }

    @RequireAuth
    @GetMapping("/me")
    @Operation(summary = "Get current logged-in employee", description = "Returns the authenticated Employee (and verified ticketId/ticketNumber for Patient) from the active session")
    public ResponseEntity<?> me(HttpSession session) {
        try {
            Integer employeeId = (Integer) session.getAttribute("EMPLOYEE_ID");
            if (employeeId == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Unauthorized: please log in"));
            }
            Optional<Employee> employeeOpt = employeeRepository.findById(employeeId);
            if (employeeOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Session user no longer exists"));
            }
            Employee employee = employeeOpt.get();
            if ("Patient".equalsIgnoreCase(employee.getRole())) {
                Integer ticketId = (Integer) session.getAttribute("TICKET_ID");
                Integer ticketNumber = (Integer) session.getAttribute("TICKET_NUMBER");
                if (ticketId == null || ticketNumber == null) {
                    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                            .body(Map.of("error", "Patient session is missing ticketId or ticketNumber"));
                }
                Optional<Ticket> ticketOpt = ticketRepository.findById(ticketId);
                if (ticketOpt.isEmpty() || ticketOpt.get().getTicketNumber() != ticketNumber) {
                    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                            .body(Map.of("error", "Patient session ticket credentials are invalid"));
                }
                return ResponseEntity.ok(toPatientAuthResponse(
                        employee, ticketId, ticketNumber, ticketOpt.get().getEmergencyId()));
            }
            return ResponseEntity.ok(employee);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to get current user: " + e.getMessage()));
        }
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

    private Map<String, Object> toPatientAuthResponse(
            Employee employee,
            int ticketId,
            int ticketNumber,
            int emergencyId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", employee.getId());
        body.put("emergencyId", emergencyId);
        body.put("name", employee.getName());
        body.put("userName", employee.getUserName());
        body.put("role", employee.getRole());
        body.put("ticketId", ticketId);
        body.put("ticketNumber", ticketNumber);
        return body;
    }
}