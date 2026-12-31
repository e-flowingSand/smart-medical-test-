package com.smarthealth.model.repo;

import com.smarthealth.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByPhoneHash(String phoneHash);
    Optional<User> findByUsername(String username);
}
