alter table round add column intro_at timestamptz;
alter table round drop column next_round_at;
alter table game drop column first_round_at;
