package com.revature.p2.team.lms.identity.repository;

import com.revature.p2.team.lms.identity.model.UserRole;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRoleRepository extends JpaRepository<UserRole, Long> {

    /** Every role link of the user, active or not (one row per role at most). */
    List<UserRole> findByUser_Id(Long userId);
}
