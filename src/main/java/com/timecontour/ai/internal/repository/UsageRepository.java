package com.timecontour.ai.internal.repository;

import com.timecontour.ai.internal.entity.AiUsage;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface UsageRepository extends JpaRepository<AiUsage, UUID> {
    /**
     * Returns the number of generations consumed on the selected day.
     */
    @Query("select coalesce(max(u.used), 0) from AiUsage u where u.userId = :userId and u.day = :day")
    int used(UUID userId, LocalDate day);

    // PostgreSQL arbitrates concurrent first requests for the same account.

    /**
     * Initializes the component or demonstration data.
     */
    @Modifying
    @Query(value = """
        insert into ai_usage (user_id, usage_day, used) values (:userId, :day, 0)
        on conflict do nothing
        """, nativeQuery = true)
    void initialize(UUID userId, LocalDate day);

    /**
     * Atomically reserves quota or rejects the operation when the daily limit is reached.
     */
    @Modifying
    @Query("""
        update AiUsage u
           set u.used = case when u.day < :day then 1 else u.used + 1 end, u.day = :day
         where u.userId = :userId and (u.day < :day or (u.day = :day and u.used < :quota))
        """)
    int reserve(UUID userId, LocalDate day, int quota);

    /**
     * Restores one generation reservation for the matching usage day.
     */
    @Modifying
    @Query("update AiUsage u set u.used = u.used - 1 where u.userId = :userId and u.day = :day and u.used > 0")
    void refund(UUID userId, LocalDate day);
}
