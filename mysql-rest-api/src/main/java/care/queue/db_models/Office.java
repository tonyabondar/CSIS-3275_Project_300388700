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
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Entity
@Table(
        name = "offices",
        indexes = {
                @Index(name = "idx_offices_emergency_id", columnList = "emergency_id"),
                @Index(name = "idx_offices_number", columnList = "number"),
                @Index(name = "idx_offices_doctor_id", columnList = "doctor_id")
        }
)
@Schema(description = "Office entity linked to an Emergency department with an optional current doctor")
public class Office {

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
            foreignKey = @ForeignKey(name = "fk_offices_emergency")
    )
    @JsonIgnore
    @Schema(hidden = true)
    private Emergency emergency;

    @NotNull(message = "Field 'number' is required")
    @Min(value = 1, message = "Field 'number' must be greater than 0")
    @Column(name = "number", nullable = false)
    @Schema(description = "Office room number (required)", example = "101")
    private Integer number;

    @Column(name = "doctor_id")
    @Schema(description = "Current doctor ID or null when no appointment is in progress", example = "2", nullable = true)
    private Integer doctorId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "doctor_id",
            referencedColumnName = "id",
            insertable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_offices_doctor")
    )
    @JsonIgnore
    @Schema(hidden = true)
    private Employee doctor;

    public Office() {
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

    public Integer getNumber() {
        return number;
    }

    public void setNumber(Integer number) {
        this.number = number;
    }

    public Integer getDoctorId() {
        return doctorId;
    }

    public void setDoctorId(Integer doctorId) {
        this.doctorId = doctorId;
    }

    @JsonIgnore
    public Emergency getEmergency() {
        return emergency;
    }

    public void setEmergency(Emergency emergency) {
        this.emergency = emergency;
    }

    @JsonIgnore
    public Employee getDoctor() {
        return doctor;
    }

    public void setDoctor(Employee doctor) {
        this.doctor = doctor;
    }
}