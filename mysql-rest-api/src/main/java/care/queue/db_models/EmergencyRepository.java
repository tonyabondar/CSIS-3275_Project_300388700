package care.queue.db_models;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface EmergencyRepository extends JpaRepository<Emergency, Integer> {

    Optional<Emergency> findById(int id);

    List<Emergency> findAllByOrderByNameAsc();

    List<Emergency> findByCityIgnoreCaseOrderByNameAsc(String city);

    List<Emergency> findByNameContainingIgnoreCaseOrderByNameAsc(String name);
}