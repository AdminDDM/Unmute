from pathlib import Path
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
import os,sys
class Handler(SimpleHTTPRequestHandler):
 def do_GET(self):
  if self.path=='/bad':
   self.send_response(200);self.send_header('Content-Length','3');self.end_headers();self.wfile.write(b'bad')
  elif self.path=='/short':
   self.send_response(200);self.send_header('Content-Length','3');self.end_headers();self.wfile.write(b'bad')
  else:super().do_GET()
os.chdir(sys.argv[1])
ThreadingHTTPServer(('127.0.0.1',int(sys.argv[2])),Handler).serve_forever()
