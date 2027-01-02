#!/usr/bin/env python3
"""Un faux PC pour essayer Limpide mobile sur un téléphone simulé : il parle comme Limpide.

faux_pc.py <dossier>   affiche le code à donner au téléphone, puis garde tout ce qu'il reçoit dans le dossier.
"""
import base64, hashlib, os, socket, ssl, struct, subprocess, sys, threading, time

sortie = sys.argv[1]; os.makedirs(sortie, exist_ok=True); SECRET = "essai-secret-1234"; PORT = 8431
cle, cert = f"{sortie}/cle.pem", f"{sortie}/cert.pem"
subprocess.run(["openssl", "req", "-x509", "-newkey", "rsa:2048", "-nodes", "-keyout", cle, "-out", cert, "-days", "30", "-subj", "/CN=Limpide"], check=True, capture_output=True)
der = ssl.PEM_cert_to_DER_cert(open(cert).read()); empreinte = base64.urlsafe_b64encode(hashlib.sha256(der).digest()).decode().rstrip("=")
# 10.0.2.2 : c'est ainsi que le téléphone simulé voit cette machine
open(f"{sortie}/code.txt", "w").write(f"limpide://pc?n=PC-ESSAI&a=10.0.2.2&p={PORT}&e={empreinte}&s={SECRET}")
journal = open(f"{sortie}/journal.txt", "w", buffering=1)


def servir(c):
    f = c.makefile("rb"); verrou = threading.Lock()

    def dire(t, d=b""):
        with verrou: c.sendall(t + struct.pack(">i", len(d)) + d)

    def lire():
        t = f.read(5)
        if len(t) < 5: return None, None
        return t[:1], f.read(struct.unpack(">i", t[1:])[0])

    if f.read(5) != b"LIMP\x01": journal.write("pas le bon salut\n"); return
    _, d = lire(); secret, quoi, nom = d.decode().split("\n")
    if secret != SECRET: dire(b"N", "Ce code n'est plus valable.".encode()); journal.write("refusé\n"); return
    dire(b"O", b"PC-ESSAI"); journal.write(f"relié {quoi} {nom}\n"); images = sons = 0; cible = None; fini = []
    if quoi == "ecran":
        def battre():
            while not fini:
                try: dire(b"P")
                except OSError: return
                time.sleep(2)
        threading.Thread(target=battre, daemon=True).start()
    brut = open(f"{sortie}/ecran.bin", "wb") if quoi == "ecran" else None; film = None; numero = 0
    try:
        while True:
            t, d = lire()
            if t is None: journal.write("raccroché\n"); break
            if brut: brut.write(t + struct.pack(">i", len(d)) + d)
            if t == b"F":
                l, h = struct.unpack(">ii", d); journal.write(f"taille {l}x{h}\n"); numero += 1; film = open(f"{sortie}/film{numero}.h264", "wb")
            elif t == b"C": film.write(d); journal.write("réglages\n")
            elif t == b"V":
                film.write(d[9:]); film.flush(); images += 1
                if images in (1, 30, 100): journal.write(f"image {images}\n")
                if images == 40: dire(b"K")
            elif t == b"A":
                sons += 1
                if sons == 1: journal.write("son\n")
            elif t == b"D":
                n, taille, date = d.decode().split("\n"); journal.write(f"fichier {n} {taille}\n"); cible = open(f"{sortie}/recu-" + os.path.basename(n), "wb")
            elif t == b"d": cible.write(d)
            elif t == b"f": cible.close(); journal.write("fichier fini\n"); dire(b"R")
            elif t == b"T": journal.write("texte " + d.decode() + "\n"); dire(b"R")
            elif t == b"S": journal.write(f"terminé, {images} images\n"); break
    except (OSError, ValueError) as e: journal.write(f"coupé : {e}\n")
    finally: fini.append(1)


x = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER); x.load_cert_chain(cert, cle)
s = socket.create_server(("0.0.0.0", PORT)); print("prêt", flush=True)
while True:
    c, _ = s.accept()

    def un(c=c):
        try:
            with x.wrap_socket(c, server_side=True) as t: servir(t)
        except Exception as e: journal.write(f"erreur : {e!r}\n")
    threading.Thread(target=un, daemon=True).start()
