<h1 align="center">Deck</h1>

<p align="center">Transforme un vieux téléphone Android en Stream Deck pour ton PC Windows, relié en USB.</p>

<p align="center">
<a href="https://github.com/scalariapp-byte/mes-applis/raw/main/pc-et-materiel/stream-deck/Deck-0.33.apk"><img src="../../docs/readme/bouton-android.svg" width="440" alt="Télécharger pour Android"></a>
</p>

<p align="center"><sub>Gratuit · Android 8 ou plus · Windows 10 et 11</sub></p>

<p align="center">
<a href="https://scalariapp-byte.github.io/tuto-vieux-telephone-stream-deck.html"><img src="../../docs/readme/bouton-tuto.svg" width="440" alt="Voir le tuto"></a>
</p>

<p align="center">
<a href="https://discord.gg/JAg7dEp3c"><img src="../../docs/readme/bouton-discord.svg" width="440" alt="Rejoindre le Discord"></a>
</p>

<br>

<p align="center">
<img src="../../docs/readme/deck.webp" width="820" alt="Deck">
</p>

<h3 align="center">Ton PC au bout du doigt</h3>

<p align="center">Lance tes jeux, tes applis et tes raccourcis clavier. Le téléphone affiche aussi les performances du PC.</p>

<p align="center"><sub>Aperçu dessiné, avec des données d'exemple · <a href="../../docs/readme/CREDITS.md">Crédits</a></sub></p>

<br>

<h3 align="center">Par câble, sans Wi-Fi</h3>

<p align="center">Tout passe par l'USB. Le Deck se reconnecte seul dès que le PC ou le téléphone s'allume.</p>

## Ce qu'il faut

### Sur le PC (obligatoire)

- **Windows 10 ou 11.** PowerShell est déjà inclus dans Windows.
- **ADB**, les outils Android de Google. Il est installé avec [Android Studio](https://developer.android.com/studio). Le serveur le cherche ici :
  `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`
  Si ton ADB est ailleurs, change le chemin à la ligne `$Adb = ...` au début de `pc/deck-serveur.ps1`.
- **Un câble USB** qui transmet les données, pas seulement la charge.

### Sur le PC (facultatif)

- **[LibreHardwareMonitor](https://github.com/LibreHardwareMonitor/LibreHardwareMonitor)** : Températures et détails des composants. Lance-le **en administrateur** et active son serveur web (Options > Remote Web Server) sur le port **8085**.
- **AMD Software Adrenalin** : Compteur de FPS en jeu (il utilise le PresentMon d'AMD). Ne marche pour l'instant qu'avec une carte graphique AMD.
- **Google Chrome** : Bouton qui affiche et ouvre les profils Chrome.

Sans ces programmes, le reste du Deck marche quand même.

### Sur le téléphone

- **Android 8 ou plus récent.**
- **Débogage USB** activé. Pour l'activer : Paramètres > À propos du téléphone, puis appuie 7 fois sur « Numéro de build ». Va ensuite dans Options pour les développeurs > Débogage USB.
- Sur un Xiaomi, active aussi **« Installer via USB »** dans les mêmes options.

## Installer

<p align="center">
<a href="https://github.com/scalariapp-byte/mes-applis/raw/main/pc-et-materiel/stream-deck/Deck-0.33.apk"><img src="../../docs/readme/bouton-android.svg" width="440" alt="Télécharger pour Android"></a>
</p>

### 1. Installer l'appli sur le téléphone

Télécharge [Deck-0.33.apk](https://github.com/scalariapp-byte/mes-applis/raw/main/pc-et-materiel/stream-deck/Deck-0.33.apk) depuis le téléphone, ouvre-le et autorise l'installation.

<details>
<summary>Ou la compiler toi-même</summary>

Ouvre ce dossier dans Android Studio et lance l'appli sur le téléphone branché, ou utilise la ligne de commande :

```bat
gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

</details>

Appuie ensuite sur le bouton Accueil du téléphone et choisis **Deck** comme écran d'accueil, « Toujours ».

### 2. Lancer le serveur sur le PC

[Télécharge ce dépôt en ZIP](https://github.com/scalariapp-byte/mes-applis/archive/refs/heads/main.zip), décompresse-le et ouvre `pc-et-materiel/stream-deck`.

Double-clique sur `pc/Lancer Deck.cmd`. Le serveur démarre en arrière-plan, sans fenêtre.

Au premier lancement, il crée `pc/deck.json` avec les raccourcis de ton Bureau.

### 3. Le lancer au démarrage de Windows (conseillé)

`pc/deck-gardien.ps1` lance le serveur et le relance tout seul s'il s'arrête. Pour qu'il démarre avec Windows :

1. Appuie sur `Win + R`, tape `shell:startup` puis Entrée.
2. Dans ce dossier, crée un raccourci avec cette cible (remplace le chemin par le tien) :

```
powershell.exe -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File "C:\chemin\vers\deck\pc\deck-gardien.ps1"
```

## Utilisation

Au premier lancement, l'appli affiche des explications en 4 étapes. Pour les revoir, fais un appui long sur le logo, puis choisis « Revoir les explications ».

### Raccourcis cachés du logo

Le **logo aux 6 carrés**, en haut à gauche de l'écran (au-dessus des catégories), donne accès aux pages cachées :

- **1 appui** : **Performances du PC** : CPU, GPU, RAM, mémoire vidéo, réseau, ping, FPS. Appuie sur une case pour voir ses détails et sa courbe.
- **2 appuis rapides** : **Composants du PC** : carte graphique, processeur, mémoire, carte mère, disques, réseau, système.
- **3 appuis rapides** : **Ajouter ou retirer des apps** : la liste des apps du PC. Appuie sur une app pour l'ajouter au Deck, rappuie pour la retirer.
- **1 appui depuis une de ces pages** : Retour aux boutons
- **Appui long** : Menu : revoir les explications, recharger les boutons, paramètres du téléphone, changer d'écran d'accueil

Le Deck est en plein écran : la barre du haut est cachée. Pour les notifications et la luminosité, glisse du haut de l'écran vers le bas. La barre revient un moment, puis se cache toute seule.

Les apps ne se retirent que depuis la page « Ajouter » (3 appuis).

### Boutons

- **Appui sur un bouton** : Lance l'app au moment où tu retires le doigt
- **Rappui sur une app ouverte (pastille verte)** : Ferme l'app. Si du travail n'est pas enregistré, l'app te le demande sur le PC.
- **Appui long sur un bouton** : Mode édition : glisse les boutons pour les ranger, puis appuie sur « Terminé »

## Problèmes fréquents

- **Le téléphone affiche « PC déconnecté ».** Vérifie que le serveur tourne et que `adb devices` montre le téléphone avec l'état `device`. Si le téléphone affiche une fenêtre « Autoriser le débogage USB ? », accepte-la.
- **Pas de températures.** LibreHardwareMonitor doit tourner en administrateur avec le serveur web sur le port 8085.
- **FPS à 0.** Il faut AMD Adrenalin, et un jeu au premier plan.
- **La notification « Débogage USB connecté » ne part pas.** Depuis Android 11, on ne peut pas la désactiver, et le Deck a besoin du débogage USB pour parler au PC. Le Deck la cache en s'affichant en plein écran. Elle ne réapparaît que dans les autres apps ou quand tu glisses depuis le haut.

## En savoir plus

<details>
<summary><b>Toutes les fonctions</b></summary>
<br>

- Lance tes jeux et tes apps du PC d'un appui sur le téléphone. Si tu rappuies sur une app déjà ouverte, elle se ferme. Si tu as du travail non enregistré, l'app te demande d'abord si tu veux enregistrer.
- Envoie des raccourcis clavier au PC (par exemple `CTRL+SHIFT+M`).
- Range les boutons par catégories. En mode édition (appui long), tu peux les déplacer.
- Ajoute ou retire des apps du PC depuis le téléphone.
- Affiche les performances du PC : CPU, GPU, RAM, mémoire vidéo, réseau, ping, FPS en jeu et températures, avec des courbes.
- Montre les composants du PC : carte graphique, processeur, mémoire, carte mère, disques et réseau.
- Se reconnecte tout seul dès que le PC ou le téléphone s'allume.

Le téléphone devient l'écran d'accueil (launcher) : il n'affiche que le Deck, **en plein écran**. Les barres d'Android sont cachées, y compris la notification « Débogage USB » qui reste sinon affichée en permanence.

</details>

<details>
<summary><b>Modifier les boutons à la main</b></summary>
<br>

Les boutons sont dans `pc/deck.json`. Le téléphone se met à jour tout seul quand tu enregistres le fichier.

```json
{
  "colonnes": 7,
  "boutons": [
    { "id": "b1", "nom": "Discord", "type": "app", "cible": "C:\\Users\\Moi\\Desktop\\Discord.lnk", "groupe": "Apps" },
    { "id": "b2", "nom": "Couper le micro", "type": "touches", "cible": "CTRL+SHIFT+M", "groupe": "Raccourcis" }
  ]
}
```

- `type` `app` : `cible` est un programme, un raccourci (`.lnk`, `.url`) ou une adresse.
- `type` `touches` : `cible` est une combinaison de touches. Touches connues : `CTRL`, `SHIFT`, `ALT`, `WIN`, `ESC`, `TAB`, `ENTREE`, `ESPACE`, `SUPPR`, `RETOUR`, `HAUT`, `BAS`, `GAUCHE`, `DROITE`, `IMPR`, `DEBUT`, `FIN`, `PGHAUT`, `PGBAS`, `F1` à `F12`, les lettres et les chiffres.

</details>

<details>
<summary><b>Comment ça marche</b></summary>
<br>

Le serveur PowerShell (`pc/deck-serveur.ps1`) écoute sur `localhost:8765`. Il fait `adb reverse tcp:8765 tcp:8765`, ce qui fait arriver sur le PC tout ce que le téléphone envoie à son propre `localhost:8765`, à travers le câble USB. Il n'y a pas de Wi-Fi ni d'internet entre les deux.

</details>

## Licence

Usage personnel gratuit, redistribution et usage commercial interdits sans autorisation : voir [LICENSE](LICENSE).

---

<p align="center">
<a href="../../README.md">← Toutes les applis</a> · Fait par <b>MyBlackWhite</b> · <a href="https://scalariapp-byte.github.io/">Site</a>
</p>
