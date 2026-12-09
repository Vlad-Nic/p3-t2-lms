package com.revature.p2.team.lms.identity.repository;

import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.identity.model.Role;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByName(RoleName name);
}
