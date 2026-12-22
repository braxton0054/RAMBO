-- RAMOBO: the platform owner role sits above Super Admin.
alter table users drop constraint users_platform_role_check;
alter table users add constraint users_platform_role_check
    check (platform_role in ('OWNER', 'SUPER_ADMIN', 'PLATFORM_SUPPORT'));
