package care.queue.db_models;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Entity
@Table(
        name = "emergencies",
        indexes = {
                @Index(name = "idx_emergencies_name", columnList = "name"),
                @Index(name = "idx_emergencies_city", columnList = "city")
        }
)
@Schema(description = "Emergency service entity with address and Google Maps coordinates")
public class Emergency {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Primary key ID", example = "1", accessMode = Schema.AccessMode.READ_ONLY)
    private int id;

    @NotBlank(message = "Field 'name' is required")
    @Size(max = 150, message = "Field 'name' must not exceed 150 characters")
    @Column(name = "name", nullable = false, length = 150)
    @Schema(description = "Emergency service or facility name", example = "Mount Sinai Hospital")
    private String name;

    @NotBlank(message = "Field 'city' is required")
    @Size(max = 100, message = "Field 'city' must not exceed 100 characters")
    @Column(name = "city", nullable = false, length = 100)
    @Schema(description = "City name", example = "Toronto")
    private String city;

    @NotBlank(message = "Field 'address' is required")
    @Size(max = 255, message = "Field 'address' must not exceed 255 characters")
    @Column(name = "address", nullable = false, length = 255)
    @Schema(description = "Street address", example = "600 University Ave")
    private String address;

    @NotNull(message = "Field 'latitude' is required")
    @DecimalMin(value = "-90.0", message = "Latitude must be between -90.0 and 90.0")
    @DecimalMax(value = "90.0", message = "Latitude must be between -90.0 and 90.0")
    @Column(name = "latitude", nullable = false)
    @Schema(description = "Latitude coordinate for Google Maps", example = "43.65752")
    private Double latitude;

    @NotNull(message = "Field 'longitude' is required")
    @DecimalMin(value = "-180.0", message = "Longitude must be between -180.0 and 180.0")
    @DecimalMax(value = "180.0", message = "Longitude must be between -180.0 and 180.0")
    @Column(name = "longitude", nullable = false)
    @Schema(description = "Longitude coordinate for Google Maps", example = "-79.39051")
    private Double longitude;

    public Emergency() {
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(Double latitude) {
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public void setLongitude(Double longitude) {
        this.longitude = longitude;
    }
}