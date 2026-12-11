package care.queue.db_models;

import java.time.LocalDate;
import java.time.LocalDateTime;

public interface TicketQueueItem {

    int getId();

    int getEmergencyId();

    String getHealthCard();

    String getName();

    LocalDate getBirthDate();

    int getMedicalRecordNumber();

    int getTicketNumber();

    int getLevelCTAS();

    String getPhone();

    String getEmail();

    String getProblemDescription();

    String getState();

    Integer getOfficeNumber();

    LocalDateTime getRegisterTime();

    LocalDateTime getInvitaionToOfficeTime();

    LocalDateTime getAppointStartTime();

    LocalDateTime getFinishTime();

    Integer getInitQueyeLen();

    int getQueueNumber();
}