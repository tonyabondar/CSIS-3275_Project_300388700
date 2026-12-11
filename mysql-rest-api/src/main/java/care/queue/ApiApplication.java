package care.queue;

import care.queue.db_models.Emergency;
import care.queue.db_models.Employee;
import care.queue.db_models.EmergencyRepository;
import care.queue.db_models.EmployeeRepository;
import care.queue.db_models.Notification;
import care.queue.db_models.NotificationRepository;
import care.queue.db_models.Office;
import care.queue.db_models.OfficeRepository;
import care.queue.db_models.Ticket;
import care.queue.db_models.TicketRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootApplication
public class ApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiApplication.class, args);
    }

    @Bean
    public CommandLineRunner seedData(
            EmergencyRepository emergencyRepository,
            EmployeeRepository employeeRepository,
            OfficeRepository officeRepository,
            NotificationRepository notificationRepository,
            TicketRepository ticketRepository,
            JdbcTemplate jdbcTemplate) {
        return args -> {
            if (emergencyRepository.count() == 0) {
                Emergency first = new Emergency();
                first.setName("Mount Sinai Hospital");
                first.setCity("Toronto");
                first.setAddress("600 University Ave");
                first.setLatitude(43.657520);
                first.setLongitude(-79.390510);

                Emergency second = new Emergency();
                second.setName("St. Michael's Hospital");
                second.setCity("Toronto");
                second.setAddress("30 Bond St");
                second.setLatitude(43.653610);
                second.setLongitude(-79.377730);

                Emergency third = new Emergency();
                third.setName("Vancouver General Hospital");
                third.setCity("Vancouver");
                third.setAddress("899 W 12th Ave");
                third.setLatitude(49.261050);
                third.setLongitude(-123.123520);

                emergencyRepository.saveAll(List.of(first, second, third));
            }

            if (employeeRepository.count() == 0) {
                List<Emergency> emergencies = emergencyRepository.findAllByOrderByNameAsc();
                if (!emergencies.isEmpty()) {
                    int firstEmergencyId = emergencies.get(0).getId();
                    int secondEmergencyId = emergencies.size() > 1 ? emergencies.get(1).getId() : firstEmergencyId;

                    Employee admin = new Employee();
                    admin.setEmergencyId(firstEmergencyId);
                    admin.setName("Andrii Melnyk");
                    admin.setUserName("sysadmin");
                    admin.setRole("SysAdmin");
                    admin.setPassword("admin123");

                    Employee doctor = new Employee();
                    doctor.setEmergencyId(firstEmergencyId);
                    doctor.setName("Olena Kovalenko");
                    doctor.setUserName("doctor1");
                    doctor.setRole("Doctor");
                    doctor.setPassword("doc1234");

                    Employee nurse = new Employee();
                    nurse.setEmergencyId(secondEmergencyId);
                    nurse.setName("Iryna Shevchenko");
                    nurse.setUserName("nurse1");
                    nurse.setRole("Nurse");
                    nurse.setPassword("nurse123");

                    Employee patient = new Employee();
                    patient.setEmergencyId(firstEmergencyId);
                    patient.setName("Patient Portal");
                    patient.setUserName("patient");
                    patient.setRole("Patient");
                    patient.setPassword("patient123");

                    Employee doctor2 = new Employee();
                    doctor2.setEmergencyId(secondEmergencyId);
                    doctor2.setName("Taras Petrenko");
                    doctor2.setUserName("doctor2");
                    doctor2.setRole("Doctor");
                    doctor2.setPassword("doc2345");

                    Employee nurse2 = new Employee();
                    nurse2.setEmergencyId(firstEmergencyId);
                    nurse2.setName("Tetiana Bondar");
                    nurse2.setUserName("nurse2");
                    nurse2.setRole("Nurse");
                    nurse2.setPassword("nurse234");

                    Employee administration = new Employee();
                    administration.setEmergencyId(firstEmergencyId);
                    administration.setName("Maria Sydorenko");
                    administration.setUserName("admin1");
                    administration.setRole("Administration");
                    administration.setPassword("admin1234");

                    employeeRepository.saveAll(List.of(admin, doctor, nurse, patient, doctor2, nurse2, administration));
                }
            } else if (!employeeRepository.existsByRoleIgnoreCase("Patient")
                    && !employeeRepository.existsByUserNameIgnoreCase("patient")) {
                List<Emergency> emergencies = emergencyRepository.findAllByOrderByNameAsc();
                if (!emergencies.isEmpty()) {
                    Employee patient = new Employee();
                    patient.setEmergencyId(emergencies.get(0).getId());
                    patient.setName("Patient Portal");
                    patient.setUserName("patient");
                    patient.setRole("Patient");
                    patient.setPassword("patient123");
                    employeeRepository.save(patient);
                }
            }

            if (officeRepository.count() == 0) {
                List<Emergency> emergencies = emergencyRepository.findAllByOrderByNameAsc();
                if (!emergencies.isEmpty()) {
                    int firstEmergencyId = emergencies.get(0).getId();
                    int secondEmergencyId = emergencies.size() > 1 ? emergencies.get(1).getId() : firstEmergencyId;

                    Office office101 = new Office();
                    office101.setEmergencyId(firstEmergencyId);
                    office101.setNumber(101);
                    office101.setDoctorId(null);

                    Office office102 = new Office();
                    office102.setEmergencyId(firstEmergencyId);
                    office102.setNumber(102);
                    office102.setDoctorId(null);

                    Office office201 = new Office();
                    office201.setEmergencyId(secondEmergencyId);
                    office201.setNumber(201);
                    office201.setDoctorId(null);

                    officeRepository.saveAll(List.of(office101, office102, office201));
                }
            }

            if (notificationRepository.count() == 0) {
                List<Emergency> emergencies = emergencyRepository.findAllByOrderByNameAsc();
                if (!emergencies.isEmpty()) {
                    int firstEmergencyId = emergencies.get(0).getId();
                    int secondEmergencyId = emergencies.size() > 1 ? emergencies.get(1).getId() : firstEmergencyId;

                    Notification n1 = new Notification();
                    n1.setEmergencyId(firstEmergencyId);
                    n1.setCreateTime(LocalDateTime.now().minusMinutes(15));
                    n1.setMessage("Welcome to Mount Sinai Hospital. Please keep your ticket number ready.");
                    n1.setLevelCTAS(0);
                    n1.setTicketId(null);

                    Notification n2 = new Notification();
                    n2.setEmergencyId(firstEmergencyId);
                    n2.setCreateTime(LocalDateTime.now().minusMinutes(5));
                    n2.setMessage("Priority notice for patients with CTAS > 2: please approach triage desk #1.");
                    n2.setLevelCTAS(2);
                    n2.setTicketId(null);

                    Notification n3 = new Notification();
                    n3.setEmergencyId(secondEmergencyId);
                    n3.setCreateTime(LocalDateTime.now());
                    n3.setMessage("Ticket #105: please proceed to office #201.");
                    n3.setLevelCTAS(0);
                    n3.setTicketId(105);

                    notificationRepository.saveAll(List.of(n1, n2, n3));
                }
            }

            jdbcTemplate.execute("""
                    CREATE OR REPLACE VIEW v_ticket_queue AS
                    SELECT
                        t.id,
                        t.emergency_id,
                        t.health_card,
                        t.name,
                        t.birth_date,
                        t.medical_record_number,
                        t.ticket_number,
                        t.level_ctas,
                        t.phone,
                        t.email,
                        t.problem_description,
                        t.state,
                        t.office_number,
                        t.register_time,
                        t.invitaion_to_office_time,
                        t.appoint_start_time,
                        t.finish_time,
                        t.init_queye_len,
                        DATE(t.register_time) AS register_date,
                        CASE
                            WHEN t.state = 'InTheDoctorOffice' THEN 0
                            ELSE ROW_NUMBER() OVER (
                                PARTITION BY
                                    t.emergency_id,
                                    DATE(t.register_time),
                                    CASE WHEN t.state = 'InTheDoctorOffice' THEN 1 ELSE 0 END
                                ORDER BY t.level_ctas ASC, t.register_time ASC, t.id ASC
                            )
                        END AS queue_number
                    FROM tickets t
                    WHERE t.state NOT IN ('Finished', 'Canceled')
                    """);

            if (ticketRepository.count() == 0) {
                List<Emergency> emergencies = emergencyRepository.findAllByOrderByNameAsc();
                if (!emergencies.isEmpty()) {
                    int firstEmergencyId = emergencies.get(0).getId();
                    int secondEmergencyId = emergencies.size() > 1 ? emergencies.get(1).getId() : firstEmergencyId;
                    LocalDateTime now = LocalDateTime.now();

                    Ticket t1 = new Ticket();
                    t1.setEmergencyId(firstEmergencyId);
                    t1.setHealthCard("HC-10024581");
                    t1.setName("Dmytro Savchenko");
                    t1.setBirthDate(LocalDate.of(1985, 4, 12));
                    t1.setMedicalRecordNumber(10241);
                    t1.setTicketNumber(105421);
                    t1.setLevelCTAS(1);
                    t1.setPhone("+380671112233");
                    t1.setEmail("dmytro.s@example.com");
                    t1.setProblemDescription("Acute chest pain and shortness of breath");
                    t1.setState("InLine");
                    t1.setOfficeNumber(null);
                    t1.setRegisterTime(now.minusMinutes(25));
                    t1.setInvitaionToOfficeTime(null);
                    t1.setAppointStartTime(null);
                    t1.setFinishTime(null);
                    t1.setInitQueyeLen(0);

                    Ticket t2 = new Ticket();
                    t2.setEmergencyId(firstEmergencyId);
                    t2.setHealthCard("HC-20489110");
                    t2.setName("Kateryna Lysenko");
                    t2.setBirthDate(LocalDate.of(1992, 9, 3));
                    t2.setMedicalRecordNumber(10242);
                    t2.setTicketNumber(204819);
                    t2.setLevelCTAS(2);
                    t2.setPhone("+380502223344");
                    t2.setEmail("kateryna.l@example.com");
                    t2.setProblemDescription("High fever 39.5C and dizziness");
                    t2.setState("InLine");
                    t2.setOfficeNumber(null);
                    t2.setRegisterTime(now.minusMinutes(20));
                    t2.setInvitaionToOfficeTime(null);
                    t2.setAppointStartTime(null);
                    t2.setFinishTime(null);
                    t2.setInitQueyeLen(1);

                    Ticket t3 = new Ticket();
                    t3.setEmergencyId(firstEmergencyId);
                    t3.setHealthCard("HC-30911245");
                    t3.setName("Oleh Moroz");
                    t3.setBirthDate(LocalDate.of(1979, 11, 28));
                    t3.setMedicalRecordNumber(10243);
                    t3.setTicketNumber(309112);
                    t3.setLevelCTAS(3);
                    t3.setPhone("+380933334455");
                    t3.setEmail("oleh.m@example.com");
                    t3.setProblemDescription("Sprained ankle after fall");
                    t3.setState("InLine");
                    t3.setOfficeNumber(null);
                    t3.setRegisterTime(now.minusMinutes(12));
                    t3.setInvitaionToOfficeTime(null);
                    t3.setAppointStartTime(null);
                    t3.setFinishTime(null);
                    t3.setInitQueyeLen(2);

                    Ticket t4 = new Ticket();
                    t4.setEmergencyId(firstEmergencyId);
                    t4.setHealthCard("HC-40877199");
                    t4.setName("Svitlana Tkachenko");
                    t4.setBirthDate(LocalDate.of(1996, 2, 19));
                    t4.setMedicalRecordNumber(10244);
                    t4.setTicketNumber(408771);
                    t4.setLevelCTAS(4);
                    t4.setPhone("+380664445566");
                    t4.setEmail("svitlana.t@example.com");
                    t4.setProblemDescription("Minor laceration requiring dressing");
                    t4.setState("InLine");
                    t4.setOfficeNumber(null);
                    t4.setRegisterTime(now.minusMinutes(10));
                    t4.setInvitaionToOfficeTime(null);
                    t4.setAppointStartTime(null);
                    t4.setFinishTime(null);
                    t4.setInitQueyeLen(3);

                    Ticket t5 = new Ticket();
                    t5.setEmergencyId(secondEmergencyId);
                    t5.setHealthCard("HC-50731402");
                    t5.setName("Viktor Kravchuk");
                    t5.setBirthDate(LocalDate.of(1988, 7, 7));
                    t5.setMedicalRecordNumber(20411);
                    t5.setTicketNumber(507314);
                    t5.setLevelCTAS(5);
                    t5.setPhone("+380975556677");
                    t5.setEmail("viktor.k@example.com");
                    t5.setProblemDescription("Prescription renewal consultation");
                    t5.setState("InLine");
                    t5.setOfficeNumber(null);
                    t5.setRegisterTime(now.minusMinutes(8));
                    t5.setInvitaionToOfficeTime(null);
                    t5.setAppointStartTime(null);
                    t5.setFinishTime(null);
                    t5.setInitQueyeLen(0);

                    LocalDateTime dayMinus3 = now.minusDays(3).withSecond(0).withNano(0);
                    LocalDateTime dayMinus2 = now.minusDays(2).withSecond(0).withNano(0);
                    LocalDateTime dayMinus1 = now.minusDays(1).withSecond(0).withNano(0);

                    Ticket t6 = new Ticket();
                    t6.setEmergencyId(firstEmergencyId);
                    t6.setHealthCard("HC-61030101");
                    t6.setName("Liam Tremblay");
                    t6.setBirthDate(LocalDate.of(1983, 5, 14));
                    t6.setMedicalRecordNumber(30101);
                    t6.setTicketNumber(610301);
                    t6.setLevelCTAS(2);
                    t6.setPhone("+14165550101");
                    t6.setEmail("liam.tremblay@example.ca");
                    t6.setProblemDescription("Severe migraine and blurred vision");
                    t6.setState("Finished");
                    t6.setOfficeNumber(101);
                    t6.setRegisterTime(dayMinus3.withHour(9).withMinute(10));
                    t6.setInvitaionToOfficeTime(dayMinus3.withHour(9).withMinute(25));
                    t6.setAppointStartTime(dayMinus3.withHour(9).withMinute(30));
                    t6.setFinishTime(dayMinus3.withHour(9).withMinute(46));
                    t6.setInitQueyeLen(0);

                    Ticket t7 = new Ticket();
                    t7.setEmergencyId(firstEmergencyId);
                    t7.setHealthCard("HC-61030202");
                    t7.setName("Chloe Gagnon");
                    t7.setBirthDate(LocalDate.of(1991, 11, 2));
                    t7.setMedicalRecordNumber(30102);
                    t7.setTicketNumber(610302);
                    t7.setLevelCTAS(3);
                    t7.setPhone("+14165550102");
                    t7.setEmail("chloe.gagnon@example.ca");
                    t7.setProblemDescription("Wrist sprain after bicycle fall");
                    t7.setState("Finished");
                    t7.setOfficeNumber(102);
                    t7.setRegisterTime(dayMinus3.withHour(11).withMinute(0));
                    t7.setInvitaionToOfficeTime(dayMinus3.withHour(11).withMinute(18));
                    t7.setAppointStartTime(dayMinus3.withHour(11).withMinute(22));
                    t7.setFinishTime(dayMinus3.withHour(11).withMinute(46));
                    t7.setInitQueyeLen(1);

                    Ticket t8 = new Ticket();
                    t8.setEmergencyId(secondEmergencyId);
                    t8.setHealthCard("HC-62030103");
                    t8.setName("Noah Bouchard");
                    t8.setBirthDate(LocalDate.of(1976, 8, 21));
                    t8.setMedicalRecordNumber(30201);
                    t8.setTicketNumber(620301);
                    t8.setLevelCTAS(3);
                    t8.setPhone("+14165550103");
                    t8.setEmail("noah.bouchard@example.ca");
                    t8.setProblemDescription("Persistent cough and mild dyspnea");
                    t8.setState("Finished");
                    t8.setOfficeNumber(201);
                    t8.setRegisterTime(dayMinus3.withHour(14).withMinute(5));
                    t8.setInvitaionToOfficeTime(dayMinus3.withHour(14).withMinute(17));
                    t8.setAppointStartTime(dayMinus3.withHour(14).withMinute(20));
                    t8.setFinishTime(dayMinus3.withHour(14).withMinute(38));
                    t8.setInitQueyeLen(0);

                    Ticket t9 = new Ticket();
                    t9.setEmergencyId(firstEmergencyId);
                    t9.setHealthCard("HC-61030304");
                    t9.setName("Emma Roy");
                    t9.setBirthDate(LocalDate.of(1989, 3, 27));
                    t9.setMedicalRecordNumber(30103);
                    t9.setTicketNumber(610303);
                    t9.setLevelCTAS(1);
                    t9.setPhone("+14165550104");
                    t9.setEmail("emma.roy@example.ca");
                    t9.setProblemDescription("Allergic reaction with hives");
                    t9.setState("Finished");
                    t9.setOfficeNumber(101);
                    t9.setRegisterTime(dayMinus2.withHour(10).withMinute(0));
                    t9.setInvitaionToOfficeTime(dayMinus2.withHour(10).withMinute(6));
                    t9.setAppointStartTime(dayMinus2.withHour(10).withMinute(10));
                    t9.setFinishTime(dayMinus2.withHour(10).withMinute(28));
                    t9.setInitQueyeLen(0);

                    Ticket t10 = new Ticket();
                    t10.setEmergencyId(firstEmergencyId);
                    t10.setHealthCard("HC-61030405");
                    t10.setName("Lucas Pelletier");
                    t10.setBirthDate(LocalDate.of(1994, 1, 9));
                    t10.setMedicalRecordNumber(30104);
                    t10.setTicketNumber(610304);
                    t10.setLevelCTAS(4);
                    t10.setPhone("+14165550105");
                    t10.setEmail("lucas.pelletier@example.ca");
                    t10.setProblemDescription("Superficial forearm cut requiring sutures");
                    t10.setState("Finished");
                    t10.setOfficeNumber(102);
                    t10.setRegisterTime(dayMinus2.withHour(15).withMinute(15));
                    t10.setInvitaionToOfficeTime(dayMinus2.withHour(15).withMinute(35));
                    t10.setAppointStartTime(dayMinus2.withHour(15).withMinute(40));
                    t10.setFinishTime(dayMinus2.withHour(16).withMinute(2));
                    t10.setInitQueyeLen(1);

                    Ticket t11 = new Ticket();
                    t11.setEmergencyId(secondEmergencyId);
                    t11.setHealthCard("HC-62030206");
                    t11.setName("Olivia Cote");
                    t11.setBirthDate(LocalDate.of(1981, 6, 17));
                    t11.setMedicalRecordNumber(30202);
                    t11.setTicketNumber(620302);
                    t11.setLevelCTAS(2);
                    t11.setPhone("+14165550106");
                    t11.setEmail("olivia.cote@example.ca");
                    t11.setProblemDescription("Acute abdominal pain");
                    t11.setState("Finished");
                    t11.setOfficeNumber(201);
                    t11.setRegisterTime(dayMinus2.withHour(12).withMinute(20));
                    t11.setInvitaionToOfficeTime(dayMinus2.withHour(12).withMinute(31));
                    t11.setAppointStartTime(dayMinus2.withHour(12).withMinute(35));
                    t11.setFinishTime(dayMinus2.withHour(12).withMinute(55));
                    t11.setInitQueyeLen(0);

                    Ticket t12 = new Ticket();
                    t12.setEmergencyId(firstEmergencyId);
                    t12.setHealthCard("HC-61030507");
                    t12.setName("Ethan Leblanc");
                    t12.setBirthDate(LocalDate.of(1972, 10, 30));
                    t12.setMedicalRecordNumber(30105);
                    t12.setTicketNumber(610305);
                    t12.setLevelCTAS(2);
                    t12.setPhone("+14165550107");
                    t12.setEmail("ethan.leblanc@example.ca");
                    t12.setProblemDescription("Hypertensive urgency checkup");
                    t12.setState("Finished");
                    t12.setOfficeNumber(101);
                    t12.setRegisterTime(dayMinus1.withHour(9).withMinute(40));
                    t12.setInvitaionToOfficeTime(dayMinus1.withHour(9).withMinute(50));
                    t12.setAppointStartTime(dayMinus1.withHour(9).withMinute(55));
                    t12.setFinishTime(dayMinus1.withHour(10).withMinute(14));
                    t12.setInitQueyeLen(0);

                    Ticket t13 = new Ticket();
                    t13.setEmergencyId(firstEmergencyId);
                    t13.setHealthCard("HC-61030608");
                    t13.setName("Sophia Martin");
                    t13.setBirthDate(LocalDate.of(1998, 12, 5));
                    t13.setMedicalRecordNumber(30106);
                    t13.setTicketNumber(610306);
                    t13.setLevelCTAS(3);
                    t13.setPhone("+14165550108");
                    t13.setEmail("sophia.martin@example.ca");
                    t13.setProblemDescription("Suspected ear infection and fever");
                    t13.setState("Finished");
                    t13.setOfficeNumber(102);
                    t13.setRegisterTime(dayMinus1.withHour(13).withMinute(10));
                    t13.setInvitaionToOfficeTime(dayMinus1.withHour(13).withMinute(26));
                    t13.setAppointStartTime(dayMinus1.withHour(13).withMinute(30));
                    t13.setFinishTime(dayMinus1.withHour(13).withMinute(51));
                    t13.setInitQueyeLen(1);

                    Ticket t14 = new Ticket();
                    t14.setEmergencyId(secondEmergencyId);
                    t14.setHealthCard("HC-62030309");
                    t14.setName("Benjamin Fortin");
                    t14.setBirthDate(LocalDate.of(1990, 4, 24));
                    t14.setMedicalRecordNumber(30203);
                    t14.setTicketNumber(620303);
                    t14.setLevelCTAS(4);
                    t14.setPhone("+14165550109");
                    t14.setEmail("benjamin.fortin@example.ca");
                    t14.setProblemDescription("Minor burn dressing on hand");
                    t14.setState("Finished");
                    t14.setOfficeNumber(201);
                    t14.setRegisterTime(dayMinus1.withHour(16).withMinute(0));
                    t14.setInvitaionToOfficeTime(dayMinus1.withHour(16).withMinute(15));
                    t14.setAppointStartTime(dayMinus1.withHour(16).withMinute(20));
                    t14.setFinishTime(dayMinus1.withHour(16).withMinute(42));
                    t14.setInitQueyeLen(0);

                    ticketRepository.saveAll(List.of(t1, t2, t3, t4, t5, t6, t7, t8, t9, t10, t11, t12, t13, t14));
                }
            }
        };
    }
}