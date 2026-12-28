alter table game add column first_ready boolean not null default true;
alter table game add column second_ready boolean not null default true;
alter table game alter column first_ready drop default;
alter table game alter column second_ready drop default;
