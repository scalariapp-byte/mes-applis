#!/usr/bin/env bash
# Essaie l'appli sur un téléphone simulé, en face d'un faux PC. Usage : essai.sh <apk> <dossier>
set -u; apk=$1; o=$2; ici=$(dirname "$0"); mkdir -p "$o"; rates=0
ok() { if eval "$2"; then echo "ok      $1"; else echo "ECHEC   $1"; rates=$((rates+1)); fi; }
attendre() { for _ in $(seq "${2:-20}"); do eval "$1" && return 0; sleep 1; done; return 1; }
photo() { adb exec-out screencap -p > "$o/$1.png"; }
vu() { adb exec-out uiautomator dump /dev/tty 2>/dev/null > "$o/ecran.xml"; }
toucher() { # touche ce qui porte ce texte
  for _ in 1 2 3 4 5 6; do vu; p=$(python3 - "$o/ecran.xml" "$1" <<'P'
import re,sys
t=open(sys.argv[1],errors='replace').read()
for m in re.finditer(r'<node [^>]*>',t):
    n=m[0]; x=re.search(r' text="([^"]*)"',n); b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
    if x and b and re.fullmatch(sys.argv[2],x[1].replace('&#10;',' ').replace('&apos;',"'"),re.I): a=list(map(int,b.groups())); print((a[0]+a[2])//2,(a[1]+a[3])//2); break
P
); [ -n "$p" ] && { adb shell input tap $p; return 0; }; sleep 1; done; echo "        introuvable : $1"; return 1; }
j="$o/pc/journal.txt"; python3 "$ici/faux_pc.py" "$o/pc" > /dev/null & pc=$!; sleep 3; code=$(cat "$o/pc/code.txt")
adb logcat -c; adb install -r "$apk" > /dev/null; adb shell am start -W -n app.limpide.mobile/.Accueil > /dev/null; sleep 2; photo 1-depart; vu
ok "premier lancement" "grep -q 'Scanner le code du PC' '$o/ecran.xml'"
adb shell "am start -W -a android.intent.action.VIEW -d '$code' app.limpide.mobile" > /dev/null; sleep 2; photo 2-relier; vu
ok "le lien du PC demande confirmation" "grep -q 'PC-ESSAI' '$o/ecran.xml'"; toucher 'RELIER'; sleep 1; photo 3-relie; vu
ok "relié au PC" "grep -q 'Relié à PC-ESSAI' '$o/ecran.xml'"
adb shell pm grant app.limpide.mobile android.permission.POST_NOTIFICATIONS 2>/dev/null; adb shell pm grant app.limpide.mobile android.permission.RECORD_AUDIO
toucher 'Avec le son.*'; sleep 1; toucher "Afficher l.écran sur le PC"; sleep 2; photo 4-accord
toucher 'A single app|Single app|Une seule appli' 2>/dev/null && { sleep 1; toucher 'Entire screen|Share entire screen'; sleep 1; }
toucher 'Start now|Start|Share screen|Start recording|Commencer' ; ok "l'écran arrive sur le PC" "attendre \"grep -q 'image 1' '$j'\" 20"; sleep 1; photo 5-montre
adb shell input swipe 300 1000 300 300 300; adb shell input keyevent HOME; sleep 2; for i in 1 2 3 4; do adb shell input swipe 600 900 100 900 200; adb shell input swipe 100 900 600 900 200; done
ok "l'image bouge" "attendre \"grep -q 'image 30' '$j'\" 15"
adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1; adb shell am start -W -a android.settings.SETTINGS > /dev/null; sleep 5; photo 6-tourne; adb shell settings put system user_rotation 0
ok "le téléphone tourné change l'image" "attendre \"[ \$(grep -c taille '$j') -ge 2 ]\" 10"; sleep 2
adb shell am start -W -n app.limpide.mobile/.Accueil > /dev/null; sleep 2; photo 7-encours; toucher 'Arrêter'; ok "arrêté proprement" "attendre \"grep -q 'terminé' '$j'\" 10"; sleep 1; vu; ok "prêt à recommencer" "grep -q 'sur le PC' '$o/ecran.xml' && ! grep -q 'Arrêter' '$o/ecran.xml'"
for f in "$o"/pc/film*.h264; do ffprobe -v error -count_frames -select_streams v -show_entries stream=width,height,nb_read_frames -of csv=p=0 "$f"; done | tee "$o/films.txt"; ok "la vidéo se lit sans erreur" "[ -s '$o/films.txt' ] && ! ffmpeg -v error -i '$o/pc/film1.h264' -f null - 2>&1 | grep -q ."
ffmpeg -v error -y -sseof -1 -i "$o/pc/film1.h264" -frames:v 1 "$o/8-vu-du-pc.png" 2>/dev/null || ffmpeg -v error -y -i "$o/pc/film1.h264" -frames:v 1 "$o/8-vu-du-pc.png"
# Partager
adb shell "am start -W -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT 'https://exemple.fr/page' -n app.limpide.mobile/.Partage" > /dev/null; ok "un texte partagé arrive" "attendre \"grep -q 'texte https://exemple.fr/page' '$j'\" 15"; sleep 1; photo 9-texte; toucher 'Fermer'
head -c 3000000 /dev/urandom > "$o/photo.jpg"; adb push "$o/photo.jpg" /sdcard/Download/photo.jpg > /dev/null; adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Download/photo.jpg > /dev/null; adb shell "content call --uri content://media --method scan_volume --arg external_primary" > /dev/null 2>&1; sleep 2
id=$(adb shell "content query --uri content://media/external/images/media --projection _id:_display_name" | grep photo.jpg | grep -o '_id=[0-9]*' | cut -d= -f2 | tail -1); adb shell "am start -W -a android.intent.action.SEND -t image/jpeg --eu android.intent.extra.STREAM content://media/external/images/media/$id --grant-read-uri-permission -n app.limpide.mobile/.Partage" > /dev/null
ok "une photo partagée arrive entière" "attendre \"cmp -s '$o/photo.jpg' '$o/pc/recu-photo.jpg'\" 20"; photo 10-photo; toucher 'Fermer'
adb shell "am start -W -a android.intent.action.SEND -t text/xml --eu android.intent.extra.STREAM file:///data/data/app.limpide.mobile/shared_prefs/pc.xml -n app.limpide.mobile/.Partage" > /dev/null; sleep 3; ok "une autre appli ne peut pas faire sortir nos réglages" "! ls '$o'/pc/recu-pc.xml 2>/dev/null"; toucher 'Fermer'
# Le PC disparaît, puis c'est un autre
kill $pc; sleep 1; adb shell am start -W -n app.limpide.mobile/.Accueil > /dev/null; adb shell appops set app.limpide.mobile PROJECT_MEDIA allow; toucher "Afficher l.écran sur le PC"; ok "PC éteint : c'est dit clairement" "attendre \"vu; grep -q 'PC introuvable' '$o/ecran.xml'\" 30"; photo 11-introuvable
python3 "$ici/faux_pc.py" "$o/pc2" > /dev/null & pc=$!; sleep 3; toucher "Afficher l.écran sur le PC"; ok "un autre PC à sa place est refusé" "attendre \"vu; grep -q 'Ce PC a changé' '$o/ecran.xml'\" 20 && ! grep -q relié '$o/pc2/journal.txt'"; photo 12-autre; kill $pc
adb shell am start -W -n app.limpide.mobile/.Scan 2>&1 | grep -q "Permission Denial\|SecurityException" ; ok "le scanner n'est pas ouvert aux autres applis" "[ $? = 0 ]"
toucher 'Changer de PC'; sleep 1; toucher 'OUBLIER'; sleep 1; toucher 'Scanner le code du PC'; sleep 2; toucher 'While using the app|Only this time|Allow'; sleep 4; photo 13-scan; vu; ok "l'appareil photo s'ouvre" "grep -q 'Vise le code' '$o/ecran.xml'"
adb logcat -d > "$o/logcat.txt"; ok "aucun plantage" "! grep -q 'FATAL EXCEPTION' '$o/logcat.txt'"; grep -A12 "FATAL EXCEPTION" "$o/logcat.txt" | head -60; grep "Limpide *:" "$o/logcat.txt" | head -40; echo "--- journal"; cat "$j"; echo "Échecs : $rates"; [ $rates = 0 ]
