package com.timecontour.identity.internal.repository;

import com.timecontour.identity.api.Person;
import com.timecontour.identity.internal.entity.User;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;

public interface UserRepository extends JpaRepository<User, UUID> {
    /**
     * Checks whether a record exists by email.
     */
    boolean existsByEmail(String email);

    /**
     * Checks whether a record exists by email and id not.
     */
    boolean existsByEmailAndIdNot(String email, UUID id);

    /**
     * Checks whether the user holds the administrator role.
     */
    @Query("select count(r)>0 from UserRole r where r.user.id=:id and r.name=com.timecontour.identity.internal.entity.RoleName.ADMIN")
    boolean isAdmin(UUID id);

    /**
     * Loads directory names for a collection of user identifiers.
     */
    @Query("select new com.timecontour.identity.api.Person(u.id, concat(u.firstName, ' ', u.lastName), u.email) from User u where u.id in :ids")
    List<Person> people(Collection<UUID> ids);

    /**
     * Returns a bounded page of directory matches.
     */
    @Query("""
        select new com.timecontour.identity.api.Person(u.id, concat(u.firstName, ' ', u.lastName), u.email)
        from User u where locate(:q, lower(concat(u.firstName,' ',u.lastName,' ',u.firstName)))>0
            or locate(:q, u.email)>0 order by u.lastName, u.firstName, u.id
        """)
    List<Person> search(String q, Pageable page);

    /**
     * Loads the entity with the specified associations for authentication.
     */
    @EntityGraph(attributePaths = {"credentials", "roles"})
    Optional<User> findWithCredentialsAndRolesById(UUID id);

    /**
     * Finds records by email.
     */
    @EntityGraph(attributePaths = {"credentials", "roles"})
    Optional<User> findByEmail(String email);

}
