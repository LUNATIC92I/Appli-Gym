"""Services du laboratoire (lancés chacun dans son espace de noms).

  python3 services.py intranet   10.10.30.20:80   site intranet HTTP (GET, POST /login, fichiers)
  python3 services.py portail    203.0.113.10:443 portail HTTPS (TLS 1.2 ou 1.3 selon --tls)
  python3 services.py c2         198.51.100.23:80 serveur simulant une infrastructure suspecte
  python3 services.py depot      203.0.113.77:80  serveur de dépôt recevant des téléversements
  python3 services.py ftp        10.10.30.25:21   serveur FTP (compte compta)
Toutes les données servies sont fictives et inoffensives.
"""
import base64
import http.server
import json
import os
import random
import socketserver
import ssl
import sys

ICI = os.path.dirname(os.path.abspath(__file__))
DONNEES = os.path.join(ICI, "..", "pcaps", "donnees")


class Serveur(socketserver.ThreadingMixIn, http.server.HTTPServer):
    daemon_threads = True
    allow_reuse_address = True


class Intranet(http.server.BaseHTTPRequestHandler):
    server_version = "Apache/2.4.58"
    sys_version = ""
    protocol_version = "HTTP/1.1"

    def envoyer(self, code, corps, type_="text/html; charset=utf-8", entetes=None):
        if isinstance(corps, str):
            corps = corps.encode()
        self.send_response(code)
        self.send_header("Content-Type", type_)
        self.send_header("Content-Length", str(len(corps)))
        for k, v in (entetes or {}).items():
            self.send_header(k, v)
        self.end_headers()
        self.wfile.write(corps)

    def log_message(self, *a):
        pass

    def do_GET(self):
        if self.path in ("/", "/index.html"):
            self.envoyer(200, "<html><head><title>Intranet Corp</title></head><body><h1>Intranet</h1>"
                         "<a href='/login'>Connexion</a> <a href='/docs/rapport_trimestriel.pdf'>Rapport</a></body></html>")
        elif self.path == "/login":
            self.envoyer(200, "<html><body><form method='post' action='/login'>"
                         "<input name='utilisateur'><input name='motdepasse' type='password'>"
                         "<button>Valider</button></form></body></html>")
        elif self.path == "/accueil":
            self.envoyer(200, "<html><body><p>Bienvenue sur l'espace comptabilite.</p></body></html>")
        elif self.path.startswith("/docs/") and os.path.basename(self.path) in ("rapport_trimestriel.pdf", "archive_2026.bin"):
            nom = os.path.basename(self.path)
            with open(os.path.join(DONNEES, nom), "rb") as f:
                self.envoyer(200, f.read(), "application/pdf" if nom.endswith(".pdf") else "application/octet-stream")
        elif self.path == "/ancien":
            self.envoyer(301, "", entetes={"Location": "/"})
        else:
            self.envoyer(404, "<html><body><h1>404 Not Found</h1></body></html>")

    def do_POST(self):
        n = int(self.headers.get("Content-Length", 0))
        self.rfile.read(n)
        if self.path == "/login":
            self.envoyer(302, "", entetes={"Location": "/accueil", "Set-Cookie": "SESSIONID=7f3c9a12e4b8; HttpOnly"})
        else:
            self.envoyer(404, "")


class C2(Intranet):
    server_version = "nginx"

    def do_GET(self):
        if self.path.startswith("/api/v1/status"):
            corps = json.dumps({"status": "ok", "next": 60, "task": "none"})
            self.envoyer(200, corps, "application/json")
        elif self.path == "/dl/facture_novembre.zip":
            with open(os.path.join(DONNEES, "facture_novembre.zip"), "rb") as f:
                self.envoyer(200, f.read(), "application/zip")
        elif self.path == "/dl/maj_agent.bin":
            with open(os.path.join(DONNEES, "maj_agent.bin"), "rb") as f:
                self.envoyer(200, f.read(), "application/octet-stream")
        else:
            self.envoyer(404, "")

    def do_POST(self):
        n = int(self.headers.get("Content-Length", 0))
        self.rfile.read(n)
        self.envoyer(200, json.dumps({"status": "recu"}), "application/json")


class Depot(C2):
    server_version = "nginx"

    def do_PUT(self):
        self.do_POST()


class Portail(Intranet):
    server_version = "nginx"

    def do_GET(self):
        self.envoyer(200, "<html><head><title>Portail Example</title></head><body>Portail client</body></html>")


def ftp():
    from pyftpdlib.authorizers import DummyAuthorizer
    from pyftpdlib.handlers import FTPHandler
    from pyftpdlib.servers import FTPServer
    racine = os.path.join(DONNEES, "ftp")
    auth = DummyAuthorizer()
    auth.add_user("compta", "Printemps2026!", racine, perm="elradfmw")
    h = FTPHandler
    h.authorizer = auth
    h.banner = "FTP Corp prêt"
    h.passive_ports = range(50000, 50100)
    FTPServer(("10.10.30.25", 21), h).serve_forever()


def main():
    role = sys.argv[1]
    if role == "intranet":
        Serveur(("10.10.30.20", 80), Intranet).serve_forever()
    elif role == "c2":
        Serveur(("198.51.100.23", 80), C2).serve_forever()
    elif role == "depot":
        Serveur(("203.0.113.77", 80), Depot).serve_forever()
    elif role == "portail":
        version = sys.argv[2] if len(sys.argv) > 2 else "1.3"
        hote = sys.argv[3] if len(sys.argv) > 3 else "203.0.113.10"
        cert = sys.argv[4] if len(sys.argv) > 4 else "portail"
        ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        ctx.load_cert_chain(os.path.join(DONNEES, cert + ".crt"), os.path.join(DONNEES, cert + ".key"))
        if version == "1.2":
            ctx.maximum_version = ssl.TLSVersion.TLSv1_2
        s = Serveur((hote, 443), Portail)
        s.socket = ctx.wrap_socket(s.socket, server_side=True)
        s.serve_forever()
    elif role == "ftp":
        ftp()


if __name__ == "__main__":
    main()
