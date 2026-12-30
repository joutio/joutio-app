-- La forme comparable des noms du sujet joué, comme SearchText l'écrit : sans accents ni casse.
alter table game add column topic_search text;
update game set topic_search = coalesce((
    select string_agg(btrim(lower(regexp_replace(normalize(name, NFD), '[' || chr(768) || '-' || chr(879) || ']', '', 'g'))), ' ')
    from game_topic_names where game_id = game.id), '');
alter table game alter column topic_search set not null;
