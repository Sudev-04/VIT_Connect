package com.vitconnect.connection;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConnectionRepository extends JpaRepository<Connection, Long> {

    /** The connection between two students, whichever of them sent it. */
    @Query("""
            select c from Connection c
            where (c.requester.id = :a and c.addressee.id = :b)
               or (c.requester.id = :b and c.addressee.id = :a)
            """)
    Optional<Connection> findBetween(@Param("a") Long a, @Param("b") Long b);

    /** "join fetch" loads both users in the same query, so listing connections doesn't run one query per row. */
    @Query("""
            select c from Connection c
            join fetch c.requester join fetch c.addressee
            where c.status = com.vitconnect.connection.ConnectionStatus.ACCEPTED
              and (c.requester.id = :userId or c.addressee.id = :userId)
            order by c.respondedAt desc, c.id desc
            """)
    List<Connection> findAccepted(@Param("userId") Long userId);

    /** Ids of everyone this student is connected with (both directions), for the "my connections" feed. */
    @Query(value = """
            SELECT addressee_id FROM connections WHERE requester_id = :userId AND status = 'ACCEPTED'
            UNION
            SELECT requester_id FROM connections WHERE addressee_id = :userId AND status = 'ACCEPTED'
            """, nativeQuery = true)
    List<Long> findConnectedUserIds(@Param("userId") Long userId);

    @Query("""
            select c from Connection c join fetch c.requester
            where c.addressee.id = :userId and c.status = com.vitconnect.connection.ConnectionStatus.PENDING
            order by c.createdAt desc, c.id desc
            """)
    List<Connection> findIncomingPending(@Param("userId") Long userId);

    @Query("""
            select c from Connection c join fetch c.addressee
            where c.requester.id = :userId and c.status = com.vitconnect.connection.ConnectionStatus.PENDING
            order by c.createdAt desc, c.id desc
            """)
    List<Connection> findOutgoingPending(@Param("userId") Long userId);
}
