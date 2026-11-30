package com.vitconnect.user;

/**
 * What an account is allowed to do. Admins are exactly the emails listed in the ADMIN_EMAILS setting
 * (see AdminRoleSync); nobody can make themselves an admin through the API.
 */
public enum Role {
    STUDENT,
    ADMIN
}
