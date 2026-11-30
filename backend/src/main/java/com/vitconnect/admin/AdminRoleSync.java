package com.vitconnect.admin;

import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.vitconnect.common.config.AppProperties;
import com.vitconnect.user.Role;

import jakarta.persistence.EntityManager;

/**
 * Makes the ADMIN_EMAILS setting the single source of truth for who is an admin: at startup, listed
 * accounts are promoted and anyone else is demoted. Changing admins = edit the setting and restart.
 * New sign-ups with a listed email become admins straight away (see AuthService.register).
 */
@Component
public class AdminRoleSync implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminRoleSync.class);

    private final AppProperties props;
    private final EntityManager em;

    public AdminRoleSync(AppProperties props, EntityManager em) {
        this.props = props;
        this.em = em;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        sync();
    }

    @Transactional
    public void sync() {
        Set<String> emails = props.adminEmailSet();
        int promoted = emails.isEmpty() ? 0 : em.createQuery(
                "update User u set u.role = :admin where u.email in :emails and u.role <> :admin")
                .setParameter("admin", Role.ADMIN).setParameter("emails", emails).executeUpdate();
        int demoted = (emails.isEmpty()
                ? em.createQuery("update User u set u.role = :student where u.role = :admin")
                : em.createQuery("update User u set u.role = :student where u.role = :admin and u.email not in :emails")
                        .setParameter("emails", emails))
                .setParameter("student", Role.STUDENT).setParameter("admin", Role.ADMIN).executeUpdate();
        log.info("Admin roles synced from ADMIN_EMAILS: {} listed, {} promoted, {} demoted",
                emails.size(), promoted, demoted);
    }
}
