#!/usr/bin/env bash
# Seule commande que la clé SSH de la CI a le droit d'exécuter (option command= dans authorized_keys).
# La CI envoie « back develop-a1b2c3d » ou « front develop-a1b2c3d » ; tout le reste est refusé.
# Même si la clé fuite, elle ne permet que de déployer une image déjà publiée par la CI.
set -euo pipefail

DEMANDE="${SSH_ORIGINAL_COMMAND:-}"

if [[ ! "$DEMANDE" =~ ^(back|front)\ develop-[0-9a-f]{7}$ ]]; then
  echo "Commande refusée : « ${DEMANDE} »" >&2
  exit 1
fi

read -r COMPOSANT VERSION <<< "$DEMANDE"
exec /opt/quizzard-ref/deploy.sh "$COMPOSANT" "$VERSION"
