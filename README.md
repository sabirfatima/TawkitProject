# TawkitProject
Application de bureau (Java Swing) : horaires de prière, Coran, hadiths, dates hégiriennes.
Langues : français, anglais, arabe (droite à gauche). Thèmes clair et sombre.

## Prérequis
Java 21, Maven, PostgreSQL.

## Base de données
```sql
CREATE USER salat_user WITH PASSWORD 'salat_pass';
CREATE DATABASE salat_db OWNER salat_user;
```
```bash
psql -U salat_user -d salat_db -f sql/schema.sql
psql -U salat_user -d salat_db -f sql/data_test.sql
```
Identifiants de connexion : `src/main/resources/config.properties`.

## Lancer
```bash
mvn compile exec:java -Dexec.mainClass=ma.tawkit.Main
mvn test
```
Compte de test : `admin` / `Admin@123` (SUPER_ADMIN). Après 5 échecs, le compte est bloqué 5 minutes.

## Structure
- `config`, `database` : lecture de la configuration, pool HikariCP
- `model`, `dao` : 12 modèles et leurs DAO (lire tout, par id, ajouter, modifier, supprimer)
- `auth` : BCrypt, rôles, session, connexion avec blocage, journal d'audit
- `i18n` : textes par clé (`messages`, `admin`, `user` en fr / en / ar)
- `utils` : dates hégiriennes, formats d'heure, validation
- `ui` : thème, fenêtre et panneau de base, `LoginDialog`, écran d'accueil
