package care.queue.controller;

import care.queue.auth.RequireAuth;
import care.queue.db_models.Emergency;
import care.queue.db_models.EmergencyRepository;
import care.queue.db_models.Notification;
import care.queue.db_models.NotificationRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
@Tag(name = "Notifications", description = "REST API for queue notifications by department, CTAS level, and ticketId")
public class NotificationController {

    private final NotificationRepository notificationRepository;
    private final EmergencyRepository emergencyRepository;

    public NotificationController(
            NotificationRepository notificationRepository,
            EmergencyRepository emergencyRepository) {
        this.notificationRepository = notificationRepository;
        this.emergencyRepository = emergencyRepository;
    }

    @GetMapping
    @Operation(
            summary = "Get all notifications with department ID and name",
            description = "Returns all notifications sorted by emergencyId and creation timestamp, including emergencyName"
    )
    public ResponseEntity<?> getAll() {
        try {
            List<Notification> notifications = notificationRepository.findAllByOrderByEmergencyIdAscCreateTimeAsc();
            Map<Integer, String> emergencyNames = emergencyRepository.findAll().stream()
                    .collect(Collectors.toMap(Emergency::getId, Emergency::getName));

            List<Map<String, Object>> result = notifications.stream()
                    .map(notification -> toNotificationWithEmergencyName(notification, emergencyNames))
                    .toList();

            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to load notifications: " + e.getMessage()));
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get notification by ID")
    public ResponseEntity<?> getById(@PathVariable int id) {
        try {
            Optional<Notification> notification = notificationRepository.findById(id);
            if (notification.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Notification with id=" + id + " not found"));
            }
            return ResponseEntity.ok(notification.get());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to get notification: " + e.getMessage()));
        }
    }

    @GetMapping("/emergency/{emergencyId}")
    @Operation(
            summary = "Get all notifications by Emergency ID",
            description = "Returns all notifications for the given Emergency department sorted by createTime"
    )
    public ResponseEntity<?> getByEmergencyId(
            @Parameter(description = "Emergency department ID", example = "1")
            @PathVariable int emergencyId) {
        try {
            List<Notification> notifications = notificationRepository.findByEmergencyIdOrderByCreateTimeAsc(emergencyId);
            return ResponseEntity.ok(notifications);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to load notifications by emergencyId: " + e.getMessage()));
        }
    }

    @GetMapping("/emergency/{emergencyId}/after/{id}")
    @Operation(
            summary = "Get notifications by Emergency ID and id greater than given value",
            description = "Returns new notifications for the specified department where id > {id}"
    )
    public ResponseEntity<?> getByEmergencyIdAfterId(
            @Parameter(description = "Emergency department ID", example = "1")
            @PathVariable int emergencyId,
            @Parameter(description = "Last received notification ID", example = "1")
            @PathVariable int id) {
        try {
            List<Notification> notifications =
                    notificationRepository.findByEmergencyIdAndIdGreaterThanOrderByIdAsc(emergencyId, id);
            return ResponseEntity.ok(notifications);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to load notifications after id: " + e.getMessage()));
        }
    }

    @GetMapping("/last-id")
    @Operation(summary = "Get last notification ID", description = "Returns the highest notification ID or 0 if empty")
    public ResponseEntity<?> getLastId() {
        try {
            int lastId = notificationRepository.findTopByOrderByIdDesc()
                    .map(Notification::getId)
                    .orElse(0);
            return ResponseEntity.ok(Map.of("lastId", lastId));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to get last notification id: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration", "Doctor", "Nurse"})
    @PostMapping
    @Operation(summary = "Create a new notification")
    public ResponseEntity<?> create(
            @Valid @RequestBody Notification notification,
            BindingResult bindingResult) {
        try {
            if (bindingResult.hasErrors()) {
                return ResponseEntity.badRequest().body(Map.of("error", formatValidationErrors(bindingResult)));
            }
            if (!emergencyRepository.existsById(notification.getEmergencyId())) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Emergency department with id="
                                + notification.getEmergencyId() + " not found"));
            }
            if (notification.getTicketId() != null && notification.getTicketId() <= 0) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "ticketId: Field 'ticketId' must be greater than 0 or null"));
            }

            Notification entity = new Notification();
            entity.setEmergencyId(notification.getEmergencyId());
            entity.setCreateTime(notification.getCreateTime() != null ? notification.getCreateTime() : LocalDateTime.now());
            entity.setMessage(notification.getMessage().trim());
            entity.setLevelCTAS(notification.getLevelCTAS());
            entity.setTicketId(notification.getTicketId());

            Notification saved = notificationRepository.save(entity);
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to create notification: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration", "Doctor", "Nurse"})
    @PutMapping("/{id}")
    @Operation(summary = "Update a notification by ID")
    public ResponseEntity<?> update(
            @PathVariable int id,
            @Valid @RequestBody Notification notification,
            BindingResult bindingResult) {
        try {
            if (bindingResult.hasErrors()) {
                return ResponseEntity.badRequest().body(Map.of("error", formatValidationErrors(bindingResult)));
            }
            Optional<Notification> existing = notificationRepository.findById(id);
            if (existing.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Notification with id=" + id + " not found"));
            }
            if (!emergencyRepository.existsById(notification.getEmergencyId())) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Emergency department with id="
                                + notification.getEmergencyId() + " not found"));
            }
            if (notification.getTicketId() != null && notification.getTicketId() <= 0) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "ticketId: Field 'ticketId' must be greater than 0 or null"));
            }

            Notification entity = existing.get();
            entity.setEmergencyId(notification.getEmergencyId());
            if (notification.getCreateTime() != null) {
                entity.setCreateTime(notification.getCreateTime());
            }
            entity.setMessage(notification.getMessage().trim());
            entity.setLevelCTAS(notification.getLevelCTAS());
            entity.setTicketId(notification.getTicketId());

            Notification updated = notificationRepository.save(entity);
            return ResponseEntity.ok(updated);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to update notification: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration", "Doctor", "Nurse"})
    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a notification by ID")
    public ResponseEntity<?> delete(@PathVariable int id) {
        try {
            Optional<Notification> existing = notificationRepository.findById(id);
            if (existing.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Notification with id=" + id + " not found"));
            }
            notificationRepository.delete(existing.get());
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to delete notification: " + e.getMessage()));
        }
    }

    private Map<String, Object> toNotificationWithEmergencyName(
            Notification notification,
            Map<Integer, String> emergencyNames) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", notification.getId());
        item.put("emergencyId", notification.getEmergencyId());
        item.put("emergencyName", emergencyNames.getOrDefault(notification.getEmergencyId(), "Unknown"));
        item.put("createTime", notification.getCreateTime());
        item.put("message", notification.getMessage());
        item.put("levelCTAS", notification.getLevelCTAS());
        item.put("ticketId", notification.getTicketId());
        return item;
    }

    private String formatValidationErrors(BindingResult bindingResult) {
        return bindingResult.getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining("; "));
    }
}