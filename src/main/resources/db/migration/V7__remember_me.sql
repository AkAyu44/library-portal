-- Lab 10, individual variant 7: persistent remember-me. The table name and columns are the ones
-- JdbcTokenRepositoryImpl reads and writes; Flyway creates it, so setCreateTableOnStartup stays off.
-- One row per remembered browser: series identifies the login, token is replaced on every use.
create table persistent_logins (
    username  varchar(64) not null,
    series    varchar(64) primary key,
    token     varchar(64) not null,
    last_used timestamp   not null
);
