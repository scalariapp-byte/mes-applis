<h1 align="center">Manga-scan</h1>

<p align="center">Un lecteur de manga simple, branché sur le catalogue MangaDex.</p>

<p align="center">
<a href="https://github.com/scalariapp-byte/mes-applis/releases/download/manga-scan-1/Manga-scan.apk"><img src="../../../docs/readme/bouton-android.svg" width="440" alt="Télécharger pour Android"></a>
</p>

<p align="center"><sub>Gratuit · Android 8 ou plus</sub></p>

<p align="center">
<a href="https://discord.gg/JAg7dEp3c"><img src="../../../docs/readme/bouton-discord.svg" width="440" alt="Rejoindre le Discord"></a>
</p>

<br>

<p align="center">
<img src="../../../docs/readme/manga-scan.webp" width="820" alt="Manga-scan">
</p>

<h3 align="center">Choisis, lis, reprends</h3>

<p align="center">Le catalogue MangaDex dans ta langue, avec tes favoris. L'appli retient ton chapitre et ta page.</p>

<p align="center"><sub>Capture illustrée avec <a href="https://www.peppercarrot.com">Pepper&amp;Carrot</a>, de David Revoy (CC BY 4.0) · <a href="../../../docs/readme/CREDITS.md">Crédits</a></sub></p>

<br>

<h3 align="center">Lis comme tu préfères</h3>

<p align="center">Défilement vertical pour les webtoons, ou page par page. La suite se précharge.</p>

## Installer

<p align="center">
<a href="https://github.com/scalariapp-byte/mes-applis/releases/download/manga-scan-1/Manga-scan.apk"><img src="../../../docs/readme/bouton-android.svg" width="440" alt="Télécharger pour Android"></a>
</p>

Android 8 ou plus. Télécharge [Manga-scan.apk](https://github.com/scalariapp-byte/mes-applis/releases/download/manga-scan-1/Manga-scan.apk), ouvre-le et autorise l'installation. L'appli interroge MangaDex directement, sans serveur.

## À savoir

- Seuls les chapitres hébergés sur MangaDex sont lisibles ; les chapitres d'éditeurs officiels (liens externes) sont masqués. Beaucoup de licences connues n'ont donc pas de chapitres disponibles.
- MangaDex limite le débit (~5 requêtes/s) ; le cache serveur atténue ce point.
- Le contenu provient de MangaDex et de ses groupes de traduction : respecte leurs conditions d'utilisation et le droit d'auteur de ton pays.

## En savoir plus

<details>
<summary><b>Toutes les fonctions</b></summary>
<br>

- Catalogue : populaires, récemment mis à jour, mieux notés ; recherche par titre.
- Choix de la langue des chapitres (FR par défaut, EN, ES, PT, IT, DE).
- Fiche manga : description, tags, liste des chapitres (dédoublonnés), favoris.
- Lecteur : défilement vertical (webtoon) ou page par page (clic/flèches), préchargement, chapitre suivant/précédent.
- Reprise automatique : « Continuer la lecture » mémorise chapitre et page (stockage local du navigateur).
- Installable sur mobile (manifest PWA).

</details>

<details>
<summary><b>Développement</b></summary>
<br>

Version web (Node.js 18 ou plus, aucune dépendance) :

```bash
npm start          # http://localhost:3000 (autre port : PORT=8080 npm start)
npm test           # test hors ligne, MangaDex simulé
```

APK (JDK 21 et Android SDK) :

```bash
npm ci && npm run android:build   # android/app/build/outputs/apk/debug/
```

- `server.js` : serveur HTTP Node qui relaie l'API MangaDex (User-Agent, cache mémoire) et sert de proxy d'images restreint aux hôtes MangaDex.
- `public/` : interface en JavaScript natif.
- `.github/workflows/manga-scan.yml`, à la racine du dépôt : compilation automatique de l'APK.

</details>

## Licence

Usage personnel gratuit, redistribution et usage commercial interdits sans autorisation : voir [LICENSE](LICENSE).

---

<p align="center">
<a href="../../../README.md">← Toutes les applis</a> · Fait par <b>MyBlackWhite</b> · <a href="https://scalariapp-byte.github.io/">Site</a>
</p>
