-- RAMOBO Phase 3: restrict school membership roles to the supported staff roles.
alter table school_memberships
    add constraint school_memberships_role_code_check
    check (role_code in ('SCHOOL_ADMIN', 'HEADTEACHER', 'TEACHER', 'BURSAR'));
