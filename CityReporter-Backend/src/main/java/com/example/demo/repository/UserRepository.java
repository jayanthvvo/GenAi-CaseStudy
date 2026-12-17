package com.example.demo.repository;

import com.example.demo.model.Role;
import com.example.demo.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    Optional<User> findByUsername(String username);
    List<User> findByFullNameIgnoreCase(String fullName);

    @Query("SELECT u FROM User u WHERE LOWER(u.email) = LOWER(:identifier) " +
           "OR (u.username IS NOT NULL AND LOWER(u.username) = LOWER(:identifier))")
    Optional<User> findByEmailOrUsername(@Param("identifier") String identifier);

    Boolean existsByEmail(String email);
    Boolean existsByUsername(String username);
    List<User> findByRole(Role role);
    List<User> findByRoleAndDepartmentId(Role role, Long departmentId);
    Long countByRole(Role role);
}
