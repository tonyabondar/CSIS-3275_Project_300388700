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
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "notifications",
        indexes = {
                @Index(name = "idx_notifications_emergency_id", columnList = "emergency_id"),
                @Index(name = "idx_notifications_create_time", columnList = "create_time"),
                @Index(name = "idx_notifications_ticket_id", columnList = "ticket_id")
        }
)
@Schema(description = "Notification entity for queue announcements by department, CTAS level, or ticket")
public class Notification {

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
            foreignKey = @ForeignKey(name = "fk_notifications_emergency")
    )
    @JsonIgnore
    @Schema(hidden = true)
    private Emergency emergency;

    @Column(name = "create_time", nullable = false)
    @Schema(description = "Creation date and time", example = "2026-11-23T10:15:30")
    private LocalDateTime createTime;

    @NotBlank(message = "Field 'message' is required")
    @Size(max = 1000, message = "Field 'message' must not exceed 1000 characters")
    @Column(name = "message", nullable = false, length = 1000)
    @Schema(description = "Notification message text", example = "Please proceed to office #101")
    private String message;

    @Min(value = 0, message = "Field 'levelCTAS' must be 0 or greater")
    @Column(name = "level_ctas", nullable = false)
    @Schema(description = "Target patients with levelCTAS greater than this value (0 = for all)", example = "0")
    private int levelCTAS;

    @Column(name = "ticket_id")
    @Schema(description = "Specific ticket ID or null for all matching levelCTAS", example = "105", nullable = true)
    private Integer ticketId;

    public Notification() {
    }

    @PrePersist
    protected void onCreate() {
        if (this.createTime == null) {
            this.createTime = LocalDateTime.now();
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

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public int getLevelCTAS() {
        return levelCTAS;
    }

    public void setLevelCTAS(int levelCTAS) {
        this.levelCTAS = levelCTAS;
    }

    public Integer getTicketId() {
        return ticketId;
    }

    public void setTicketId(Integer ticketId) {
        this.ticketId = ticketId;
    }
}