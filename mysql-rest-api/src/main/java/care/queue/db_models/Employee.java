package care.queue.db_models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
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
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Entity
@Table(
        name = "employees",
        indexes = {
                @Index(name = "idx_employees_name", columnList = "name"),
                @Index(name = "idx_employees_emergency_id", columnList = "emergency_id")
        }
)
@Schema(description = "Employee entity linked to an Emergency department")
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Primary key ID", example = "1", accessMode = Schema.AccessMode.READ_ONLY)
    private int id;

    @Min(value = 1, message = "Field 'emergencyId' must be greater than 0")
    @Column(name = "emergency_id", nullable = false)
    @Schema(description = "Emergency department ID", example = "1")
    private int emergencyId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "emergency_id",
            referencedColumnName = "id",
            insertable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_employees_emergency")
    )
    @JsonIgnore
    @Schema(hidden = true)
    private Emergency emergency;

    @NotBlank(message = "Field 'name' is required")
    @Size(max = 150, message = "Field 'name' must not exceed 150 characters")
    @Column(name = "name", nullable = false, length = 150)
    @Schema(description = "Employee full name", example = "Olena Kovalenko")
    private String name;

    @NotBlank(message = "Field 'userName' is required")
    @Size(max = 64, message = "Field 'userName' must not exceed 64 characters")
    @Column(name = "user_name", nullable = false, unique = true, length = 64)
    @Schema(description = "Unique login username", example = "okovalenko")
    private String userName;

    @NotBlank(message = "Field 'role' is required")
    @Pattern(
            regexp = "^(User|Patient|Nurse|Doctor|Administration|WaitingRoom|SysAdmin)$",
            message = "Role must be one of: User, Patient, Nurse, Doctor, Administration, WaitingRoom, SysAdmin"
    )
    @Column(name = "role", nullable = false, length = 32)
    @Schema(
            description = "System role",
            allowableValues = {"User", "Patient", "Nurse", "Doctor", "Administration", "WaitingRoom", "SysAdmin"},
            example = "Doctor"
    )
    private String role;

    @NotBlank(message = "Field 'password' is required")
    @Size(min = 4, max = 255, message = "Field 'password' must be between 4 and 255 characters")
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Column(name = "password", nullable = false, length = 255)
    @Schema(description = "Account password (write-only)", example = "pass1234")
    private String password;

    public Employee() {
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

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}