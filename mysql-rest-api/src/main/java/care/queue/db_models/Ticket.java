package care.queue.db_models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "tickets",
        indexes = {
                @Index(name = "idx_tickets_emergency_id", columnList = "emergency_id"),
                @Index(name = "idx_tickets_ticket_number", columnList = "ticket_number", unique = true),
                @Index(name = "idx_tickets_register_time", columnList = "register_time"),
                @Index(name = "idx_tickets_state", columnList = "state"),
                @Index(name = "idx_tickets_level_ctas", columnList = "level_ctas")
        }
)
@Schema(description = "Patient queue ticket entity")
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Primary key ID", example = "1", accessMode = Schema.AccessMode.READ_ONLY)
    private int id;

    @Min(value = 1, message = "Field 'emergencyId' must be greater than 0")
    @Column(name = "emergency_id", nullable = false)
    @Schema(description = "Emergency department ID (required)", example = "1")
    private int emergencyId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "emergency_id",
            referencedColumnName = "id",
            insertable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_tickets_emergency")
    )
    @JsonIgnore
    @Schema(hidden = true)
    private Emergency emergency;

    @NotBlank(message = "Field 'healthCard' is required")
    @Size(max = 64, message = "Field 'healthCard' must not exceed 64 characters")
    @Column(name = "health_card", nullable = false, length = 64)
    @Schema(description = "Social insurance health card number", example = "HC-98451230")
    private String healthCard;

    @NotBlank(message = "Field 'name' is required")
    @Size(max = 150, message = "Field 'name' must not exceed 150 characters")
    @Column(name = "name", nullable = false, length = 150)
    @Schema(description = "Patient full name", example = "Dmytro Savchenko")
    private String name;

    @NotNull(message = "Field 'birthDate' is required")
    @Column(name = "birth_date", nullable = false)
    @Schema(description = "Patient date of birth", example = "1988-05-14")
    private LocalDate birthDate;

    @Min(value = 1, message = "Field 'medicalRecordNumber' must be greater than 0")
    @Column(name = "medical_record_number", nullable = false)
    @Schema(description = "Medical record number", example = "45012")
    private int medicalRecordNumber;

    @Column(name = "ticket_number", nullable = false, unique = true)
    @Schema(description = "Unique random ticket number assigned automatically on creation", example = "482915", accessMode = Schema.AccessMode.READ_ONLY)
    private int ticketNumber;

    @Min(value = 1, message = "Field 'levelCTAS' must be between 1 and 5")
    @Max(value = 5, message = "Field 'levelCTAS' must be between 1 and 5")
    @Column(name = "level_ctas", nullable = false)
    @Schema(description = "CTAS priority level (1 = highest urgency, 5 = lowest)", example = "3")
    private int levelCTAS;

    @Size(max = 32, message = "Field 'phone' must not exceed 32 characters")
    @Column(name = "phone", length = 32)
    @Schema(description = "Patient phone number", example = "+380671234567")
    private String phone;

    @Email(message = "Field 'email' must be a valid email address")
    @Size(max = 150, message = "Field 'email' must not exceed 150 characters")
    @Column(name = "email", length = 150)
    @Schema(description = "Patient email address", example = "dmytro@example.com")
    private String email;

    @NotBlank(message = "Field 'problemDescription' is required")
    @Size(max = 1000, message = "Field 'problemDescription' must not exceed 1000 characters")
    @Column(name = "problem_description", nullable = false, length = 1000)
    @Schema(description = "Patient chief complaint / symptoms", example = "High fever and chest discomfort")
    private String problemDescription;

    @Column(name = "state", nullable = false, length = 32)
    @Schema(
            description = "Ticket stage in the queue",
            example = "InLine",
            allowableValues = {"InLine", "TempLeftLine", "Invited", "InTheDoctorOffice", "Finished", "Canceled"}
    )
    private String state;

    @Column(name = "office_number")
    @Schema(description = "Assigned office number or null while waiting in queue", example = "101", nullable = true)
    private Integer officeNumber;

    @Column(name = "register_time", nullable = false)
    @Schema(description = "Registration timestamp", example = "2026-11-23T09:30:00")
    private LocalDateTime registerTime;

    @Column(name = "invitaion_to_office_time")
    @Schema(description = "Timestamp when patient was invited to the doctor's office", example = "2026-11-23T09:40:00", nullable = true)
    private LocalDateTime invitaionToOfficeTime;

    @Column(name = "appoint_start_time")
    @Schema(description = "Timestamp when the doctor appointment starts", example = "2026-11-23T09:45:00", nullable = true)
    private LocalDateTime appointStartTime;

    @Column(name = "finish_time")
    @Schema(description = "Doctor appointment finish timestamp", example = "2026-11-23T10:15:00", nullable = true)
    private LocalDateTime finishTime;

    @Column(name = "init_queye_len", nullable = false)
    @Schema(description = "Queue length in the Emergency department right before this ticket was added", example = "2", accessMode = Schema.AccessMode.READ_ONLY)
    private Integer initQueyeLen = 0;

    public Ticket() {
    }

    @PrePersist
    protected void onCreate() {
        if (this.registerTime == null) {
            this.registerTime = LocalDateTime.now();
        }
        if (this.state == null || this.state.isBlank()) {
            this.state = "InLine";
        }
        if (this.initQueyeLen == null) {
            this.initQueyeLen = 0;
        }
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getEmergencyId() {
        return emergencyId;
    }

    public void setEmergencyId(int emergencyId) {
        this.emergencyId = emergencyId;
    }

    @JsonIgnore
    public Emergency getEmergency() {
        return emergency;
    }

    public void setEmergency(Emergency emergency) {
        this.emergency = emergency;
    }

    public String getHealthCard() {
        return healthCard;
    }

    public void setHealthCard(String healthCard) {
        this.healthCard = healthCard;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    public int getMedicalRecordNumber() {
        return medicalRecordNumber;
    }

    public void setMedicalRecordNumber(int medicalRecordNumber) {
        this.medicalRecordNumber = medicalRecordNumber;
    }

    public int getTicketNumber() {
        return ticketNumber;
    }

    public void setTicketNumber(int ticketNumber) {
        this.ticketNumber = ticketNumber;
    }

    public int getLevelCTAS() {
        return levelCTAS;
    }

    public void setLevelCTAS(int levelCTAS) {
        this.levelCTAS = levelCTAS;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getProblemDescription() {
        return problemDescription;
    }

    public void setProblemDescription(String problemDescription) {
        this.problemDescription = problemDescription;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public Integer getOfficeNumber() {
        return officeNumber;
    }

    public void setOfficeNumber(Integer officeNumber) {
        this.officeNumber = officeNumber;
    }

    public LocalDateTime getRegisterTime() {
        return registerTime;
    }

    public void setRegisterTime(LocalDateTime registerTime) {
        this.registerTime = registerTime;
    }

    public LocalDateTime getInvitaionToOfficeTime() {
        return invitaionToOfficeTime;
    }

    public void setInvitaionToOfficeTime(LocalDateTime invitaionToOfficeTime) {
        this.invitaionToOfficeTime = invitaionToOfficeTime;
    }

    public LocalDateTime getAppointStartTime() {
        return appointStartTime;
    }

    public void setAppointStartTime(LocalDateTime appointStartTime) {
        this.appointStartTime = appointStartTime;
    }

    public LocalDateTime getFinishTime() {
        return finishTime;
    }

    public void setFinishTime(LocalDateTime finishTime) {
        this.finishTime = finishTime;
    }

    public Integer getInitQueyeLen() {
        return initQueyeLen;
    }

    public void setInitQueyeLen(Integer initQueyeLen) {
        this.initQueyeLen = initQueyeLen;
    }
}