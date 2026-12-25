create table visit (id uuid primary key, player uuid not null unique, last_seen_at timestamptz not null, version bigint not null);
