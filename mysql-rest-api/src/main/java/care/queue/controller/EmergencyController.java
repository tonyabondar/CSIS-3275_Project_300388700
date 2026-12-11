package care.queue.controller;

import care.queue.auth.RequireAuth;
import care.queue.db_models.Emergency;
import care.queue.db_models.EmergencyRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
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
@RequestMapping("/api/emergencies")
@Tag(name = "Emergencies", description = "REST API for emergency services and Google Maps coordinates")
public class EmergencyController {

    private final EmergencyRepository emergencyRepository;

    public EmergencyController(EmergencyRepository emergencyRepository) {
        this.emergencyRepository = emergencyRepository;
    }

    @GetMapping
    @Operation(summary = "Get all emergencies", description = "Returns all emergency records sorted alphabetically by name")
    public ResponseEntity<?> getAll() {
        try {
            List<Emergency> emergencies = emergencyRepository.findAllByOrderByNameAsc();
            return ResponseEntity.ok(emergencies);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to load emergencies: " + e.getMessage()));
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get emergency by ID")
    public ResponseEntity<?> getById(@PathVariable int id) {
        try {
            Optional<Emergency> emergency = emergencyRepository.findById(id);
            if (emergency.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Emergency with id=" + id + " not found"));
            }
            return ResponseEntity.ok(emergency.get());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to get emergency: " + e.getMessage()));
        }
    }

    @GetMapping("/city/{city}")
    @Operation(summary = "Get emergencies by city", description = "Returns all emergency records for the given city sorted by name")
    public ResponseEntity<?> getByCity(
            @Parameter(description = "City name", example = "Toronto")
            @PathVariable String city) {
        try {
            List<Emergency> emergencies = emergencyRepository.findByCityIgnoreCaseOrderByNameAsc(city.trim());
            return ResponseEntity.ok(emergencies);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to filter emergencies by city: " + e.getMessage()));
        }
    }

    @GetMapping("/search")
    @Operation(summary = "Search emergencies by name", description = "Returns all records where name contains the given substring")
    public ResponseEntity<?> searchByName(
            @Parameter(description = "Substring to match in name", example = "Hospital")
            @RequestParam(name = "name") String name) {
        try {
            List<Emergency> emergencies = emergencyRepository.findByNameContainingIgnoreCaseOrderByNameAsc(name.trim());
            return ResponseEntity.ok(emergencies);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to search emergencies: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration"})
    @PostMapping
    @Operation(summary = "Create a new emergency record")
    public ResponseEntity<?> create(
            @Valid @RequestBody Emergency emergency,
            BindingResult bindingResult) {
        try {
            if (bindingResult.hasErrors()) {
                return ResponseEntity.badRequest().body(Map.of("error", formatValidationErrors(bindingResult)));
            }
            Emergency entity = new Emergency();
            copyFields(entity, emergency);
            Emergency saved = emergencyRepository.save(entity);
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to create emergency: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration"})
    @PutMapping("/{id}")
    @Operation(summary = "Update an emergency record by ID")
    public ResponseEntity<?> update(
            @PathVariable int id,
            @Valid @RequestBody Emergency emergency,
            BindingResult bindingResult) {
        try {
            if (bindingResult.hasErrors()) {
                return ResponseEntity.badRequest().body(Map.of("error", formatValidationErrors(bindingResult)));
            }
            Optional<Emergency> existing = emergencyRepository.findById(id);
            if (existing.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Emergency with id=" + id + " not found"));
            }
            Emergency entity = existing.get();
            copyFields(entity, emergency);
            Emergency updated = emergencyRepository.save(entity);
            return ResponseEntity.ok(updated);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to update emergency: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration"})
    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an emergency record by ID")
    public ResponseEntity<?> delete(@PathVariable int id) {
        try {
            Optional<Emergency> existing = emergencyRepository.findById(id);
            if (existing.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Emergency with id=" + id + " not found"));
            }
            emergencyRepository.delete(existing.get());
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Cannot delete emergency id=" + id + " because it is referenced by other records"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to delete emergency: " + e.getMessage()));
        }
    }

    private String formatValidationErrors(BindingResult bindingResult) {
        return bindingResult.getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining("; "));
    }

    private void copyFields(Emergency target, Emergency source) {
        target.setName(source.getName().trim());
        target.setCity(source.getCity().trim());
        target.setAddress(source.getAddress().trim());
        target.setLatitude(source.getLatitude());
        target.setLongitude(source.getLongitude());
    }
}