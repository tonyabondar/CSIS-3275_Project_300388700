package care.queue.service;

import care.queue.db_models.EmergencyQueueLengthItem;
import care.queue.db_models.EmergencyRepository;
import care.queue.db_models.Employee;
import care.queue.db_models.EmployeeRepository;
import care.queue.db_models.Notification;
import care.queue.db_models.NotificationRepository;
import care.queue.db_models.Office;
import care.queue.db_models.OfficeRepository;
import care.queue.db_models.Ticket;
import care.queue.db_models.TicketQueueItem;
import care.queue.db_models.TicketRepository;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class QueueService {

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
    private final OfficeRepository officeRepository;
    private final EmployeeRepository employeeRepository;

    public QueueService(
            TicketRepository ticketRepository,
            EmergencyRepository emergencyRepository,
            NotificationRepository notificationRepository,
            OfficeRepository officeRepository,
            EmployeeRepository employeeRepository) {
        this.ticketRepository = ticketRepository;
        this.emergencyRepository = emergencyRepository;
        this.notificationRepository = notificationRepository;
        this.officeRepository = officeRepository;
        this.employeeRepository = employeeRepository;
    }

    public record PatientSessionData(Employee employee, Ticket ticket) {
    }

    public List<Ticket> findAllTickets() {
        return ticketRepository.findAll();
    }

    public Ticket findById(int id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Ticket with id=" + id + " not found"));
    }

    public Optional<Ticket> findByTicketNumber(int ticketNumber) {
        return ticketRepository.findByTicketNumber(ticketNumber);
    }

    public List<Ticket> findByDate(LocalDate date) {
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = date.plusDays(1).atStartOfDay();
        return ticketRepository.findByRegisterTimeGreaterThanEqualAndRegisterTimeLessThanOrderByRegisterTimeAsc(
                start, end);
    }

    public List<Ticket> findByDateAndEmergency(LocalDate date, int emergencyId) {
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = date.plusDays(1).atStartOfDay();
        return ticketRepository
                .findByEmergencyIdAndRegisterTimeGreaterThanEqualAndRegisterTimeLessThanOrderByRegisterTimeAsc(
                        emergencyId, start, end);
    }

    public List<TicketQueueItem> findQueueByDateAndEmergency(LocalDate date, int emergencyId) {
        return ticketRepository.findQueueByDateAndEmergencyId(date, emergencyId);
    }

    public List<TicketQueueItem> findDashboardQueue(LocalDate date, int emergencyId) {
        return ticketRepository.findDashboardQueueByDateAndEmergencyId(date, emergencyId);
    }

    public int countCurrentQueueLengthByEmergencyId(int emergencyId) {
        ensureEmergencyExists(emergencyId);
        return ticketRepository.countCurrentQueueLengthByEmergencyId(emergencyId);
    }

    public List<EmergencyQueueLengthItem> findAllEmergenciesWithCurrentQueueLength() {
        return ticketRepository.findAllEmergenciesWithCurrentQueueLength();
    }

    public List<EmergencyQueueLengthItem> findEmergenciesByCityWithCurrentQueueLength(String city) {
        if (city == null || city.isBlank()) {
            throw new IllegalArgumentException("city: Parameter 'city' is required");
        }
        return ticketRepository.findEmergenciesByCityWithCurrentQueueLength(city.trim());
    }

    public double calculateAveragePatientDoctorTimeMinutes(
            int emergencyId,
            LocalDate startDate,
            LocalDate endDate) {
        validateDateRange(startDate, endDate);
        return calculateAveragePatientDoctorTimeMinutes(
                emergencyId,
                startDate.atStartOfDay(),
                endDate.atTime(LocalTime.MAX)
        );
    }

    public double calculateAveragePatientDoctorTimeMinutes(
            int emergencyId,
            LocalDateTime start,
            LocalDateTime end) {
        ensureEmergencyExists(emergencyId);
        validatePeriod(start, end);

        List<Ticket> completedTickets = ticketRepository
                .findByEmergencyIdAndInvitaionToOfficeTimeIsNotNullAndFinishTimeIsNotNullAndRegisterTimeBetween(
                        emergencyId, start, end);

        double avgSeconds = completedTickets.stream()
                .filter(t -> !t.getFinishTime().isBefore(t.getInvitaionToOfficeTime()))
                .mapToLong(t -> Duration.between(t.getInvitaionToOfficeTime(), t.getFinishTime()).toSeconds())
                .average()
                .orElse(0.0);

        return roundTwoDecimals(avgSeconds / 60.0);
    }

    public double calculateMaxPatientDoctorTimeMinutes(
            int emergencyId,
            LocalDate startDate,
            LocalDate endDate) {
        validateDateRange(startDate, endDate);
        return calculateMaxPatientDoctorTimeMinutes(
                emergencyId,
                startDate.atStartOfDay(),
                endDate.atTime(LocalTime.MAX)
        );
    }

    public double calculateMaxPatientDoctorTimeMinutes(
            int emergencyId,
            LocalDateTime start,
            LocalDateTime end) {
        ensureEmergencyExists(emergencyId);
        validatePeriod(start, end);

        List<Ticket> completedTickets = ticketRepository
                .findByEmergencyIdAndInvitaionToOfficeTimeIsNotNullAndFinishTimeIsNotNullAndRegisterTimeBetween(
                        emergencyId, start, end);

        long maxSeconds = completedTickets.stream()
                .filter(t -> !t.getFinishTime().isBefore(t.getInvitaionToOfficeTime()))
                .mapToLong(t -> Duration.between(t.getInvitaionToOfficeTime(), t.getFinishTime()).toSeconds())
                .max()
                .orElse(0L);

        return roundTwoDecimals(maxSeconds / 60.0);
    }

    @Transactional
    public Ticket createTicket(Ticket ticket) {
        ensureEmergencyExists(ticket.getEmergencyId());

        String state = normalizeAndValidateState(ticket.getState(), "InLine");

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
        entity.setOfficeNumber(null);
        entity.setRegisterTime(LocalDateTime.now());
        entity.setInvitaionToOfficeTime(null);
        entity.setAppointStartTime(null);
        entity.setFinishTime(null);

        Ticket saved = ticketRepository.saveWithInitQueyeLen(entity);

        if (saved.getLevelCTAS() < 5) {
            createUrgentQueueNotification(saved.getEmergencyId(), saved.getLevelCTAS());
        }

        return saved;
    }

    @Transactional
    public Ticket updateTicket(int id, Ticket ticket) {
        Ticket existing = findById(id);
        ensureEmergencyExists(ticket.getEmergencyId());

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
        if (ticket.getInvitaionToOfficeTime() != null) {
            existing.setInvitaionToOfficeTime(ticket.getInvitaionToOfficeTime());
        } else if ("Invited".equals(state) && existing.getInvitaionToOfficeTime() == null) {
            existing.setInvitaionToOfficeTime(LocalDateTime.now());
        }
        if (ticket.getAppointStartTime() != null) {
            existing.setAppointStartTime(ticket.getAppointStartTime());
        } else if ("InTheDoctorOffice".equals(state) && existing.getAppointStartTime() == null) {
            existing.setAppointStartTime(LocalDateTime.now());
        }
        if (ticket.getFinishTime() != null) {
            existing.setFinishTime(ticket.getFinishTime());
        } else if ("Finished".equals(state) && existing.getFinishTime() == null) {
            existing.setFinishTime(LocalDateTime.now());
        }

        Ticket updated = ticketRepository.save(existing);

        if (updated.getLevelCTAS() < previousLevelCTAS) {
            createUrgentQueueNotification(updated.getEmergencyId(), updated.getLevelCTAS());
        }

        return updated;
    }

    @Transactional
    public void deleteTicket(int id) {
        Ticket existing = findById(id);
        ticketRepository.delete(existing);
    }

    @Transactional
    public Ticket inviteFirstInLinePatient(int doctorId) {
        Office office = findOfficeByDoctorId(doctorId);
        Ticket ticket = ticketRepository
                .findFirstByEmergencyIdAndStateOrderByLevelCTASAscRegisterTimeAscIdAsc(
                        office.getEmergencyId(), "InLine")
                .orElseThrow(() -> new NoSuchElementException(
                        "No waiting patient with state 'InLine' found in emergency department id="
                                + office.getEmergencyId()));

        ticket.setState("Invited");
        ticket.setOfficeNumber(office.getNumber());
        ticket.setInvitaionToOfficeTime(LocalDateTime.now());
        return ticketRepository.save(ticket);
    }

    @Transactional
    public Ticket startAppointment(int doctorId) {
        Office office = findOfficeByDoctorId(doctorId);
        Ticket ticket = ticketRepository
                .findFirstByEmergencyIdAndOfficeNumberAndStateOrderByIdAsc(
                        office.getEmergencyId(), office.getNumber(), "Invited")
                .orElseThrow(() -> new NoSuchElementException(
                        "No patient with state 'Invited' found for office #" + office.getNumber()));

        ticket.setState("InTheDoctorOffice");
        ticket.setAppointStartTime(LocalDateTime.now());
        return ticketRepository.save(ticket);
    }

    @Transactional
    public Ticket finishAppointment(int doctorId) {
        Office office = findOfficeByDoctorId(doctorId);
        Ticket ticket = ticketRepository
                .findFirstByEmergencyIdAndOfficeNumberAndStateOrderByIdAsc(
                        office.getEmergencyId(), office.getNumber(), "InTheDoctorOffice")
                .orElseThrow(() -> new NoSuchElementException(
                        "No active patient with state 'InTheDoctorOffice' found for office #" + office.getNumber()));

        ticket.setState("Finished");
        ticket.setFinishTime(LocalDateTime.now());
        return ticketRepository.save(ticket);
    }

    @Transactional
    public Ticket markTempLeftLine(
            int actorEmployeeId,
            String actorRole,
            Integer sessionTicketId,
            Integer sessionTicketNumber) {
        if ("Patient".equalsIgnoreCase(actorRole)) {
            Ticket ticket = verifyAndLoadPatientSessionTicket(sessionTicketId, sessionTicketNumber);
            if (!"InLine".equals(ticket.getState())) {
                throw new IllegalStateException(
                        "Patient ticket must be in 'InLine' state to transition to 'TempLeftLine'");
            }
            ticket.setState("TempLeftLine");
            return ticketRepository.save(ticket);
        }

        if ("Doctor".equalsIgnoreCase(actorRole)) {
            Office office = findOfficeByDoctorId(actorEmployeeId);
            Ticket ticket = ticketRepository
                    .findFirstByEmergencyIdAndOfficeNumberAndStateOrderByIdAsc(
                            office.getEmergencyId(), office.getNumber(), "Invited")
                    .orElseThrow(() -> new NoSuchElementException(
                            "No patient with state 'Invited' found for office #" + office.getNumber()));
            ticket.setState("TempLeftLine");
            ticket.setFinishTime(LocalDateTime.now());
            return ticketRepository.save(ticket);
        }

        throw new SecurityException("Forbidden: insufficient role permissions");
    }

    @Transactional
    public Ticket cancelTicket(
            int actorEmployeeId,
            String actorRole,
            Integer sessionTicketId,
            Integer sessionTicketNumber) {
        if ("Patient".equalsIgnoreCase(actorRole)) {
            Ticket ticket = verifyAndLoadPatientSessionTicket(sessionTicketId, sessionTicketNumber);
            if ("Finished".equals(ticket.getState())
                    || "Canceled".equals(ticket.getState())
                    || "InTheDoctorOffice".equals(ticket.getState())) {
                throw new IllegalStateException(
                        "Ticket in state '" + ticket.getState() + "' cannot be canceled by patient");
            }
            ticket.setState("Canceled");
            return ticketRepository.save(ticket);
        }

        if ("Doctor".equalsIgnoreCase(actorRole)) {
            Office office = findOfficeByDoctorId(actorEmployeeId);
            Ticket ticket = ticketRepository
                    .findFirstByEmergencyIdAndOfficeNumberAndStateOrderByIdAsc(
                            office.getEmergencyId(), office.getNumber(), "Invited")
                    .or(() -> ticketRepository.findFirstByEmergencyIdAndOfficeNumberAndStateOrderByIdAsc(
                            office.getEmergencyId(), office.getNumber(), "InTheDoctorOffice"))
                    .orElseThrow(() -> new NoSuchElementException(
                            "No invited or in-office patient found for office #" + office.getNumber()));
            ticket.setState("Canceled");
            ticket.setFinishTime(LocalDateTime.now());
            return ticketRepository.save(ticket);
        }

        throw new SecurityException("Forbidden: insufficient role permissions");
    }

    public PatientSessionData registerPatientForQueueView(int ticketNumber) {
        if (ticketNumber <= 0) {
            throw new IllegalArgumentException("ticketNumber: Field 'ticketNumber' must be greater than 0");
        }
        Ticket ticket = ticketRepository.findByTicketNumber(ticketNumber)
                .orElseThrow(() -> new NoSuchElementException(
                        "Ticket with ticketNumber=" + ticketNumber + " not found"));
        Employee patientEmployee = employeeRepository.findFirstByRoleIgnoreCaseOrderByIdAsc("Patient")
                .orElseThrow(() -> new IllegalStateException(
                        "User with role 'Patient' is not configured in employees"));
        return new PatientSessionData(patientEmployee, ticket);
    }

    public Map<String, Object> getPatientQueuePosition(
            String actorRole,
            Integer sessionTicketId,
            Integer sessionTicketNumber) {
        if (!"Patient".equalsIgnoreCase(actorRole)) {
            throw new SecurityException("Forbidden: insufficient role permissions");
        }
        Ticket ticket = verifyAndLoadPatientSessionTicket(sessionTicketId, sessionTicketNumber);
        LocalDate registerDate = ticket.getRegisterTime() != null
                ? ticket.getRegisterTime().toLocalDate()
                : LocalDate.now();
        List<TicketQueueItem> queue = ticketRepository.findQueueByDateAndEmergencyId(
                registerDate, ticket.getEmergencyId());
        Integer queueNumber = queue.stream()
                .filter(item -> item.getId() == ticket.getId())
                .map(TicketQueueItem::getQueueNumber)
                .findFirst()
                .orElse(null);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ticketId", ticket.getId());
        result.put("ticketNumber", ticket.getTicketNumber());
        result.put("emergencyId", ticket.getEmergencyId());
        result.put("state", ticket.getState());
        result.put("officeNumber", ticket.getOfficeNumber());
        result.put("queueNumber", queueNumber);
        return result;
    }

    @Transactional
    public Ticket returnToQueue(
            String actorRole,
            Integer sessionTicketId,
            Integer sessionTicketNumber) {
        if (!"Patient".equalsIgnoreCase(actorRole)) {
            throw new SecurityException("Forbidden: insufficient role permissions");
        }
        Ticket ticket = verifyAndLoadPatientSessionTicket(sessionTicketId, sessionTicketNumber);
        if (!"TempLeftLine".equals(ticket.getState())) {
            throw new IllegalStateException(
                    "Patient ticket must be in 'TempLeftLine' state to return to 'InLine'");
        }
        ticket.setState("InLine");
        ticket.setOfficeNumber(null);
        ticket.setFinishTime(null);
        return ticketRepository.save(ticket);
    }

    private Office findOfficeByDoctorId(int doctorId) {
        return officeRepository.findFirstByDoctorIdOrderByIdAsc(doctorId)
                .orElseThrow(() -> new NoSuchElementException(
                        "No office assigned to doctor with id=" + doctorId));
    }

    private Ticket verifyAndLoadPatientSessionTicket(Integer sessionTicketId, Integer sessionTicketNumber) {
        if (sessionTicketId == null || sessionTicketNumber == null) {
            throw new SecurityException("Patient session must include both ticketId and ticketNumber");
        }
        Ticket ticket = findById(sessionTicketId);
        if (ticket.getTicketNumber() != sessionTicketNumber) {
            throw new SecurityException("Session ticketNumber does not match ticket id=" + sessionTicketId);
        }
        return ticket;
    }

    private void ensureEmergencyExists(int emergencyId) {
        if (!emergencyRepository.existsById(emergencyId)) {
            throw new NoSuchElementException("Emergency department with id=" + emergencyId + " not found");
        }
    }

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("startDate and endDate are required");
        }
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("endDate must not be earlier than startDate");
        }
    }

    private void validatePeriod(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) {
            throw new IllegalArgumentException("start and end timestamps are required");
        }
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("end must not be earlier than start");
        }
    }

    private double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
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
}