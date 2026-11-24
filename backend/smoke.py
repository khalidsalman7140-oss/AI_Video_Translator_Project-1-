import json, urllib.request, urllib.error, sys, time, pathlib
BASE='http://127.0.0.1:18761'; H={'Authorization':'Bearer local-test-secret'}
def api(path,data=None,head=H):
 req=urllib.request.Request(BASE+path,data=data,headers={**head,**({'Content-Type':'application/octet-stream'} if data is not None else {})})
 return json.load(urllib.request.urlopen(req,timeout=60))
if __name__=='__main__':
 video=pathlib.Path(sys.argv[1]); target=sys.argv[2]; st=time.monotonic()
 job=api('/v1/jobs?target='+target,video.read_bytes())['id']; print('uploaded',video.name,job,flush=True)
 while time.monotonic()-st<1500:
  d=api('/v1/jobs/'+job)
  if d['status']=='error':raise RuntimeError(d)
  if d['status']=='done':
   r=d['result']; assert r['source']=='en' and r['target']==target and r['segments']; assert all(x['translation'] and x['start_ms']<x['end_ms'] for x in r['segments']); assert 'ask not' in ' '.join(x['original'].lower() for x in r['segments']); assert any(x['translation']!=x['original'] for x in r['segments']); print(json.dumps({'seconds':round(time.monotonic()-st,1),**r},ensure_ascii=False));break
  time.sleep(1)
 else:raise TimeoutError(job)
