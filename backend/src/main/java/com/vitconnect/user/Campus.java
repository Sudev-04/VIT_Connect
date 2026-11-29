package com.vitconnect.user;

import java.util.Arrays;
import java.util.List;

/**
 * The VIT campuses and the student email domain each one uses.
 * Vellore and Chennai students share one domain, so sign-up asks for the campus
 * and checks that it matches the email.
 */
public enum Campus {

    VELLORE("VIT Vellore", "vitstudent.ac.in"),
    CHENNAI("VIT Chennai", "vitstudent.ac.in"),
    AP("VIT-AP", "vitapstudent.ac.in"),
    BHOPAL("VIT Bhopal", "vitbhopal.ac.in");

    private final String displayName;
    private final String emailDomain;

    Campus(String displayName, String emailDomain) {
        this.displayName = displayName;
        this.emailDomain = emailDomain;
    }

    public String displayName() {
        return displayName;
    }

    public String emailDomain() {
        return emailDomain;
    }

    /** All campuses whose students use this email domain (empty if it isn't a VIT student domain). */
    public static List<Campus> forDomain(String domain) {
        return Arrays.stream(values()).filter(c -> c.emailDomain.equalsIgnoreCase(domain)).toList();
    }
}
