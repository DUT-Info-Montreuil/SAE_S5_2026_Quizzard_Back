#!/usr/bin/env bash
# Préparation d'un VPS neuf (Debian 12 / Ubuntu 24.04) pour la réf dev de Quizzard.
# À lancer UNE fois, en root ou avec sudo, connecté en SSH PAR CLÉ :
#   sudo bash setup-vps.sh
#
# Ce que fait le script :
#   - mises à jour + mises à jour de sécurité automatiques
#   - Docker Engine + plugin Compose, avec rotation des logs (10 Mo x 5 par conteneur)
#   - pare-feu : seuls SSH (22), HTTP (80) et HTTPS (443) sont ouverts
#   - SSH : connexion par mot de passe désactivée, fail2ban contre les essais en force
#   - fichier d'échange de 2 Go si la machine n'en a pas (la JVM + PostgreSQL sur 2-4 Go de RAM)
#   - utilisateur « deploy » (utilisé par la CI) et dossier /opt/quizzard-ref
set -euo pipefail

if [[ $EUID -ne 0 ]]; then
  echo "À lancer avec sudo." >&2
  exit 1
fi

# Garde-fou : couper les mots de passe SSH sans clé installée = plus aucun accès au VPS
ADMIN="${SUDO_USER:-root}"
ADMIN_HOME=$(getent passwd "$ADMIN" | cut -d: -f6)
if [[ ! -s "$ADMIN_HOME/.ssh/authorized_keys" ]]; then
  echo "Aucune clé SSH dans $ADMIN_HOME/.ssh/authorized_keys : ajoutez la vôtre avant (ssh-copy-id)." >&2
  exit 1
fi

echo ">> Mises à jour"
export DEBIAN_FRONTEND=noninteractive
apt-get update -q
apt-get upgrade -yq
apt-get install -yq ca-certificates curl ufw fail2ban unattended-upgrades
dpkg-reconfigure -f noninteractive unattended-upgrades

echo ">> Docker"
if ! command -v docker > /dev/null; then
  curl -fsSL https://get.docker.com | sh
fi
# Rotation des logs par défaut pour TOUS les conteneurs (compose.ref.yaml le précise aussi service par service)
if [[ ! -f /etc/docker/daemon.json ]]; then
  cat > /etc/docker/daemon.json <<'EOF'
{
  "log-driver": "json-file",
  "log-opts": { "max-size": "10m", "max-file": "5" }
}
EOF
fi
systemctl enable docker
systemctl restart docker

echo ">> Pare-feu"
ufw default deny incoming
ufw default allow outgoing
ufw allow OpenSSH
ufw allow 80/tcp
ufw allow 443/tcp
ufw allow 443/udp
ufw --force enable

echo ">> SSH par clé uniquement"
cat > /etc/ssh/sshd_config.d/10-quizzard.conf <<'EOF'
PasswordAuthentication no
KbdInteractiveAuthentication no
PermitRootLogin prohibit-password
EOF
sshd -t
systemctl reload ssh 2> /dev/null || systemctl reload sshd
systemctl enable --now fail2ban

echo ">> Fichier d'échange"
if ! swapon --show | grep -q .; then
  fallocate -l 2G /swapfile
  chmod 600 /swapfile
  mkswap /swapfile
  swapon /swapfile
  echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

echo ">> Utilisateur deploy"
if ! id deploy > /dev/null 2>&1; then
  useradd -m -s /bin/bash deploy
fi
usermod -aG docker deploy
install -d -m 700 -o deploy -g deploy /home/deploy/.ssh
install -d -o deploy -g deploy /opt/quizzard-ref

cat <<'EOF'

>> VPS prêt. Suite (REF-DEV.md §7) :
   1. copier compose.ref.yaml, Caddyfile, deploy.sh, deploy-ssh.sh, .env.example dans /opt/quizzard-ref
   2. créer /opt/quizzard-ref/.env (domaine, mots de passe)
   3. ajouter la clé de la CI dans /home/deploy/.ssh/authorized_keys avec la commande forcée
EOF
