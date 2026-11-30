package com.vitconnect.auth;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import com.vitconnect.user.UserRepository;

/**
 * Remembers which accounts are banned or deleted, so their JWTs stop working immediately instead of
 * staying valid until they expire.
 *
 * <p>JWTs are stateless: the server normally trusts any token with a valid signature. Checking the
 * database on every request would undo that, so the banned ids are kept in memory (loaded once at
 * startup, updated when an admin acts) and the per-request check is a hash-set lookup.
 *
 * <p>Trade-off: this works because there is one server instance. With several instances behind a
 * load balancer, the set would move to a shared store such as Redis.
 */
@Component
public class AccountGuard {

    private final Set<Long> blocked = ConcurrentHashMap.newKeySet();

    public AccountGuard(UserRepository users) {
        blocked.addAll(users.findBannedIds());
    }

    public boolean isBlocked(Long userId) {
        return userId != null && blocked.contains(userId);
    }

    public void block(Long userId) {
        blocked.add(userId);
    }

    public void unblock(Long userId) {
        blocked.remove(userId);
    }
}
