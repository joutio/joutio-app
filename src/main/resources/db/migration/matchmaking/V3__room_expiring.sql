create index room_expiring on room (expires_at) where status = 'WAITING_PLAYERS';
