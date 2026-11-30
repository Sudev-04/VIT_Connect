package com.vitconnect.admin;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.vitconnect.admin.AdminDtos.AdminUserRow;
import com.vitconnect.user.User;

/** Admin-only queries on users, kept apart from the student-facing UserRepository. */
interface AdminUserRepository extends Repository<User, Long> {

    /**
     * Every account (banned ones included), with its post count, in one query.
     * {@code q} is a LIKE pattern on name or email; "%" matches everyone.
     */
    @Query(value = """
            select new com.vitconnect.admin.AdminDtos$AdminUserRow(
                u.id, u.fullName, u.email, u.campus, u.branch, u.graduationYear, u.role, u.bannedAt, u.createdAt,
                (select count(p) from Post p where p.author = u))
            from User u
            where (lower(u.fullName) like :q or u.email like :q)
              and (:bannedOnly = false or u.bannedAt is not null)
            """,
            countQuery = """
            select count(u) from User u
            where (lower(u.fullName) like :q or u.email like :q)
              and (:bannedOnly = false or u.bannedAt is not null)
            """)
    Page<AdminUserRow> search(@Param("q") String q, @Param("bannedOnly") boolean bannedOnly, Pageable pageable);
}
