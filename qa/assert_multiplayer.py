import pathlib,re,sys
root=pathlib.Path(sys.argv[1] if len(sys.argv)>1 else 'qa');read=lambda role:(root/f'game-{role}.log').read_text()
sender,server,receiver,outsider=map(read,['sender','server','receiver','outsider'])
def ts(line):
 m=re.search(r'\[(\d\d):(\d\d):(\d\d)\]',line);return int(m[1])*3600+int(m[2])*60+int(m[3]) if m else None
def marker(tag):return ts(next(l for l in sender.splitlines() if tag in l))
markers={k:marker(v) for k,v in {'first':'UNMUTE_QA_SEND_FIRST','unmuted':'UNMUTE_QA_UNMUTED_SENT','ignored':'UNMUTE_QA_COMMAND_SENT','group':'UNMUTE_QA_GROUP_SENT','disabled':'UNMUTE_QA_DISABLED_SENT','moderated':'UNMUTE_QA_MODERATION_SENT','allowed':'UNMUTE_QA_ALLOWED_COMMAND','long':'UNMUTE_QA_LONG_SENT','interrupt':'UNMUTE_QA_INTERRUPT'}.items()}
receives=lambda s:[l for l in s.splitlines() if 'UNMUTE_QA_RECEIVE' in l]
def any_in(lines,from_,to_,kind=None):return any(from_<=ts(l)<to_ and (kind is None or kind in l) for l in lines)
r=receives(receiver);o=receives(outsider); routes=[l for l in server.splitlines() if 'UNMUTE_QA_ROUTE' in l]
assert 'muted=true disabled=false' in sender
assert any_in(r,markers['first'],markers['unmuted'],'EntitySoundImpl') and any_in(o,markers['first'],markers['unmuted'],'EntitySoundImpl')
assert not any_in(routes,markers['unmuted'],markers['group'])
assert any_in(r,markers['group'],markers['disabled'],'StaticSoundImpl') and not any_in(o,markers['group'],markers['disabled'])
assert not any_in(routes,markers['disabled'],markers['allowed'])
assert 'UNMUTE_QA_MODERATION_CANCELLED' in server
assert any_in(r,markers['allowed'],markers['long'],'StaticSoundImpl')
assert any_in(r,markers['long'],markers['interrupt']+1,'StaticSoundImpl')
assert not any_in(routes,markers['interrupt']+1,markers['interrupt']+10)
assert not any('StaticSound' in l for l in o)
assert 'Unmute failed to synthesize' not in sender and 'Mixin transformation of io.github.adminddm.unmute' not in sender
print('PASS: real proximity audio (both receiving clients), unmuted silence, default command silence, isolated group, voice disabled silence, server cancellation, allow-listed command, interrupted long speech; no group audio to outsider.')
print('first send to first decoded PCM (log-second precision):',min(ts(l) for l in r)-markers['first'],'s')
print('canceled moderation packets:',server.count('UNMUTE_QA_MODERATION_CANCELLED'))
if 'UNMUTE_QA_NETWORK_MONITOR' in sender:
 line=next(l for l in sender.splitlines() if 'UNMUTE_QA_NETWORK_MONITOR' in l);assert int(re.search(r'frames=(\d+)',line)[1])>25;print(line)
