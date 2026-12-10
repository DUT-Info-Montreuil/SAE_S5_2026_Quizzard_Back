# Réf dev Quizzard sur Azure — procédure complète

Installation réelle de la réf dev sur une VM Azure for Students. Complète `REF-DEV.md` (qui reste la référence
pour le fonctionnement, les règles et les opérations courantes).

| Élément | Valeur |
|---|---|
| Abonnement | Azure for Students (`04c21f1d-5646-4aa8-af9d-3fc61fb45ebb`) |
| Groupe de ressources | `vm-quizzard-ref_group` |
| VM | `vm-quizzard-ref` — Standard_B2als_v2 (2 vCPU, 4 Go), Ubuntu 24.04, Spain Central |
| IP publique | `vm-quizzard-ref-ip` — 158.158.2.3 (statique) |
| Domaine | `quizzard-ref-sae.spaincentral.cloudapp.azure.com` |
| Utilisateur admin | `azureuser` (clé SSH ed25519 du poste de l'administrateur) |
| Coût | environ 40 $/mois → crédit de 100 $ épuisé en 2 mois et demi environ en continu |

Où taper les commandes :

| Endroit | Invite |
|---|---|
| Cloud Shell (portail Azure, icône `>_`, Bash) | `teddy [ ~ ]$` |
| Poste de l'administrateur (PowerShell ou Terminal) | `PS C:\...>` ou `~$` |
| VM (après `ssh azureuser@...`) | `azureuser@vm-quizzard-ref:~$` |

---

## A. Cloud Shell — configuration Azure (fait le 08/12/2026)

Toujours commencer une session Cloud Shell par la sélection de l'abonnement :

```bash
az account set --subscription 04c21f1d-5646-4aa8-af9d-3fc61fb45ebb
```

Pare-feu Azure (NSG) : ports 22, 80, 443 ouverts :

```bash
az network nsg rule list -g vm-quizzard-ref_group --nsg-name vm-quizzard-ref-nsg \
  --query "[].{nom:name, ports:destinationPortRange, acces:access}" -o table
```

Nom de domaine gratuit :

```bash
az network public-ip update -g vm-quizzard-ref_group -n vm-quizzard-ref-ip \
  --dns-name quizzard-ref-sae --query dnsSettings.fqdn -o tsv
```

Disque en SSD Standard (le HDD `Standard_LRS` est trop lent pour Docker + PostgreSQL) :

```bash
DISQUE=$(az disk list -g vm-quizzard-ref_group --query "[0].name" -o tsv)
az vm deallocate -g vm-quizzard-ref_group -n vm-quizzard-ref
az disk update -g vm-quizzard-ref_group -n "$DISQUE" --sku StandardSSD_LRS --query sku.name -o tsv
az vm start -g vm-quizzard-ref_group -n vm-quizzard-ref
```

## B. Poste — envoyer les fichiers de la réf sur la VM

Depuis le dossier `back` du kit (ou la racine du dépôt back) :

```bash
scp -r deploy/ref-dev azureuser@quizzard-ref-sae.spaincentral.cloudapp.azure.com:/tmp/
```

## C. Poste — entrer dans la VM

```bash
ssh azureuser@quizzard-ref-sae.spaincentral.cloudapp.azure.com
```

## D. VM — installer la réf

Préparation du système (Docker, pare-feu, fail2ban, swap, utilisateur `deploy`) :

```bash
sudo bash /tmp/ref-dev/setup-vps.sh
```

Fichiers de la réf :

```bash
sudo cp /tmp/ref-dev/compose.ref.yaml /tmp/ref-dev/Caddyfile /tmp/ref-dev/deploy.sh /tmp/ref-dev/deploy-ssh.sh /tmp/ref-dev/.env.example /opt/quizzard-ref/
sudo chown -R deploy:deploy /opt/quizzard-ref
sudo chmod +x /opt/quizzard-ref/*.sh
sudo -u deploy cp /opt/quizzard-ref/.env.example /opt/quizzard-ref/.env
```

Hash du mot de passe d'accès de l'équipe (copier la ligne `$2a$...`) :

```bash
sudo docker run --rm caddy:2 caddy hash-password --plaintext 'mot-de-passe-de-l-equipe'
```

Remplir `.env` (nano : Ctrl+O, Entrée pour enregistrer ; Ctrl+X pour quitter) :

```bash
sudo -u deploy nano /opt/quizzard-ref/.env
```

```text
REF_DOMAIN=quizzard-ref-sae.spaincentral.cloudapp.azure.com
REF_AUTH_HASH='$2a$14$...hash...'
DB_PASSWORD=un-mot-de-passe-long-et-aleatoire
```

Vérification :

```bash
sudo grep -E "REF_DOMAIN|REF_AUTH_USER" /opt/quizzard-ref/.env
sudo docker --version
sudo ufw status
```

## E. Accès aux images GHCR

Sur github.com : avatar > Settings > Developer settings > Personal access tokens > Tokens (classic) >
Generate new token (classic), droit **`read:packages` uniquement**, expiration à la fin de la SAÉ. Puis, dans la VM :

```bash
sudo -u deploy sh -c 'echo "<JETON>" | docker login ghcr.io -u <identifiant-github> --password-stdin'
```

Alternative sans jeton : après le premier build, rendre publics les packages `quizzard-back` et `quizzard-front`
(page du package > Package settings > Change visibility).

## F. Clé SSH de la CI (commande forcée)

Sur le poste, dans un dossier hors de tout dépôt Git. Appuyer deux fois sur Entrée quand une phrase de passe est
demandée (la CI ne peut pas en saisir) :

```bash
ssh-keygen -t ed25519 -C quizzard-ci -f quizzard-ci
```

Envoyer la clé publique sur la VM :

```bash
scp quizzard-ci.pub azureuser@quizzard-ref-sae.spaincentral.cloudapp.azure.com:/tmp/
```

Dans la VM, l'enregistrer pour l'utilisateur `deploy`, limitée à `deploy-ssh.sh` :

```bash
echo "command=\"/opt/quizzard-ref/deploy-ssh.sh\",restrict $(cat /tmp/quizzard-ci.pub)" | sudo tee -a /home/deploy/.ssh/authorized_keys
sudo chown deploy:deploy /home/deploy/.ssh/authorized_keys
sudo chmod 600 /home/deploy/.ssh/authorized_keys
rm /tmp/quizzard-ci.pub
```

Sur le poste, test (doit répondre « Commande refusée », ce qui prouve que la restriction fonctionne) :

```bash
ssh -i quizzard-ci deploy@quizzard-ref-sae.spaincentral.cloudapp.azure.com "ls"
```

Empreinte du serveur, pour le secret `REF_SSH_KNOWN_HOSTS` :

```bash
ssh-keyscan -t ed25519 quizzard-ref-sae.spaincentral.cloudapp.azure.com
```

Copier la clé privée dans le presse-papiers, pour le secret `REF_SSH_KEY` :

```powershell
Get-Content .\quizzard-ci -Raw | Set-Clipboard
```

(Linux : `cat quizzard-ci` puis copier ; macOS : `pbcopy < quizzard-ci`.)

## G. Secrets GitHub

Dans **chaque** dépôt (back et front) : Settings > Secrets and variables > Actions > New repository secret.

| Secret | Valeur | Dépôts |
|---|---|---|
| `REF_HOST` | `quizzard-ref-sae.spaincentral.cloudapp.azure.com` | back + front |
| `REF_SSH_KEY` | contenu complet du fichier `quizzard-ci` (lignes BEGIN/END comprises) | back + front |
| `REF_SSH_KNOWN_HOSTS` | ligne renvoyée par `ssh-keyscan` | back + front |
| `REF_DOMAIN` | `quizzard-ref-sae.spaincentral.cloudapp.azure.com` | back (sonde) |
| `DISCORD_WEBHOOK` | facultatif | back (sonde) |

Puis Settings > Environments > New environment > `reference-dev` (dans chaque dépôt), et
Settings > Code security : Dependabot alerts, Dependabot security updates, Code scanning.

Une fois les secrets saisis, **supprimer `quizzard-ci` et `quizzard-ci.pub` du poste**.

## H. Ajouter le kit aux dépôts

Dépôt back : copier à la racine le contenu du dossier `back/` du kit (`Dockerfile`, `.dockerignore`, `.github/`,
`deploy/`). Dépôt front : copier le contenu du dossier `front/` (`Dockerfile`, `.dockerignore`, `.github/`,
`deploy/`). Puis, dans chaque dépôt :

```bash
git checkout develop
git pull
git checkout -b feature/ref-dev
git add Dockerfile .dockerignore .github deploy
git commit -m "CHORE: environnement de référence dev (Docker, CI/CD, déploiement)"
git push -u origin feature/ref-dev
```

Ouvrir une pull request `feature/ref-dev` → `develop`. La CI de vérification tourne sur la PR ; après la fusion,
l'image est construite, scannée, publiée puis déployée sur la VM.

## I. Vérifier

- Onglet Actions de chaque dépôt : « Réf dev (back) » et « Réf dev (front) » en vert.
- Navigateur : `https://quizzard-ref-sae.spaincentral.cloudapp.azure.com` → mot de passe demandé, puis Quizzard.
- Sans mot de passe : `https://quizzard-ref-sae.spaincentral.cloudapp.azure.com/actuator/health` → `{"status":"UP"}`.
- Dans la VM :

```bash
cd /opt/quizzard-ref && cat deploy.log && sudo docker compose -f compose.ref.yaml ps
```

## J. Gestion du crédit

Solde : `microsoftazuresponsorships.com` (chaque semaine). Pendant les vacances, désallouer la VM (seuls le disque et
l'IP restent facturés) et désactiver le workflow « Sonde réf dev » :

```bash
az vm deallocate -g vm-quizzard-ref_group -n vm-quizzard-ref
```

```bash
az vm start -g vm-quizzard-ref_group -n vm-quizzard-ref
```

Fin de la SAÉ — tout supprimer (VM, disque, IP, réseau) :

```bash
az group delete --name vm-quizzard-ref_group --yes
```
