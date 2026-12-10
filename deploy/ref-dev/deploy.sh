#!/usr/bin/env bash
# Déploiement sur l'environnement de référence dev de Quizzard.
#
#   ./deploy.sh back  develop-a1b2c3d   déploie une version du back  (appelé par la CI du dépôt back)
#   ./deploy.sh front develop-9f8e7d6   déploie une version du front (appelé par la CI du dépôt front)
#   ./deploy.sh back  develop-0123abc   même commande pour revenir à une version précédente (voir deploy.log)
#   ./deploy.sh --reset-db              efface base + PDF importés et redémarre (données de démo recréées)
#
# Si la nouvelle version ne répond pas « UP » sur /actuator/health, l'ancienne est remise en ligne
# automatiquement et le script échoue : la CI passe au rouge, la réf reste stable.
set -euo pipefail

cd "$(dirname "$(readlink -f "$0")")"

# Les deux dépôts peuvent déployer en même temps : un seul déploiement à la fois
exec 9> deploy.lock
flock 9

COMPOSE=(docker compose -f compose.ref.yaml --env-file .env)

journaliser() {
  echo "$(date -Iseconds) $*" >> deploy.log
}

attendre_sante() {
  # Jusqu'à 3 minutes : démarrage de Spring + migrations Flyway.
  # La requête part du conteneur front (son nginx relaie vers le back) : toute la chaîne front -> back -> base
  # est vérifiée, sans passer par le mot de passe de Caddy.
  for _ in $(seq 1 60); do
    if "${COMPOSE[@]}" exec -T front wget -qO- http://127.0.0.1/actuator/health 2> /dev/null | grep -q '"UP"'; then
      return 0
    fi
    sleep 3
  done
  return 1
}

if [[ "${1:-}" == "--reset-db" ]]; then
  echo ">> Remise à zéro : base et PDF importés effacés"
  "${COMPOSE[@]}" down -v
  "${COMPOSE[@]}" up -d
  attendre_sante || { echo "!! La réf ne répond pas après la remise à zéro"; exit 1; }
  journaliser "reset-db"
  echo ">> OK"
  exit 0
fi

COMPOSANT="${1:?Usage : ./deploy.sh back|front <version>  ou  ./deploy.sh --reset-db}"
VERSION="${2:?Version manquante (ex. develop-a1b2c3d)}"

case "$COMPOSANT" in
  back)  VARIABLE=BACK_VERSION ;;
  front) VARIABLE=FRONT_VERSION ;;
  *) echo "Composant inconnu : $COMPOSANT (back ou front)"; exit 2 ;;
esac

ANCIENNE=$(grep -E "^${VARIABLE}=" .env | cut -d= -f2-)
echo ">> ${COMPOSANT} : ${ANCIENNE} -> ${VERSION}"

sed -i "s/^${VARIABLE}=.*/${VARIABLE}=${VERSION}/" .env

# pull / up / santé dans un seul test : un échec à n'importe laquelle des trois étapes déclenche le retour arrière
# (sans ça, « set -e » arrêterait le script sur un up -d en erreur, avant le retour arrière)
if "${COMPOSE[@]}" pull "$COMPOSANT" && "${COMPOSE[@]}" up -d && attendre_sante; then
  journaliser "${COMPOSANT} ${VERSION} OK"
  docker image prune -f > /dev/null
  echo ">> OK : ${COMPOSANT} ${VERSION} en ligne"
  "${COMPOSE[@]}" ps
else
  echo "!! ${COMPOSANT} ${VERSION} ne répond pas : retour à ${ANCIENNE}"
  "${COMPOSE[@]}" logs --tail 80 "$COMPOSANT" || true
  sed -i "s/^${VARIABLE}=.*/${VARIABLE}=${ANCIENNE}/" .env
  "${COMPOSE[@]}" up -d || echo "!! Le retour à ${ANCIENNE} a aussi échoué : intervention manuelle nécessaire"
  journaliser "${COMPOSANT} ${VERSION} ECHEC -> retour ${ANCIENNE}"
  exit 1
fi
