package com.timecontour.identity.internal.repository;

import com.timecontour.identity.internal.entity.User;
import com.timecontour.identity.api.Person;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.Pageable;
import java.util.*;

public interface UserRepository extends JpaRepository<User, UUID> {
    boolean existsByEmail(String email);
    boolean existsByEmailAndIdNot(String email, UUID id);

    @Query("select count(r)>0 from UserRole r where r.user.id=:id and r.name=com.timecontour.identity.internal.entity.RoleName.ADMIN")
    boolean isAdmin(UUID id);

    @Query("select new com.timecontour.identity.api.Person(u.id, concat(u.firstName, ' ', u.lastName), u.email) from User u where u.id in :ids")
    List<Person> people(Collection<UUID> ids);

    @Query("""
            select new com.timecontour.identity.api.Person(u.id, concat(u.firstName, ' ', u.lastName), u.email)
            from User u where locate(:q, lower(concat(u.firstName,' ',u.lastName,' ',u.firstName)))>0
                or locate(:q, u.email)>0 order by u.lastName, u.firstName, u.id
            """)
    List<Person> search(String q, Pageable page);

    @EntityGraph(attributePaths = {"credentials", "roles"})
    Optional<User> findWithCredentialsAndRolesById(UUID id);

    @EntityGraph(attributePaths = {"credentials", "roles"})
    Optional<User> findByEmail(String email);

}
