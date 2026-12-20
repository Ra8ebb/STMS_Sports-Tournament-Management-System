package com.stms.control.support;

/**
 * Names of the permissions stored in the {@code permissions} table (V2 migration).
 * Constants only – the permissions themselves are Permission entities granted by Roles.
 */
public final class Permissions {

    public static final String REGISTER_FOR_TOURNAMENT = "REGISTER_FOR_TOURNAMENT";
    public static final String MANAGE_TEAMS = "MANAGE_TEAMS";
    public static final String CREATE_TOURNAMENT = "CREATE_TOURNAMENT";
    public static final String MANAGE_TOURNAMENTS = "MANAGE_TOURNAMENTS";
    public static final String MANAGE_VENUES = "MANAGE_VENUES";
    public static final String UPDATE_MATCH_STATUS = "UPDATE_MATCH_STATUS";
    public static final String SUBMIT_RESULTS = "SUBMIT_RESULTS";
    public static final String CORRECT_RESULTS = "CORRECT_RESULTS";
    public static final String MANAGE_UNIVERSITY = "MANAGE_UNIVERSITY";
    public static final String MANAGE_UNIVERSITIES = "MANAGE_UNIVERSITIES";
    public static final String MANAGE_SPORTS = "MANAGE_SPORTS";
    public static final String MANAGE_USERS = "MANAGE_USERS";
    public static final String MANAGE_ROLES = "MANAGE_ROLES";
    public static final String MANAGE_ALL_TOURNAMENTS = "MANAGE_ALL_TOURNAMENTS";
    public static final String VIEW_STATISTICS = "VIEW_STATISTICS";
    public static final String GENERATE_REPORTS = "GENERATE_REPORTS";

    public static final String ROLE_PLAYER = "PLAYER";
    public static final String ROLE_ORGANIZER = "TOURNAMENT_ORGANIZER";
    public static final String ROLE_REFEREE = "REFEREE";
    public static final String ROLE_UNIVERSITY_ADMIN = "UNIVERSITY_ADMINISTRATOR";
    public static final String ROLE_SYSTEM_ADMIN = "SYSTEM_ADMINISTRATOR";

    private Permissions() {
    }
}
