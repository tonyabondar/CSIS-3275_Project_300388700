package care.queue.controller;

import care.queue.auth.RequireAuth;
import care.queue.db_models.EmergencyQueueLengthItem;
import care.queue.db_models.EmergencyRepository;
import care.queue.db_models.Notification;
import care.queue.db_models.NotificationRepository;
import care.queue.db_models.Ticket;
import care.queue.db_models.TicketQueueItem;
import care.queue.db_models.TicketRepository;
import care.queue.service.QueueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
@RequestMapping("/api/tickets")
@RequireAuth({"SysAdmin", "Administration", "Admin"})
@Tag(name = "Tickets (Admin)", description = "Admin-only REST API for full-field ticket CRUD and reports")
public class TicketController {

    private static final Set<String> ALLOWED_STATES = Set.of(
            "InLine",
            "TempLeftLine",
            "Invited",
            "InTheDoctorOffice",
            "Finished",
            "Canceled"
    );

    private static final String URGENT_QUEUE_MESSAGE =
            "Пришел пациент с более срочным диагнозом. Ваш порядковый номер в очереди увеличился";

    private final TicketRepository ticketRepository;
    private final EmergencyRepository emergencyRepository;
    private final NotificationRepository notificationRepository;
    private final QueueService queueService;

    public TicketController(
            TicketRepository ticketRepository,
            EmergencyRepository emergencyRepository,
            NotificationRepository notificationRepository,
            QueueService queueService) {
        this.ticketRepository = ticketRepository;
        this.emergencyRepository = emergencyRepository;
        this.notificationRepository = notificationRepository;
        this.queueService = queueService;
    }

    @GetMapping
    @Operation(summary = "Get all tickets (admin only)")
    public ResponseEntity<?> getAll() {
        try {
            return ResponseEntity.ok(ticketRepository.findAll());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to load tickets: " + e.getMessage()));
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get ticket by ID (admin only)")
    public ResponseEntity<?> getById(@PathVariable int id) {
        try {
            Ticket ticket = ticketRepository.findById(id)
                    .orElseThrow(() -> new NoSuchElementException("Ticket with id=" + id + " not found"));
            return ResponseEntity.ok(ticket);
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
            summary = "Find ticket by unique ticketNumber (admin only)",
            description = "Returns the matching ticket or JSON null if not found"
    )
    public ResponseEntity<?> getByTicketNumber(
            @Parameter(description = "Unique random ticket number", example = "482915")
            @PathVariable int ticketNumber) {
        try {
            Optional<Ticket> ticket = ticketRepository.findByTicketNumber(ticketNumber);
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
            summary = "Get all tickets for a specific date (reports, admin only)",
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
            summary = "Get all tickets for a specific date and department (reports, admin only)",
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

    @GetMapping("/queue")
    @Operation(
            summary = "Get active queue by date and department from DB view v_ticket_queue (admin only)",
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
            summary = "Get DashBoard queue list from DB view v_ticket_queue (admin only)",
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

    @GetMapping("/queue-length/{emergencyId}")
    @Operation(
            summary = "Get current queue length for a specific Emergency department (admin only)",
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

    @GetMapping("/emergencies-queue-lengths")
    @Operation(
            summary = "Get all Emergencies with current queue lengths (admin only)",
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

    @GetMapping("/emergencies-queue-lengths/city/{city}")
    @Operation(
            summary = "Get Emergencies filtered by city with current queue lengths (admin only)",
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
            summary = "Get average patient time with doctor (invitaionToOfficeTime -> finishTime, admin only)",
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
            summary = "Get maximum patient time with doctor (invitaionToOfficeTime -> finishTime, admin only)",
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

    @PostMapping
    @Operation(
            summary = "Create a new ticket with all fields (admin only)",
            description = "Allows setting registerTime, officeNumber, invitaionToOfficeTime, appointStartTime, finishTime, and state explicitly"
    )
    public ResponseEntity<?> create(
            @Valid @RequestBody Ticket ticket,
            BindingResult bindingResult) {
        try {
            if (bindingResult.hasErrors()) {
                return ResponseEntity.badRequest().body(Map.of("error", formatValidationErrors(bindingResult)));
            }
            if (!emergencyRepository.existsById(ticket.getEmergencyId())) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Emergency department with id=" + ticket.getEmergencyId() + " not found"));
            }

            String state = normalizeAndValidateState(ticket.getState(), "InLine");
            validateOfficeNumber(ticket.getOfficeNumber());

            Ticket entity = new Ticket();
            entity.setEmergencyId(ticket.getEmergencyId());
            entity.setHealthCard(ticket.getHealthCard().trim());
            entity.setName(ticket.getName().trim());
            entity.setBirthDate(ticket.getBirthDate());
            entity.setMedicalRecordNumber(ticket.getMedicalRecordNumber());
            entity.setTicketNumber(generateUniqueTicketNumber());
            entity.setLevelCTAS(ticket.getLevelCTAS());
            entity.setPhone(ticket.getPhone() != null ? ticket.getPhone().trim() : null);
            entity.setEmail(ticket.getEmail() != null ? ticket.getEmail().trim() : null);
            entity.setProblemDescription(ticket.getProblemDescription().trim());
            entity.setState(state);
            entity.setOfficeNumber(ticket.getOfficeNumber());
            entity.setRegisterTime(ticket.getRegisterTime() != null ? ticket.getRegisterTime() : LocalDateTime.now());
            entity.setInvitaionToOfficeTime(ticket.getInvitaionToOfficeTime());
            entity.setAppointStartTime(ticket.getAppointStartTime());
            entity.setFinishTime(ticket.getFinishTime());

            Ticket saved = ticketRepository.saveWithInitQueyeLen(entity);

            if (saved.getLevelCTAS() < 5) {
                createUrgentQueueNotification(saved.getEmergencyId(), saved.getLevelCTAS());
            }

            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to create ticket: " + e.getMessage()));
        }
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Update a ticket by ID with all fields (admin only)",
            description = "Updates all ticket fields explicitly and creates a queue notification if levelCTAS priority decreased"
    )
    public ResponseEntity<?> update(
            @PathVariable int id,
            @Valid @RequestBody Ticket ticket,
            BindingResult bindingResult) {
        try {
            if (bindingResult.hasErrors()) {
                return ResponseEntity.badRequest().body(Map.of("error", formatValidationErrors(bindingResult)));
            }
            Ticket existing = ticketRepository.findById(id)
                    .orElseThrow(() -> new NoSuchElementException("Ticket with id=" + id + " not found"));
            if (!emergencyRepository.existsById(ticket.getEmergencyId())) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Emergency department with id=" + ticket.getEmergencyId() + " not found"));
            }

            String state = normalizeAndValidateState(ticket.getState(), existing.getState());
            validateOfficeNumber(ticket.getOfficeNumber());

            int previousLevelCTAS = existing.getLevelCTAS();

            existing.setEmergencyId(ticket.getEmergencyId());
            existing.setHealthCard(ticket.getHealthCard().trim());
            existing.setName(ticket.getName().trim());
            existing.setBirthDate(ticket.getBirthDate());
            existing.setMedicalRecordNumber(ticket.getMedicalRecordNumber());
            existing.setLevelCTAS(ticket.getLevelCTAS());
            existing.setPhone(ticket.getPhone() != null ? ticket.getPhone().trim() : null);
            existing.setEmail(ticket.getEmail() != null ? ticket.getEmail().trim() : null);
            existing.setProblemDescription(ticket.getProblemDescription().trim());
            existing.setState(state);
            existing.setOfficeNumber(ticket.getOfficeNumber());
            if (ticket.getRegisterTime() != null) {
                existing.setRegisterTime(ticket.getRegisterTime());
            }
            existing.setInvitaionToOfficeTime(ticket.getInvitaionToOfficeTime());
            existing.setAppointStartTime(ticket.getAppointStartTime());
            existing.setFinishTime(ticket.getFinishTime());

            Ticket updated = ticketRepository.save(existing);

            if (updated.getLevelCTAS() < previousLevelCTAS) {
                createUrgentQueueNotification(updated.getEmergencyId(), updated.getLevelCTAS());
            }

            return ResponseEntity.ok(updated);
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to update ticket: " + e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a ticket by ID (admin only)")
    public ResponseEntity<?> delete(@PathVariable int id) {
        try {
            Ticket existing = ticketRepository.findById(id)
                    .orElseThrow(() -> new NoSuchElementException("Ticket with id=" + id + " not found"));
            ticketRepository.delete(existing);
            return ResponseEntity.noContent().build();
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to delete ticket: " + e.getMessage()));
        }
    }

    private String normalizeAndValidateState(String rawState, String fallbackState) {
        String state = (rawState == null || rawState.isBlank()) ? fallbackState : rawState.trim();
        if (!ALLOWED_STATES.contains(state)) {
            throw new IllegalArgumentException(
                    "state: State must be one of: InLine, TempLeftLine, Invited, InTheDoctorOffice, Finished, Canceled");
        }
        return state;
    }

    private void validateOfficeNumber(Integer officeNumber) {
        if (officeNumber != null && officeNumber <= 0) {
            throw new IllegalArgumentException(
                    "officeNumber: Field 'officeNumber' must be greater than 0 or null");
        }
    }

    private int generateUniqueTicketNumber() {
        int candidate;
        do {
            candidate = ThreadLocalRandom.current().nextInt(100000, 1000000);
        } while (ticketRepository.existsByTicketNumber(candidate));
        return candidate;
    }

    private void createUrgentQueueNotification(int emergencyId, int levelCTAS) {
        Notification notification = new Notification();
        notification.setEmergencyId(emergencyId);
        notification.setCreateTime(LocalDateTime.now());
        notification.setMessage(URGENT_QUEUE_MESSAGE);
        notification.setLevelCTAS(levelCTAS);
        notification.setTicketId(null);
        notificationRepository.save(notification);
    }

    private String formatValidationErrors(BindingResult bindingResult) {
        return bindingResult.getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining("; "));
    }
}