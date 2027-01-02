# Environnement de référence DEV — Quizzard

Mise en œuvre de l'environnement de référence dev décrit dans le cours S05.R5.08 « Gestion du versionning »
(J. Marcinkowski), pour les deux composants de Quizzard : le back (Spring Boot) et le front (React).
Hébergement : un VPS loué par un membre de l'équipe — actuellement une VM Azure, voir `AZURE.md` pour la procédure exacte.

## 1. Rôle

Chaque membre développe et teste sur son poste (workspace / localhost). Le front et le back sont deux composants
développés en parallèle par des personnes différentes : leur bon fonctionnement **ensemble** se vérifie sur un serveur
commun, l'environnement de référence dev. On n'y installe que des versions **stables** : celles qui sont fusionnées
dans `develop` après relecture et dont les tests passent.

> Ce qui tourne sur la réf dev = le dernier `develop` du back + le dernier `develop` du front. Toujours.

## 2. Les environnements de Quizzard

| Environnement | Où | Branche | Version | Utilisé par |
|---|---|---|---|---|
| Workspace / localhost | poste du développeur | branche de travail | `0.0.1-SNAPSHOT` | le développeur seul |
| **Référence dev** | VPS, `https://<domaine>` | `develop` | `develop-<commit>` | toute l'équipe |
| Recette | à définir (VPS ou IUT) | `release/x.y.z` | `x.y.z` candidate | équipe qualité, enseignants |
| Production | serveur de l'IUT | `main` + tag `vx.y.z` | `x.y.z` | enseignants et étudiants |

Ce dossier ne met en place que la réf dev. La recette pourra réutiliser `compose.ref.yaml` avec un autre `.env`
(autre domaine, autre base) et les images taguées `x.y.z`.

## 3. Architecture

```text
Internet ──443──> caddy (HTTPS Let's Encrypt + mot de passe)
                    │
                    ▼
                  front (nginx) ──┬── /                   fichiers React (dist/)
                                  ├── /api/**            ─┐
                                  ├── /ws  (STOMP)       ─┼──> back (Spring Boot) ──> postgres 18
                                  └── /actuator/health   ─┘         │
                                                           volume « stockage » (PDF importés)
```

- **Seul Caddy est exposé** (ports 80 et 443). Front, back et PostgreSQL n'ont aucun port publié.
- **HTTPS automatique** : Caddy obtient et renouvelle le certificat tout seul, à condition que le domaine pointe
  vers l'IP du VPS.
- **Mot de passe d'accès** (HTTP Basic) sur toute la réf : un VPS est joignable par n'importe qui, la réf ne doit
  l'être que par l'équipe. Seule exception : `/actuator/health`, pour la sonde externe (§9) ; sans authentification,
  Spring Boot n'y renvoie que `UP` ou `DOWN`.
- **Logs limités** : 5 fichiers de 10 Mo par conteneur (compose + `/etc/docker/daemon.json`), le disque ne peut pas
  se remplir de logs.
- **Une seule origine** pour le navigateur : le front est compilé avec `VITE_API_URL` vide, donc l'API est appelée
  en chemins relatifs et `/ws` est déduit de l'adresse de la page. Pas de CORS entre front et back.
- **Volumes** : `donnees` (base) et `stockage` (PDF). Ils survivent aux déploiements, pas à `--reset-db`.

## 4. Chaîne de déploiement

```text
Pull request -> develop        CI : tests (back : ./mvnw verify / front : lint + vitest + build)
        │ relue + CI verte, fusionnée
        ▼
push sur develop               CI : tests à nouveau
        ▼
image Docker                   construite en local sur GitHub, pas encore publiée
        ▼
scan Trivy                     rapport HIGH/CRITICAL -> onglet Security du dépôt
                               faille CRITICAL corrigeable -> arrêt, rien n'est publié ni déployé
        ▼
publication                    ghcr.io/dut-info-montreuil/quizzard-back:develop-a1b2c3d (ou quizzard-front)
        ▼
SSH vers le VPS                clé de la CI limitée à : deploy-ssh.sh "back develop-a1b2c3d"
        ▼
deploy.sh                      pull de l'image, redémarrage du composant
        ▼
contrôle de santé              /actuator/health doit répondre UP en moins de 3 min
        ├── OK    : nouvelle version en ligne, ligne ajoutée à deploy.log
        └── échec : l'ancienne version est remise en ligne, la CI passe au rouge
```

Le dernier point garantit la règle du cours : la réf reste **stable** même si une version fusionnée ne démarre pas
(migration Flyway en erreur, variable manquante…).

La clé SSH de la CI est enregistrée avec une **commande forcée** : elle ne peut lancer que `deploy-ssh.sh`, qui
n'accepte que `back|front develop-<7 caractères hexadécimaux>`. Une fuite de la clé ne donne pas de shell sur le VPS.

## 5. Règles d'équipe

1. Toute fonctionnalité passe par une pull request vers **`develop`** (CONTRIBUTING.md §6), jamais par un push direct.
2. La PR n'est fusionnée qu'avec une relecture approuvée **et** la CI verte.
3. Personne ne modifie le serveur à la main : toute mise à jour passe par la CI ou par `deploy.sh`.
4. Une fonctionnalité non terminée reste sur sa branche : elle n'altère pas la réf.
5. Un bug trouvé sur la réf se signale dans Jira avec la version (`/version.txt` pour le front, `deploy.log`
   pour le back) : on retrouve le commit exact.
6. Un correctif urgent (`FIX/...`) suit le même chemin : PR vers `develop`, puis la réf se met à jour toute seule.
7. **Aucune donnée réelle** (vrais noms d'étudiants, vrais résultats) sur la réf : le VPS est hors de l'IUT.

## 6. Décision à prendre : `SECURITE_OUVERTE` sur la réf

`docs/ARCHITECTURE.md` interdit `SECURITE_OUVERTE=true` « sur le serveur ». Depuis l'UC1, les routes enseignant
s'utilisent sans cette option : déclarer un compte dans `COMPTES_PROVISOIRES` (`.env`, format dans `.env.example`),
puis redémarrer le back.

Proposition à valider par l'équipe (et l'enseignant) :

- `false` par défaut (valeur de `.env.example`) ;
- `true` **uniquement sur la réf dev**, acceptable parce que le mot de passe de Caddy protège toute la réf :
  seuls les membres de l'équipe atteignent les routes ouvertes ;
- jamais sur la recette ni la production ;
- retour à `false` dès qu'une version avec l'UC1 est déployée et que `COMPTES_PROVISOIRES` est rempli.

Les profils de démonstration (`demo-uc2,demo-uc7` dans `SPRING_PROFILES_ACTIVE`) recréent à chaque démarrage un
enseignant, un cours et le quiz `910000`. Ils forment le jeu de données de référence commun. Pour les utiliser sans
`SECURITE_OUVERTE`, déclarer dans `COMPTES_PROVISOIRES` un compte dont l'identifiant est celui de l'enseignant de
démonstration : `demo.import` (`demo-uc2`) ou `demo.lancement` (`demo-uc7`).

## 7. Installation (une fois)

### a) Choisir le VPS

| Critère | Minimum | Conseillé | Pourquoi |
|---|---|---|---|
| Processeur | 2 vCPU | 2 vCPU | Spring Boot au démarrage ; les builds se font sur GitHub, pas sur le VPS |
| Mémoire | 2 Go (+ swap) | 4 Go | JVM + PostgreSQL + nginx + Caddy ; à 2 Go, le démarrage du back est lent |
| Disque | 20 Go SSD | 40 Go SSD | Images Docker, base, PDF importés |
| Système | Debian 12 ou Ubuntu 24.04 LTS | idem | Testé par `setup-vps.sh` |
| Réseau | IPv4 publique | IPv4 publique | Certificat Let's Encrypt, accès depuis les réseaux qui n'ont pas d'IPv6 |
| Localisation | Union européenne | France | Données personnelles éventuelles (RGPD), latence |

### b) Nom de domaine

Caddy a besoin d'un nom de domaine pour le certificat HTTPS. Créer un enregistrement DNS **A** vers l'IP du VPS :
un sous-domaine d'un domaine existant (`quizzard-ref.mondomaine.fr`) ou un sous-domaine gratuit (DuckDNS, par exemple).

### c) Préparer le VPS

Depuis son poste, installer sa clé SSH sur le VPS (le fournisseur la demande souvent à la création), se connecter,
puis copier et lancer le script :

```bash
scp -r deploy/ref-dev <admin>@<ip-du-vps>:/tmp/
```

```bash
ssh <admin>@<ip-du-vps>
```

```bash
sudo bash /tmp/ref-dev/setup-vps.sh
```

Puis installer les fichiers de la réf :

```bash
sudo cp /tmp/ref-dev/compose.ref.yaml /tmp/ref-dev/Caddyfile /tmp/ref-dev/deploy.sh /tmp/ref-dev/deploy-ssh.sh /tmp/ref-dev/.env.example /opt/quizzard-ref/
```

```bash
sudo chown -R deploy:deploy /opt/quizzard-ref && sudo chmod +x /opt/quizzard-ref/*.sh
```

### d) Configurer `.env`

```bash
sudo -u deploy cp /opt/quizzard-ref/.env.example /opt/quizzard-ref/.env
```

Générer le hash du mot de passe d'accès :

```bash
sudo docker run --rm caddy:2 caddy hash-password --plaintext 'mot-de-passe-de-l-equipe'
```

Éditer `/opt/quizzard-ref/.env` : `REF_DOMAIN`, `REF_AUTH_HASH` (entre apostrophes), `DB_PASSWORD`, choix du §6.

```bash
sudo -u deploy nano /opt/quizzard-ref/.env
```

### e) Accès aux images

Les images sont publiées par la CI dans les Packages de l'organisation `DUT-Info-Montreuil`. Au choix :

- rendre les deux packages publics (page du package > Package settings > Change visibility) ;
- ou connecter l'utilisateur `deploy` avec un jeton GitHub personnel (droit `read:packages` seulement) :

```bash
sudo -u deploy sh -c 'echo "<JETON>" | docker login ghcr.io -u <identifiant-github> --password-stdin'
```

### f) Clé SSH de la CI

Sur son poste, générer une clé dédiée (sans phrase de passe : la CI ne peut pas la saisir) :

```bash
ssh-keygen -t ed25519 -N "" -C quizzard-ci -f quizzard-ci
```

Sur le VPS, ajouter la clé **publique** avec la commande forcée, sur une seule ligne :

```bash
echo "command=\"/opt/quizzard-ref/deploy-ssh.sh\",restrict $(cat quizzard-ci.pub)" | ssh <admin>@<ip-du-vps> "sudo tee -a /home/deploy/.ssh/authorized_keys"
```

```bash
ssh <admin>@<ip-du-vps> "sudo chown deploy:deploy /home/deploy/.ssh/authorized_keys && sudo chmod 600 /home/deploy/.ssh/authorized_keys"
```

Récupérer l'empreinte du VPS (protège la CI contre un faux serveur) :

```bash
ssh-keyscan -t ed25519 <ip-du-vps>
```

### g) Secrets GitHub

Dans **chaque** dépôt (back et front) : Settings > Secrets and variables > Actions > New repository secret.
Si un membre est administrateur de l'organisation, des secrets d'organisation évitent de les saisir deux fois.

| Secret | Valeur |
|---|---|
| `REF_HOST` | IP ou domaine du VPS |
| `REF_SSH_KEY` | contenu du fichier `quizzard-ci` (clé **privée**) |
| `REF_SSH_KNOWN_HOSTS` | ligne renvoyée par `ssh-keyscan` |
| `REF_DOMAIN` | domaine de la réf, sans `https://` (dépôt **back** seulement, pour la sonde) |
| `DISCORD_WEBHOOK` | facultatif, dépôt back : URL du webhook d'un salon Discord de l'équipe pour les alertes |

Puis Settings > Environments > New environment `reference-dev` (historique des déploiements ; on peut y limiter
le déploiement à la branche `develop`). Supprimer ensuite la clé privée de son poste : elle n'est utile qu'à la CI.

### h) Sécurité du code (dans chaque dépôt)

Settings > Code security : activer **Dependabot alerts**, **Dependabot security updates** et **Code scanning**
(les rapports Trivy y arrivent). Les fichiers `.github/dependabot.yml` sont déjà en place.

### i) Premier démarrage

Onglet Actions de chaque dépôt > « Réf dev (back) » puis « Réf dev (front) » > Run workflow sur `develop`.
Le premier démarrage de Caddy obtient le certificat : `https://<domaine>` demande ensuite le mot de passe.

## 8. Opérations courantes (sur le VPS)

```bash
cd /opt/quizzard-ref
```

| Besoin | Commande |
|---|---|
| Versions en ligne | `grep VERSION .env` |
| Historique des déploiements | `cat deploy.log` |
| Revenir à une version précédente | `sudo -u deploy ./deploy.sh back develop-<commit>` (ou `front`) |
| Base et PDF propres | `sudo -u deploy ./deploy.sh --reset-db` |
| Logs du back (JSON Lines) | `sudo docker compose -f compose.ref.yaml logs -f back` |
| Logs de Caddy (certificat, accès) | `sudo docker compose -f compose.ref.yaml logs -f caddy` |
| État des conteneurs | `sudo docker compose -f compose.ref.yaml ps` |
| Version du front, depuis un navigateur | `https://<domaine>/version.txt` |
| Place prise par les logs | `sudo du -sh /var/lib/docker/containers` |
| Failles connues des images | onglet Security > Code scanning de chaque dépôt |
| Historique de disponibilité | onglet Actions > « Sonde réf dev » (dépôt back) |

## 9. Supervision et sécurité de la chaîne

| Outil | Ce qu'il fait | Où le voir |
|---|---|---|
| Sonde (`.github/workflows/sonde-ref.yml`) | Toutes les 15 min depuis GitHub : `/actuator/health` doit répondre `UP` (3 essais), certificat valide encore 14 jours au moins | Actions > « Sonde réf dev » ; e-mail de GitHub et Discord en cas d'échec |
| Trivy (CI) | Scanne chaque image avant publication ; bloque sur une faille CRITICAL qui a un correctif | Security > Code scanning ; job « publier » en rouge |
| Dependabot | PR hebdomadaires vers `develop` : Maven / npm, images Docker, actions GitHub | Pull requests préfixées `CHORE` |
| Rotation des logs | 50 Mo au plus par conteneur | `docker compose logs` |

Si Trivy bloque : lire le rapport (onglet Security), mettre à jour la dépendance ou l'image de base concernée
(souvent la PR de Dependabot suffit), et ne contourner la barrière qu'en dernier recours, en notant pourquoi dans
la PR. Une sonde externe plus fréquente (UptimeRobot, Better Stack…) peut compléter celle de GitHub, qui peut
prendre quelques minutes de retard.

## 10. Limites connues

- **LDAP de l'IUT** : l'annuaire n'est en principe pas joignable depuis Internet. La connexion LDAP (UC1 phase 2,
  quiz notés) ne sera pas testable sur le VPS ; seuls les comptes locaux le seront. À vérifier avec l'IUT.
- **Téléphones des étudiants** : le mot de passe de Caddy s'applique aussi à eux. Pour une démonstration avec de
  vrais téléphones, donner le mot de passe aux participants, ou le changer après la séance.
- **Une instance du back** : le broker STOMP est en mémoire (ARCHITECTURE §4), un redémarrage du back coupe les
  séances en cours. Éviter de fusionner pendant un test de séance.
- **Retour arrière et Flyway** : une version qui a appliqué une migration puis échoue laisse le nouveau schéma en
  place ; l'ancienne version peut alors refuser de démarrer (Hibernate en `validate`). Règle à suivre : migrations
  « expand/contract » (on ajoute d'abord, on supprime dans une version ultérieure).
- **Sauvegarde** : aucune sur la réf (données de test). Elle sera exigée en production (ARCHITECTURE §7).
- **Propriété du VPS** : il est au nom d'un membre de l'équipe. Garder cette procédure à jour pour qu'un autre
  membre puisse tout réinstaller, et prévoir la fin de l'abonnement après la SAÉ.
