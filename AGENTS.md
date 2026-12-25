# AGENTS.md — joutio-app

Le serveur de Joutio : une application Spring Boot en onze modules. Paquet `com.joutio`, base `joutio_app`, port local 8092.

Lire avant de modifier : [architecture](../../docs/serveur/architecture.md), [conventions](../../docs/serveur/conventions.md), et [temps réel](../../docs/serveur/temps-reel.md) si un joueur connecté doit voir le changement. Le contrat des clients est dans [`docs/api`](../../docs/api/README.md).

## Commandes

```bash
mvn verify                            # toute la suite, environ 4 minutes, un seul PostgreSQL et un seul MinIO
mvn test -Dtest=BlockServiceTests     # une classe
make app-up                           # depuis la racine du workspace : Postgres, puis l'application
```

## Où trouver quoi

- **Une règle du jeu** : la javadoc de son agrégat, dans `<module>/aggregate/`. `mvn verify` la reprend dans la fiche du module, avec les événements publiés et écoutés : `target/spring-modulith-docs/module-<module>.adoc`.
- **Ce que lisent les clients** : `target/openapi.json` (web et mobile) et `target/openapi-admin.json` (console), produits par la même commande.
- **Le schéma des modules** : `target/spring-modulith-docs/components.puml`.

## Pièges

- L'envoi d'images a besoin de MinIO, que `make app-up` démarre ; sans lui, `503 storageUnavailable`.
- La liste des modules est écrite dans `target/` à la compilation : après l'ajout d'un module, `mvn clean verify`, sinon sa migration n'est pas jouée (`missing table`).
- IntelliJ compile sans le plugin jMolecules, et l'application ne démarre alors pas. À régler une fois : Settings › Build Tools › Maven › Runner › « Delegate IDE build/run actions to Maven ».
- Une migration `V1` modifiée ne se rejoue pas sur une base existante. Recréer la base locale : `docker compose exec postgres dropdb -U postgres joutio_app`, puis `make app-up`.
- `ddl-auto=validate` : si l'application ne démarre plus, lire le nom de colonne dans le message, puis corriger la migration, jamais l'annotation.
