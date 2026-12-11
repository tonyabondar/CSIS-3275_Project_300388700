package care.queue.controller;

import care.queue.auth.RequireAuth;
import care.queue.db_models.Emergency;
import care.queue.db_models.EmergencyRepository;
import care.queue.db_models.Employee;
import care.queue.db_models.EmployeeRepository;
import care.queue.db_models.Office;
import care.queue.db_models.OfficeRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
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
@RequestMapping("/api/offices")
@Tag(name = "Offices", description = "REST API for offices with Emergency department info and admin-only editing")
public class OfficeController {

    private final OfficeRepository officeRepository;
    private final EmergencyRepository emergencyRepository;
    private final EmployeeRepository employeeRepository;

    public OfficeController(
            OfficeRepository officeRepository,
            EmergencyRepository emergencyRepository,
            EmployeeRepository employeeRepository) {
        this.officeRepository = officeRepository;
        this.emergencyRepository = emergencyRepository;
        this.employeeRepository = employeeRepository;
    }

    @GetMapping
    @Operation(
            summary = "Get all offices with department ID and name",
            description = "Returns all offices sorted by emergencyId and number, including emergencyId and emergencyName"
    )
    public ResponseEntity<?> getAll() {
        try {
            List<Office> offices = officeRepository.findAllByOrderByEmergencyIdAscNumberAsc();
            Map<Integer, String> emergencyNames = emergencyRepository.findAll().stream()
                    .collect(Collectors.toMap(Emergency::getId, Emergency::getName));

            List<Map<String, Object>> result = offices.stream()
                    .map(office -> toOfficeWithEmergencyName(office, emergencyNames))
                    .toList();

            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to load offices: " + e.getMessage()));
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get office by ID")
    public ResponseEntity<?> getById(@PathVariable int id) {
        try {
            Optional<Office> office = officeRepository.findById(id);
            if (office.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Office with id=" + id + " not found"));
            }
            return ResponseEntity.ok(office.get());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to get office: " + e.getMessage()));
        }
    }

    @GetMapping("/emergency/{emergencyId}")
    @Operation(
            summary = "Get all offices by Emergency ID",
            description = "Returns all offices for a specific Emergency department sorted by office number ascending"
    )
    public ResponseEntity<?> getByEmergencyId(
            @Parameter(description = "Emergency department ID", example = "1")
            @PathVariable int emergencyId) {
        try {
            List<Office> offices = officeRepository.findByEmergencyIdOrderByNumberAsc(emergencyId);
            return ResponseEntity.ok(offices);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to load offices by emergencyId: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration"})
    @PostMapping
    @Operation(summary = "Create a new office (administrators only)")
    public ResponseEntity<?> create(
            @Valid @RequestBody Office office,
            BindingResult bindingResult) {
        try {
            if (bindingResult.hasErrors()) {
                return ResponseEntity.badRequest().body(Map.of("error", formatValidationErrors(bindingResult)));
            }
            if (!emergencyRepository.existsById(office.getEmergencyId())) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Emergency department with id=" + office.getEmergencyId() + " not found"));
            }
            if (office.getDoctorId() != null) {
                if (office.getDoctorId() <= 0) {
                    return ResponseEntity.badRequest()
                            .body(Map.of("error", "doctorId: Field 'doctorId' must be greater than 0 or null"));
                }
                if (!employeeRepository.existsById(office.getDoctorId())) {
                    return ResponseEntity.status(HttpStatus.NOT_FOUND)
                            .body(Map.of("error", "Doctor (Employee) with id=" + office.getDoctorId() + " not found"));
                }
            }
            if (officeRepository.existsByEmergencyIdAndNumber(office.getEmergencyId(), office.getNumber())) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("error", "Office #" + office.getNumber()
                                + " already exists in emergency department id=" + office.getEmergencyId()));
            }

            Office entity = new Office();
            copyFields(entity, office);
            Office saved = officeRepository.save(entity);
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to create office: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration"})
    @PutMapping("/{id}")
    @Operation(summary = "Update an office by ID (administrators only)")
    public ResponseEntity<?> update(
            @PathVariable int id,
            @Valid @RequestBody Office office,
            BindingResult bindingResult) {
        try {
            if (bindingResult.hasErrors()) {
                return ResponseEntity.badRequest().body(Map.of("error", formatValidationErrors(bindingResult)));
            }
            Optional<Office> existing = officeRepository.findById(id);
            if (existing.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Office with id=" + id + " not found"));
            }
            if (!emergencyRepository.existsById(office.getEmergencyId())) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Emergency department with id=" + office.getEmergencyId() + " not found"));
            }
            if (office.getDoctorId() != null) {
                if (office.getDoctorId() <= 0) {
                    return ResponseEntity.badRequest()
                            .body(Map.of("error", "doctorId: Field 'doctorId' must be greater than 0 or null"));
                }
                if (!employeeRepository.existsById(office.getDoctorId())) {
                    return ResponseEntity.status(HttpStatus.NOT_FOUND)
                            .body(Map.of("error", "Doctor (Employee) with id=" + office.getDoctorId() + " not found"));
                }
            }
            if (officeRepository.existsByEmergencyIdAndNumberAndIdNot(
                    office.getEmergencyId(), office.getNumber(), id)) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("error", "Office #" + office.getNumber()
                                + " already exists in emergency department id=" + office.getEmergencyId()));
            }

            Office entity = existing.get();
            copyFields(entity, office);
            Office updated = officeRepository.save(entity);
            return ResponseEntity.ok(updated);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to update office: " + e.getMessage()));
        }
    }

    @RequireAuth({"SysAdmin", "Administration"})
    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an office by ID (administrators only)")
    public ResponseEntity<?> delete(@PathVariable int id) {
        try {
            Optional<Office> existing = officeRepository.findById(id);
            if (existing.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Office with id=" + id + " not found"));
            }
            officeRepository.delete(existing.get());
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to delete office: " + e.getMessage()));
        }
    }

    @RequireAuth("Doctor")
    @PostMapping("/start-reception/{number}")
    @Operation(
            summary = "Start doctor reception in an office by number (Doctor only)",
            description = "Finds the office by the logged-in doctor's emergencyId and office number, then sets doctorId to the current doctor's ID"
    )
    public ResponseEntity<?> startReception(
            @Parameter(description = "Office room number", example = "101")
            @PathVariable int number,
            HttpSession session) {
        try {
            if (number <= 0) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "number: Field 'number' must be greater than 0"));
            }
            Integer employeeId = (Integer) session.getAttribute("EMPLOYEE_ID");
            if (employeeId == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Unauthorized: please log in"));
            }
            Optional<Employee> doctorOpt = employeeRepository.findById(employeeId);
            if (doctorOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Session user no longer exists"));
            }
            Employee doctor = doctorOpt.get();
            if (!"Doctor".equalsIgnoreCase(doctor.getRole())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "Forbidden: insufficient role permissions"));
            }

            Optional<Office> officeOpt = officeRepository.findByEmergencyIdAndNumber(doctor.getEmergencyId(), number);
            if (officeOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Office #" + number
                                + " not found in emergency department id=" + doctor.getEmergencyId()));
            }

            Office office = officeOpt.get();
            if (office.getDoctorId() != null && !office.getDoctorId().equals(doctor.getId())) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("error", "Office #" + number
                                + " is already occupied by doctorId=" + office.getDoctorId()));
            }

            Optional<Office> otherActiveOffice = officeRepository.findFirstByDoctorIdOrderByIdAsc(doctor.getId());
            if (otherActiveOffice.isPresent() && otherActiveOffice.get().getId() != office.getId()) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("error", "Doctor is already assigned to office #"
                                + otherActiveOffice.get().getNumber() + ". Please finish reception there first."));
            }

            office.setDoctorId(doctor.getId());
            Office saved = officeRepository.save(office);
            return ResponseEntity.ok(saved);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to start reception in office: " + e.getMessage()));
        }
    }

    @RequireAuth("Doctor")
    @PostMapping("/finish-reception/{number}")
    @Operation(
            summary = "Finish doctor reception in an office by number (Doctor only)",
            description = "Finds the office by the logged-in doctor's emergencyId and office number, verifies it is assigned to the current doctor, and sets doctorId to null"
    )
    public ResponseEntity<?> finishReception(
            @Parameter(description = "Office room number", example = "101")
            @PathVariable int number,
            HttpSession session) {
        try {
            if (number <= 0) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "number: Field 'number' must be greater than 0"));
            }
            Integer employeeId = (Integer) session.getAttribute("EMPLOYEE_ID");
            if (employeeId == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Unauthorized: please log in"));
            }
            Optional<Employee> doctorOpt = employeeRepository.findById(employeeId);
            if (doctorOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Session user no longer exists"));
            }
            Employee doctor = doctorOpt.get();
            if (!"Doctor".equalsIgnoreCase(doctor.getRole())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "Forbidden: insufficient role permissions"));
            }

            Optional<Office> officeOpt = officeRepository.findByEmergencyIdAndNumber(doctor.getEmergencyId(), number);
            if (officeOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Office #" + number
                                + " not found in emergency department id=" + doctor.getEmergencyId()));
            }

            Office office = officeOpt.get();
            if (office.getDoctorId() == null) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("error", "Office #" + number + " has no active doctor assigned"));
            }
            if (!office.getDoctorId().equals(doctor.getId())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "Forbidden: office #" + number
                                + " is occupied by another doctor"));
            }

            office.setDoctorId(null);
            Office saved = officeRepository.save(office);
            return ResponseEntity.ok(saved);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to finish reception in office: " + e.getMessage()));
        }
    }

    private Map<String, Object> toOfficeWithEmergencyName(Office office, Map<Integer, String> emergencyNames) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", office.getId());
        item.put("emergencyId", office.getEmergencyId());
        item.put("emergencyName", emergencyNames.getOrDefault(office.getEmergencyId(), "Unknown"));
        item.put("number", office.getNumber());
        item.put("doctorId", office.getDoctorId());
        return item;
    }

    private String formatValidationErrors(BindingResult bindingResult) {
        return bindingResult.getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining("; "));
    }

    private void copyFields(Office target, Office source) {
        target.setEmergencyId(source.getEmergencyId());
        target.setNumber(source.getNumber());
        target.setDoctorId(source.getDoctorId());
    }
}