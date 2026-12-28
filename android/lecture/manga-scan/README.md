<div align="center">

# Manga-scan

**Un lecteur de manga simple, branché sur le catalogue MangaDex.**

[Télécharger l'APK](https://github.com/scalariapp-byte/mes-applis/releases/download/manga-scan-1/Manga-scan.apk)

</div>

## Ce que ça fait

- Catalogue : populaires, récemment mis à jour, mieux notés ; recherche par titre.
- Choix de la langue des chapitres (FR par défaut, EN, ES, PT, IT, DE).
- Fiche manga : description, tags, liste des chapitres (dédoublonnés), favoris.
- Lecteur : défilement vertical (webtoon) ou page par page (clic/flèches), préchargement, chapitre suivant/précédent.
- Reprise automatique : « Continuer la lecture » mémorise chapitre et page (stockage local du navigateur).
- Installable sur mobile (manifest PWA).

## Installer

Android 8 ou plus. Télécharge [Manga-scan.apk](https://github.com/scalariapp-byte/mes-applis/releases/download/manga-scan-1/Manga-scan.apk), ouvre-le et autorise l'installation. L'appli interroge MangaDex directement, sans serveur.

## À savoir

- Seuls les chapitres hébergés sur MangaDex sont lisibles ; les chapitres d'éditeurs officiels (liens externes) sont masqués. Beaucoup de licences connues n'ont donc pas de chapitres disponibles.
- MangaDex limite le débit (~5 requêtes/s) ; le cache serveur atténue ce point.
- Le contenu provient de MangaDex et de ses groupes de traduction : respecte leurs conditions d'utilisation et le droit d'auteur de ton pays.

## Développement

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

## Licence

Usage personnel gratuit, redistribution et usage commercial interdits sans autorisation : voir [LICENSE](LICENSE).

---

[← Toutes les applis](../../../README.md) · Fait par **MyBlackWhite** · [Site](https://scalariapp-byte.github.io/)
