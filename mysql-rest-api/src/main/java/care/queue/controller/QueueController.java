package care.queue.controller;

import care.queue.auth.RequireAuth;
import care.queue.db_models.EmergencyQueueLengthItem;
import care.queue.db_models.Employee;
import care.queue.db_models.Ticket;
import care.queue.db_models.TicketQueueItem;
import care.queue.service.QueueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/queue")
@Tag(name = "Queue", description = "REST API for queue servicing via QueueService")
public class QueueController {

    private final QueueService queueService;

    public QueueController(QueueService queueService) {
        this.queueService = queueService;
    }

    @GetMapping
    @RequireAuth({"SysAdmin", "Administration", "Nurse", "Doctor"})
    @Operation(
            summary = "Get active queue by date and department from DB view v_ticket_queue",
            description = "Excludes Finished and Canceled, sorted by priority (levelCTAS) then registerTime, numbered sequentially (0 for InTheDoctorOffice)"
    )
    public ResponseEntity<?> getQueueByDateAndEmergency(
            @Parameter(description = "Date in ISO format (YYYY-MM-DD)", example = "2026-11-23")
            @RequestParam(name = "date")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "Emergency department ID", example = "1")
            @RequestParam(name = "emergencyId") int emergencyId) {
        try {
            List<TicketQueueItem> queue = queueService.findQueueByDateAndEmergency(date, emergencyId);
            return ResponseEntity.ok(queue);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to load queue from view: " + e.getMessage()));
        }
    }

    @GetMapping("/dashboard")
    @Operation(
            summary = "Get DashBoard queue list from DB view v_ticket_queue",
            description = "Uses the same v_ticket_queue view without tickets in InTheDoctorOffice state"
    )
    public ResponseEntity<?> getDashboardQueue(
            @Parameter(description = "Date in ISO format (YYYY-MM-DD)", example = "2026-11-23")
            @RequestParam(name = "date")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "Emergency department ID", example = "1")
            @RequestParam(name = "emergencyId") int emergencyId) {
        try {
            List<TicketQueueItem> dashboard = queueService.findDashboardQueue(date, emergencyId);
            return ResponseEntity.ok(dashboard);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to load dashboard queue from view: " + e.getMessage()));
        }
    }

    @GetMapping("/length/{emergencyId}")
    @Operation(
            summary = "Get current queue length for a specific Emergency department",
            description = "Counts waiting tickets (state not in InTheDoctorOffice, Finished, Canceled) for emergencyId"
    )
    public ResponseEntity<?> getCurrentQueueLengthByEmergency(
            @Parameter(description = "Emergency department ID", example = "1")
            @PathVariable int emergencyId) {
        try {
            int queueLength = queueService.countCurrentQueueLengthByEmergencyId(emergencyId);
            return ResponseEntity.ok(Map.of(
                    "emergencyId", emergencyId,
                    "queueLength", queueLength
            ));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to count current queue length: " + e.getMessage()));
        }
    }

    @GetMapping("/emergencies")
    @Operation(
            summary = "Get all Emergencies with current queue lengths",
            description = "Returns ID, name, city, and current queueLength sorted alphabetically by city and descending by queueLength"
    )
    public ResponseEntity<?> findAllEmergenciesWithCurrentQueueLength() {
        try {
            List<EmergencyQueueLengthItem> result = queueService.findAllEmergenciesWithCurrentQueueLength();
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to load emergencies with queue lengths: " + e.getMessage()));
        }
    }

    @GetMapping("/emergencies/city/{city}")
    @Operation(
            summary = "Get Emergencies filtered by city with current queue lengths",
            description = "Filters Emergency departments by city and returns ID, name, city, and current queueLength"
    )
    public ResponseEntity<?> findEmergenciesByCityWithCurrentQueueLength(
            @Parameter(description = "City name", example = "Toronto")
            @PathVariable String city) {
        try {
            List<EmergencyQueueLengthItem> result = queueService.findEmergenciesByCityWithCurrentQueueLength(city);
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to load emergencies by city with queue lengths: " + e.getMessage()));
        }
    }

    @GetMapping("/doctor-time/average")
    @Operation(
            summary = "Get average patient time with doctor (invitaionToOfficeTime -> finishTime)",
            description = "Calculates average minutes between invitaionToOfficeTime and finishTime for the given Emergency department and date range"
    )
    public ResponseEntity<?> getAveragePatientDoctorTime(
            @Parameter(description = "Emergency department ID", example = "1")
            @RequestParam(name = "emergencyId") int emergencyId,
            @Parameter(description = "Period start date (YYYY-MM-DD)", example = "2026-11-27")
            @RequestParam(name = "startDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @Parameter(description = "Period end date (YYYY-MM-DD)", example = "2026-11-27")
            @RequestParam(name = "endDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        try {
            double averageMinutes = queueService.calculateAveragePatientDoctorTimeMinutes(emergencyId, startDate, endDate);
            return ResponseEntity.ok(Map.of(
                    "emergencyId", emergencyId,
                    "startDate", startDate,
                    "endDate", endDate,
                    "averageMinutes", averageMinutes
            ));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to calculate average patient doctor time: " + e.getMessage()));
        }
    }

    @GetMapping("/doctor-time/max")
    @Operation(
            summary = "Get maximum patient time with doctor (invitaionToOfficeTime -> finishTime)",
            description = "Calculates maximum minutes between invitaionToOfficeTime and finishTime for the given Emergency department and date range"
    )
    public ResponseEntity<?> getMaxPatientDoctorTime(
            @Parameter(description = "Emergency department ID", example = "1")
            @RequestParam(name = "emergencyId") int emergencyId,
            @Parameter(description = "Period start date (YYYY-MM-DD)", example = "2026-11-27")
            @RequestParam(name = "startDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @Parameter(description = "Period end date (YYYY-MM-DD)", example = "2026-11-27")
            @RequestParam(name = "endDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        try {
            double maxMinutes = queueService.calculateMaxPatientDoctorTimeMinutes(emergencyId, startDate, endDate);
            return ResponseEntity.ok(Map.of(
                    "emergencyId", emergencyId,
                    "startDate", startDate,
                    "endDate", endDate,
                    "maxMinutes", maxMinutes
            ));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to calculate max patient doctor time: " + e.getMessage()));
        }
    }

    @GetMapping("/tickets/{id}")
    @Operation(summary = "Get queue ticket by ID")
    public ResponseEntity<?> getById(@PathVariable int id) {
        try {
            return ResponseEntity.ok(queueService.findById(id));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to get ticket: " + e.getMessage()));
        }
    }

    @GetMapping("/number/{ticketNumber}")
    @Operation(
            summary = "Find ticket by unique ticketNumber",
            description = "Returns the matching ticket or JSON null if not found"
    )
    public ResponseEntity<?> getByTicketNumber(
            @Parameter(description = "Unique random ticket number", example = "482915")
            @PathVariable int ticketNumber) {
        try {
            Optional<Ticket> ticket = queueService.findByTicketNumber(ticketNumber);
            if (ticket.isEmpty()) {
                return ResponseEntity.ok()
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("null");
            }
            return ResponseEntity.ok(ticket.get());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to find ticket by number: " + e.getMessage()));
        }
    }

    @GetMapping("/by-date")
    @Operation(
            summary = "Get all tickets for a specific date (reports)",
            description = "Returns all tickets registered on the given date sorted by registerTime ascending"
    )
    public ResponseEntity<?> getByDate(
            @Parameter(description = "Date in ISO format (YYYY-MM-DD)", example = "2026-11-23")
            @RequestParam(name = "date")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        try {
            return ResponseEntity.ok(queueService.findByDate(date));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to load tickets by date: " + e.getMessage()));
        }
    }

    @GetMapping("/by-date-and-emergency")
    @Operation(
            summary = "Get all tickets for a specific date and department (reports)",
            description = "Returns all tickets for the given date and emergencyId sorted by registerTime ascending"
    )
    public ResponseEntity<?> getByDateAndEmergency(
            @Parameter(description = "Date in ISO format (YYYY-MM-DD)", example = "2026-11-23")
            @RequestParam(name = "date")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "Emergency department ID", example = "1")
            @RequestParam(name = "emergencyId") int emergencyId) {
        try {
            return ResponseEntity.ok(queueService.findByDateAndEmergency(date, emergencyId));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to load tickets by date and emergencyId: " + e.getMessage()));
        }
    }

    @RequireAuth
    @PostMapping
    @Operation(
            summary = "Register a new ticket in queue via QueueService",
            description = "Always sets registerTime to system time and officeNumber, invitaionToOfficeTime, appointStartTime, finishTime to null"
    )
    public ResponseEntity<?> create(
            @Valid @RequestBody Ticket ticket,
            BindingResult bindingResult) {
        try {
            if (bindingResult.hasErrors()) {
                return ResponseEntity.badRequest().body(Map.of("error", formatValidationErrors(bindingResult)));
            }
            Ticket saved = queueService.createTicket(ticket);
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to create queue ticket: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration", "Doctor", "Nurse", "WaitingRoom"})
    @PutMapping("/{id}")
    @Operation(
            summary = "Update queue ticket stage via QueueService",
            description = "Updates ticket stage/fields and creates a queue notification if levelCTAS priority decreased"
    )
    public ResponseEntity<?> update(
            @PathVariable int id,
            @Valid @RequestBody Ticket ticket,
            BindingResult bindingResult) {
        try {
            if (bindingResult.hasErrors()) {
                return ResponseEntity.badRequest().body(Map.of("error", formatValidationErrors(bindingResult)));
            }
            Ticket updated = queueService.updateTicket(id, ticket);
            return ResponseEntity.ok(updated);
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to update queue ticket: " + e.getMessage()));
        }
    }

    @RequireAuth("Doctor")
    @PostMapping("/invite-next")
    @Operation(
            summary = "Invite first waiting patient (InLine -> Invited, Doctor only)",
            description = "Finds doctor's office by session EMPLOYEE_ID, picks the first InLine patient in that department, sets state=Invited, officeNumber, and invitaionToOfficeTime=now"
    )
    public ResponseEntity<?> inviteNextPatient(HttpSession session) {
        try {
            Integer doctorId = (Integer) session.getAttribute("EMPLOYEE_ID");
            if (doctorId == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Unauthorized: please log in"));
            }
            return ResponseEntity.ok(queueService.inviteFirstInLinePatient(doctorId));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to invite next patient: " + e.getMessage()));
        }
    }

    @RequireAuth("Doctor")
    @PostMapping("/start-appointment")
    @Operation(
            summary = "Start doctor appointment (Invited -> InTheDoctorOffice, Doctor only)",
            description = "Finds the Invited patient assigned to the doctor's office, sets state=InTheDoctorOffice and appointStartTime=now"
    )
    public ResponseEntity<?> startAppointment(HttpSession session) {
        try {
            Integer doctorId = (Integer) session.getAttribute("EMPLOYEE_ID");
            if (doctorId == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Unauthorized: please log in"));
            }
            return ResponseEntity.ok(queueService.startAppointment(doctorId));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to start appointment: " + e.getMessage()));
        }
    }

    @RequireAuth("Doctor")
    @PostMapping("/finish-appointment")
    @Operation(
            summary = "Finish doctor appointment (InTheDoctorOffice -> Finished, Doctor only)",
            description = "Finds the InTheDoctorOffice patient assigned to the doctor's office, sets state=Finished and finishTime=now"
    )
    public ResponseEntity<?> finishAppointment(HttpSession session) {
        try {
            Integer doctorId = (Integer) session.getAttribute("EMPLOYEE_ID");
            if (doctorId == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Unauthorized: please log in"));
            }
            return ResponseEntity.ok(queueService.finishAppointment(doctorId));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to finish appointment: " + e.getMessage()));
        }
    }

    @RequireAuth({"Doctor", "Patient"})
    @PostMapping("/temp-left-line")
    @Operation(
            summary = "Mark ticket as temporarily left line (TempLeftLine, Doctor or Patient)",
            description = "Patient: verifies both session TICKET_ID and TICKET_NUMBER and transitions InLine -> TempLeftLine. Doctor: transitions the office's Invited patient to TempLeftLine and sets finishTime=now."
    )
    public ResponseEntity<?> markTempLeftLine(HttpSession session) {
        try {
            Integer employeeId = (Integer) session.getAttribute("EMPLOYEE_ID");
            String role = (String) session.getAttribute("ROLE");
            if (employeeId == null || role == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Unauthorized: please log in"));
            }
            Integer sessionTicketId = (Integer) session.getAttribute("TICKET_ID");
            Integer sessionTicketNumber = (Integer) session.getAttribute("TICKET_NUMBER");
            return ResponseEntity.ok(
                    queueService.markTempLeftLine(employeeId, role, sessionTicketId, sessionTicketNumber));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to mark ticket as TempLeftLine: " + e.getMessage()));
        }
    }

    @RequireAuth({"Doctor", "Patient"})
    @PostMapping("/cancel")
    @Operation(
            summary = "Cancel ticket (Canceled, Doctor or Patient)",
            description = "Patient: verifies both session TICKET_ID and TICKET_NUMBER and cancels their waiting ticket. Doctor: cancels the office's Invited/active patient ticket and sets finishTime=now."
    )
    public ResponseEntity<?> cancelTicket(HttpSession session) {
        try {
            Integer employeeId = (Integer) session.getAttribute("EMPLOYEE_ID");
            String role = (String) session.getAttribute("ROLE");
            if (employeeId == null || role == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Unauthorized: please log in"));
            }
            Integer sessionTicketId = (Integer) session.getAttribute("TICKET_ID");
            Integer sessionTicketNumber = (Integer) session.getAttribute("TICKET_NUMBER");
            return ResponseEntity.ok(
                    queueService.cancelTicket(employeeId, role, sessionTicketId, sessionTicketNumber));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to cancel ticket: " + e.getMessage()));
        }
    }

    @PostMapping("/patient-login/{ticketNumber}")
    @Operation(
            summary = "Register/authorize client for queue viewing by unique ticketNumber",
            description = "Verifies ticket existence, authorizes under the single Patient employee account, and stores fixed EMPLOYEE_ID, ROLE=Patient, TICKET_ID, and TICKET_NUMBER in HttpSession"
    )
    public ResponseEntity<?> registerPatientClient(
            @Parameter(description = "Unique ticket number", example = "309112")
            @PathVariable int ticketNumber,
            HttpSession session) {
        try {
            QueueService.PatientSessionData sessionData = queueService.registerPatientForQueueView(ticketNumber);
            Employee patientEmployee = sessionData.employee();
            Ticket ticket = sessionData.ticket();

            session.setAttribute("EMPLOYEE_ID", patientEmployee.getId());
            session.setAttribute("USER", patientEmployee.getUserName());
            session.setAttribute("ROLE", patientEmployee.getRole());
            session.setAttribute("EMERGENCY_ID", ticket.getEmergencyId());
            session.setAttribute("TICKET_ID", ticket.getId());
            session.setAttribute("TICKET_NUMBER", ticket.getTicketNumber());

            return ResponseEntity.ok(toPatientSessionResponse(patientEmployee, ticket));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to register patient session: " + e.getMessage()));
        }
    }

    @RequireAuth("Patient")
    @GetMapping("/my-position")
    @Operation(
            summary = "Get current patient ticket ordinal number in queue (Patient only)",
            description = "Verifies session TICKET_ID and TICKET_NUMBER and returns the ticket's current queueNumber from v_ticket_queue"
    )
    public ResponseEntity<?> getMyQueuePosition(HttpSession session) {
        try {
            Integer employeeId = (Integer) session.getAttribute("EMPLOYEE_ID");
            String role = (String) session.getAttribute("ROLE");
            if (employeeId == null || role == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Unauthorized: please log in"));
            }
            Integer sessionTicketId = (Integer) session.getAttribute("TICKET_ID");
            Integer sessionTicketNumber = (Integer) session.getAttribute("TICKET_NUMBER");
            return ResponseEntity.ok(
                    queueService.getPatientQueuePosition(role, sessionTicketId, sessionTicketNumber));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to get queue position: " + e.getMessage()));
        }
    }

    @RequireAuth("Patient")
    @PostMapping("/return-to-line")
    @Operation(
            summary = "Return patient ticket to queue after leaving (TempLeftLine -> InLine, Patient only)",
            description = "Verifies session TICKET_ID and TICKET_NUMBER and transitions ticket state from TempLeftLine back to InLine"
    )
    public ResponseEntity<?> returnToQueue(HttpSession session) {
        try {
            Integer employeeId = (Integer) session.getAttribute("EMPLOYEE_ID");
            String role = (String) session.getAttribute("ROLE");
            if (employeeId == null || role == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Unauthorized: please log in"));
            }
            Integer sessionTicketId = (Integer) session.getAttribute("TICKET_ID");
            Integer sessionTicketNumber = (Integer) session.getAttribute("TICKET_NUMBER");
            return ResponseEntity.ok(
                    queueService.returnToQueue(role, sessionTicketId, sessionTicketNumber));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to return ticket to line: " + e.getMessage()));
        }
    }

    private Map<String, Object> toPatientSessionResponse(Employee patientEmployee, Ticket ticket) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", patientEmployee.getId());
        body.put("emergencyId", ticket.getEmergencyId());
        body.put("name", patientEmployee.getName());
        body.put("userName", patientEmployee.getUserName());
        body.put("role", patientEmployee.getRole());
        body.put("ticketId", ticket.getId());
        body.put("ticketNumber", ticket.getTicketNumber());
        body.put("state", ticket.getState());
        return body;
    }

    private String formatValidationErrors(BindingResult bindingResult) {
        return bindingResult.getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining("; "));
    }
}