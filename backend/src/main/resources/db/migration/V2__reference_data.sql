-- =====================================================================================
-- V2: reference data – permissions, the five roles and the supported sports.
-- No user accounts are created here; the first System Administrator is created at start-up
-- from the STMS_ADMIN_EMAIL / STMS_ADMIN_PASSWORD environment variables (AdminBootstrap).
-- =====================================================================================

INSERT INTO permissions (name, description) VALUES
 ('REGISTER_FOR_TOURNAMENT', 'Register individually or register a team in a tournament'),
 ('MANAGE_TEAMS',            'Create teams, invite players and manage team membership'),
 ('CREATE_TOURNAMENT',       'Create and configure tournaments'),
 ('MANAGE_TOURNAMENTS',      'Manage own tournaments: registrations, team formation, venues, fixtures, schedule, matches, announcements'),
 ('MANAGE_VENUES',           'Add, update and change the availability of venues'),
 ('UPDATE_MATCH_STATUS',     'Change the status of an assigned match'),
 ('SUBMIT_RESULTS',          'Submit the result of an assigned match'),
 ('CORRECT_RESULTS',         'Correct an existing match result'),
 ('MANAGE_UNIVERSITY',       'Manage the faculties, affiliated participants and administrators of the administered university'),
 ('MANAGE_UNIVERSITIES',     'Register, update and remove any university'),
 ('MANAGE_SPORTS',           'Manage the supported sports, team sizes and rules'),
 ('MANAGE_USERS',            'Manage user accounts, account status and role assignments'),
 ('MANAGE_ROLES',            'Grant and revoke permissions of roles'),
 ('MANAGE_ALL_TOURNAMENTS',  'Manage any tournament, team, venue and referee on the platform'),
 ('VIEW_STATISTICS',         'View platform statistics'),
 ('GENERATE_REPORTS',        'Generate reports and export them as PDF');

INSERT INTO roles (name, description) VALUES
 ('PLAYER',                   'Registered player; becomes captain of the teams he creates'),
 ('TOURNAMENT_ORGANIZER',     'Creates and runs tournaments'),
 ('REFEREE',                  'Referee / match official'),
 ('UNIVERSITY_ADMINISTRATOR', 'Administers one university, its faculties and affiliated participants'),
 ('SYSTEM_ADMINISTRATOR',     'Administers the whole platform');

-- PLAYER
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.role_id, p.permission_id FROM roles r, permissions p
WHERE r.name = 'PLAYER' AND p.name IN ('REGISTER_FOR_TOURNAMENT', 'MANAGE_TEAMS');

-- TOURNAMENT_ORGANIZER
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.role_id, p.permission_id FROM roles r, permissions p
WHERE r.name = 'TOURNAMENT_ORGANIZER'
  AND p.name IN ('CREATE_TOURNAMENT', 'MANAGE_TOURNAMENTS', 'MANAGE_VENUES', 'UPDATE_MATCH_STATUS', 'CORRECT_RESULTS');

-- REFEREE
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.role_id, p.permission_id FROM roles r, permissions p
WHERE r.name = 'REFEREE' AND p.name IN ('UPDATE_MATCH_STATUS', 'SUBMIT_RESULTS', 'CORRECT_RESULTS');

-- UNIVERSITY_ADMINISTRATOR
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.role_id, p.permission_id FROM roles r, permissions p
WHERE r.name = 'UNIVERSITY_ADMINISTRATOR' AND p.name IN ('MANAGE_UNIVERSITY');

-- SYSTEM_ADMINISTRATOR: every permission
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.role_id, p.permission_id FROM roles r, permissions p
WHERE r.name = 'SYSTEM_ADMINISTRATOR';

-- Supported sports (project description §3). Tennis and Table Tennis exist as singles and doubles.
INSERT INTO sports (name, team_size, rules) VALUES
 ('Football 11-a-side', 11, 'Two halves of 45 minutes. Eleven players per side including a goalkeeper. Win = more goals at full time; knockout ties go to a penalty shoot-out whose winner is recorded with one extra goal.'),
 ('Football 5-a-side',  5,  'Two halves of 20 minutes. Five players per side including a goalkeeper. Rolling substitutions; no slide tackles.'),
 ('Basketball',         5,  'Four quarters of 10 minutes. Five players on court. Overtime periods of 5 minutes until there is a winner.'),
 ('Volleyball',         6,  'Best of five sets to 25 points (fifth set to 15), each set won by two clear points. The score is recorded as sets won.'),
 ('Tennis Singles',     1,  'Best of three sets with tie-break at 6-6. The score is recorded as sets won.'),
 ('Tennis Doubles',     2,  'Best of three sets with tie-break at 6-6; a match tie-break replaces the third set. The score is recorded as sets won.'),
 ('Table Tennis Singles', 1, 'Best of five games to 11 points, won by two clear points. The score is recorded as games won.'),
 ('Table Tennis Doubles', 2, 'Best of five games to 11 points, won by two clear points; partners alternate shots. The score is recorded as games won.');
