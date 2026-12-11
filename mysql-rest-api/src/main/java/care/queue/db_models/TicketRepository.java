package care.queue.db_models;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface TicketRepository extends JpaRepository<Ticket, Integer> {

    Optional<Ticket> findById(int id);

    Optional<Ticket> findByTicketNumber(int ticketNumber);

    boolean existsByTicketNumber(int ticketNumber);

    List<Ticket> findByRegisterTimeGreaterThanEqualAndRegisterTimeLessThanOrderByRegisterTimeAsc(
            LocalDateTime start,
            LocalDateTime end);

    List<Ticket> findByEmergencyIdAndRegisterTimeGreaterThanEqualAndRegisterTimeLessThanOrderByRegisterTimeAsc(
            int emergencyId,
            LocalDateTime start,
            LocalDateTime end);

    List<Ticket> findByEmergencyIdAndInvitaionToOfficeTimeIsNotNullAndFinishTimeIsNotNullAndRegisterTimeBetween(
            int emergencyId,
            LocalDateTime start,
            LocalDateTime end);

    Optional<Ticket> findFirstByEmergencyIdAndStateOrderByLevelCTASAscRegisterTimeAscIdAsc(
            int emergencyId,
            String state);

    Optional<Ticket> findFirstByEmergencyIdAndOfficeNumberAndStateOrderByIdAsc(
            int emergencyId,
            Integer officeNumber,
            String state);

    @Query("""
            SELECT COUNT(t)
            FROM Ticket t
            WHERE t.emergencyId = :emergencyId
              AND t.state NOT IN ('InTheDoctorOffice', 'Finished', 'Canceled')
            """)
    int countCurrentQueueLengthByEmergencyId(@Param("emergencyId") int emergencyId);

    @Query("""
            SELECT
                e.id AS id,
                e.name AS name,
                e.city AS city,
                COUNT(t.id) AS queueLength
            FROM Emergency e
            LEFT JOIN Ticket t
                ON t.emergencyId = e.id
                AND t.state NOT IN ('InTheDoctorOffice', 'Finished', 'Canceled')
            GROUP BY e.id, e.name, e.city
            ORDER BY e.city ASC, COUNT(t.id) DESC, e.name ASC, e.id ASC
            """)
    List<EmergencyQueueLengthItem> findAllEmergenciesWithCurrentQueueLength();

    @Query("""
            SELECT
                e.id AS id,
                e.name AS name,
                e.city AS city,
                COUNT(t.id) AS queueLength
            FROM Emergency e
            LEFT JOIN Ticket t
                ON t.emergencyId = e.id
                AND t.state NOT IN ('InTheDoctorOffice', 'Finished', 'Canceled')
            WHERE LOWER(e.city) = LOWER(:city)
            GROUP BY e.id, e.name, e.city
            ORDER BY COUNT(t.id) DESC, e.name ASC, e.id ASC
            """)
    List<EmergencyQueueLengthItem> findEmergenciesByCityWithCurrentQueueLength(@Param("city") String city);

    @Query("""
            SELECT COUNT(t)
            FROM Ticket t
            WHERE t.emergencyId = :emergencyId
              AND t.registerTime >= :start
              AND t.registerTime < :end
              AND t.state NOT IN ('InTheDoctorOffice', 'Finished', 'Canceled')
            """)
    int countCurrentQueueLengthByEmergencyIdAndPeriod(
            @Param("emergencyId") int emergencyId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    @Transactional
    default Ticket saveWithInitQueyeLen(Ticket ticket) {
        LocalDateTime regTime = ticket.getRegisterTime() != null ? ticket.getRegisterTime() : LocalDateTime.now();
        ticket.setRegisterTime(regTime);
        LocalDate regDate = regTime.toLocalDate();
        int currentQueueLen = countCurrentQueueLengthByEmergencyIdAndPeriod(
                ticket.getEmergencyId(),
                regDate.atStartOfDay(),
                regDate.plusDays(1).atStartOfDay()
        );
        ticket.setInitQueyeLen(currentQueueLen);
        return save(ticket);
    }

    @Query(value = """
            SELECT
                id,
                emergency_id AS emergencyId,
                health_card AS healthCard,
                name,
                birth_date AS birthDate,
                medical_record_number AS medicalRecordNumber,
                ticket_number AS ticketNumber,
                level_ctas AS levelCTAS,
                phone,
                email,
                problem_description AS problemDescription,
                state,
                office_number AS officeNumber,
                register_time AS registerTime,
                invitaion_to_office_time AS invitaionToOfficeTime,
                appoint_start_time AS appointStartTime,
                finish_time AS finishTime,
                init_queye_len AS initQueyeLen,
                queue_number AS queueNumber
            FROM v_ticket_queue
            WHERE register_date = :date
              AND emergency_id = :emergencyId
            ORDER BY level_ctas ASC, register_time ASC, id ASC
            """, nativeQuery = true)
    List<TicketQueueItem> findQueueByDateAndEmergencyId(
            @Param("date") LocalDate date,
            @Param("emergencyId") int emergencyId);

    @Query(value = """
            SELECT
                id,
                emergency_id AS emergencyId,
                health_card AS healthCard,
                name,
                birth_date AS birthDate,
                medical_record_number AS medicalRecordNumber,
                ticket_number AS ticketNumber,
                level_ctas AS levelCTAS,
                phone,
                email,
                problem_description AS problemDescription,
                state,
                office_number AS officeNumber,
                register_time AS registerTime,
                invitaion_to_office_time AS invitaionToOfficeTime,
                appoint_start_time AS appointStartTime,
                finish_time AS finishTime,
                init_queye_len AS initQueyeLen,
                queue_number AS queueNumber
            FROM v_ticket_queue
            WHERE register_date = :date
              AND emergency_id = :emergencyId
              AND state <> 'InTheDoctorOffice'
            ORDER BY level_ctas ASC, register_time ASC, id ASC
            """, nativeQuery = true)
    List<TicketQueueItem> findDashboardQueueByDateAndEmergencyId(
            @Param("date") LocalDate date,
            @Param("emergencyId") int emergencyId);
}