-- Les renvois d'avant cette colonne n'ont pas été notés : le délai de purge part de la migration.
alter table media_asset add column last_uploaded_at timestamptz;
update media_asset set last_uploaded_at = now();
alter table media_asset alter column last_uploaded_at set not null;
