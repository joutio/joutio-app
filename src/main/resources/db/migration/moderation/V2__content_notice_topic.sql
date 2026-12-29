alter table content_notice add column topic uuid;
update content_notice
set topic = substring(content_url from '(?i)^\s*(?:https?://)?(?:go\.joutio\.com/t|app\.joutio\.com/topics)/([0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12})(?:[/?#].*)?$')::uuid;
create index content_notice_topic on content_notice (topic, status);
