package com.syskan.lms.identity.infrastructure;

import com.syskan.lms.identity.domain.Role;
import com.syskan.lms.identity.domain.RoleName;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, UUID> {

    // SELECT ... FROM roles WHERE name = ?
    Optional<Role> findByName(RoleName name);

    // For "set this user's roles to [ADMIN, TRAINER]".
    List<Role> findByNameIn(Collection<RoleName> names);
}
