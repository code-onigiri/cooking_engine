"""Local UI. No uploaded files, no external requests."""
import json
import subprocess
from http.server import BaseHTTPRequestHandler, HTTPServer
from kitchen import FOODS, engine, parse, run

root = engine.ROOT
origin = 'http://127.0.0.1:8728'


class Lab(BaseHTTPRequestHandler):
    def reply(self, status, body, mime='text/plain'):
        raw = body.encode()
        self.send_response(status)
        self.send_header('Content-Type', mime+'; charset=utf-8')
        self.send_header('Content-Length', str(len(raw)))
        self.send_header('X-Frame-Options', 'DENY')
        self.end_headers()
        self.wfile.write(raw)

    def do_GET(self):
        if self.headers.get('Host') != origin[7:]:
            return self.reply(403, 'Local only')
        if self.path == '/':
            return self.reply(200, (root/'lab28.html').read_text(), 'text/html')
        if self.path == '/data':
            foods = {k: v.get('name', k) for k, v in FOODS.items()}
            return self.reply(200, json.dumps([foods, (root/'trials28.txt').read_text(), (root/'trials29.txt').read_text(), (root/'trials30.txt').read_text(), (root/'trials31.txt').read_text(), (root/'trials32.txt').read_text(), (root/'trials33.txt').read_text()]),
                              'application/json')
        self.reply(404, 'Not found')

    def do_POST(self):
        if (self.path != '/run' or self.headers.get('Origin') != origin or
                self.headers.get('Host') != origin[7:]):
            return self.reply(403, 'Local only')
        try:
            size = int(self.headers.get('Content-Length', 0))
            if not 0 < size <= 8192:
                raise ValueError('入力は1〜8192バイトです')
            text = self.rfile.read(size).decode()
            trials = parse(text)
            if len(trials) > 8 or sum(len(t) for t in trials) > 64 or sum(
                    a*(10 if op=="fire" or b > 105 else 1) for t in trials for op,a,b,c in t
                    if op not in ('add','cut','env')) > 40000:
                raise ValueError('比較は8条件、計64操作までです。長時間の実験はCLIを使ってください')
            for trial in trials:
                if trial.grid:
                    _, _, layers, step = trial.grid
                    work = sum(a/step for op,a,_,_ in trial if op=='env')
                    if sum(a for op,a,_,_ in trial if op=='env')>86400:
                        raise ValueError('湯浴は1条件24時間までです')
                    if work*layers*sum(op=='add' for op,*_ in trial)>5000000:
                        raise ValueError('刻みを大きくするか層数を減らしてください')
            data = json.dumps(list(run(text, pieces=True)), ensure_ascii=False, allow_nan=False)
        except (ValueError, RuntimeError, subprocess.SubprocessError, OSError) as exc:
            return self.reply(400, str(exc) if isinstance(exc, ValueError)
                              else '計算できません。残量、操作、Java 21の設定を確認してください。')
        self.reply(200, data, 'application/json')


if __name__ == '__main__':
    print(origin, flush=True)
    HTTPServer(('127.0.0.1', 8728), Lab).serve_forever()
