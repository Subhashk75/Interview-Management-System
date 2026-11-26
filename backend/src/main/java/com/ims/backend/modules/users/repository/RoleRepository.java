package com.ims.backend.modules.users.repository;

import com.ims.backend.modules.users.entity.Role;
import com.ims.backend.modules.users.entity.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RoleRepository extends JpaRepository<Role, Long> {
    Optional<Role> findByName(UserRole name);
}
