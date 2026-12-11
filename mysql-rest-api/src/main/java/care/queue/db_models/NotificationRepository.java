package care.queue.db_models;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Integer> {

    Optional<Notification> findById(int id);

    List<Notification> findAllByOrderByEmergencyIdAscCreateTimeAsc();

    List<Notification> findByEmergencyIdOrderByCreateTimeAsc(int emergencyId);

    List<Notification> findByEmergencyIdAndIdGreaterThanOrderByIdAsc(int emergencyId, int id);

    Optional<Notification> findTopByOrderByIdDesc();
}