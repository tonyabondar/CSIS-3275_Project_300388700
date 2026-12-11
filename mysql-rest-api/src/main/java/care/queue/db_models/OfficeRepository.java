package care.queue.db_models;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface OfficeRepository extends JpaRepository<Office, Integer> {

    Optional<Office> findById(int id);

    List<Office> findAllByOrderByEmergencyIdAscNumberAsc();

    List<Office> findByEmergencyIdOrderByNumberAsc(int emergencyId);

    boolean existsByEmergencyIdAndNumber(int emergencyId, int number);

    boolean existsByEmergencyIdAndNumberAndIdNot(int emergencyId, int number, int id);

    Optional<Office> findFirstByDoctorIdOrderByIdAsc(int doctorId);

    Optional<Office> findByEmergencyIdAndNumber(int emergencyId, int number);
}