package care.queue.db_models;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, Integer> {

    Optional<Employee> findById(int id);

    List<Employee> findAllByOrderByNameAsc();

    List<Employee> findByNameContainingIgnoreCaseOrderByNameAsc(String name);

    List<Employee> findByEmergencyIdOrderByNameAsc(int emergencyId);

    @Query("SELECT e FROM Employee e WHERE LOWER(TRIM(e.userName)) = LOWER(TRIM(:userName))")
    Optional<Employee> findByUserNameIgnoreCase(@Param("userName") String userName);

    @Query("SELECT COUNT(e) > 0 FROM Employee e WHERE LOWER(TRIM(e.userName)) = LOWER(TRIM(:userName))")
    boolean existsByUserNameIgnoreCase(@Param("userName") String userName);

    @Query("SELECT COUNT(e) > 0 FROM Employee e WHERE LOWER(TRIM(e.userName)) = LOWER(TRIM(:userName)) AND e.id <> :id")
    boolean existsByUserNameIgnoreCaseAndIdNot(@Param("userName") String userName, @Param("id") int id);

    @Query("SELECT COUNT(e) > 0 FROM Employee e WHERE LOWER(TRIM(e.role)) = LOWER(TRIM(:role))")
    boolean existsByRoleIgnoreCase(@Param("role") String role);

    @Query("SELECT COUNT(e) > 0 FROM Employee e WHERE LOWER(TRIM(e.role)) = LOWER(TRIM(:role)) AND e.id <> :id")
    boolean existsByRoleIgnoreCaseAndIdNot(@Param("role") String role, @Param("id") int id);

    Optional<Employee> findFirstByRoleIgnoreCaseOrderByIdAsc(String role);
}