#!/usr/bin/env python3
"""Inventory Android's resolved debug runtime graph, POM license evidence and APK contents."""
import argparse, collections, hashlib, json, re, xml.etree.ElementTree as ET, zipfile
from pathlib import Path

LITERT='com.google.ai.edge.litertlm:litertlm-android:0.16.1'
NOTICE_SHA='9f22049e84627890d60dd468708885661fb1cdbc72c1438d817e63f0f32c1a3d'
JAVAX='javax.annotation:javax.annotation-api:1.3.2'
SOURCE_SHA='128971e52e0d84a66e3b6e049dab8ad7b2c58b7e1ad37fa2debd3d40c2947b95'
SOURCE_URL='https://repo.maven.apache.org/maven2/javax/annotation/javax.annotation-api/1.3.2/javax.annotation-api-1.3.2-sources.jar'
def fh(stream):
    return hashlib.file_digest(stream,'sha256').hexdigest()
def digest(path):
    with Path(path).open('rb') as f:return fh(f)
def scan(path):
    out={k:[] for k in ('native','notices','weight_candidates','source_archives')}
    if not zipfile.is_zipfile(path):return out
    with zipfile.ZipFile(path) as z:
        for entry in sorted(z.infolist(),key=lambda i:i.filename):
            n=entry.filename
            label=n.rsplit('/',1)[-1].upper()
            if entry.is_dir():continue
            if n.startswith(('lib/','jni/')) and n.endswith('.so'): kind='native'
            elif n.lower().endswith(('.litertlm','.tflite','.gguf','.safetensors','.task','.onnx')):kind='weight_candidates'
            elif n.endswith('-sources.jar'):kind='source_archives'
            elif any(w in label for w in ('LICENSE','LICENCE','NOTICE','COPYING','COPYRIGHT')):kind='notices'
            else:continue
            with z.open(entry) as f:out[kind].append({'name':n,'size':entry.file_size,'sha256':fh(f)})
    return out
def pom_meta(cache,g,n,v,seen=frozenset()):
    unknown=lambda why,e=[]:{'status':'unknown','reason':why,'evidence':e}
    key=f'{g}:{n}:{v}'
    if key in seen or not all(re.fullmatch(r'[A-Za-z0-9_+.-]+',x or '') and x not in {'.','..'} for x in (g,n,v)):
        return unknown('invalid, unresolved or recursive POM parent')
    paths=sorted((cache/g/n/v).glob(f'*/{n}-{v}.pom'))
    if not paths:return unknown('POM not available in build cache')
    if len({digest(p) for p in paths})!=1:return unknown('conflicting POM hashes')
    path=paths[0]
    try: root=ET.parse(path).getroot()
    except (ET.ParseError,OSError):return unknown('POM not parseable')
    for node in root.iter():node.tag=node.tag.rsplit('}',1)[-1]
    evidence=[{'coordinate':key,'sha256':digest(path),'type':'Maven POM'}]
    values=[{k:(e.findtext(k) or '').strip() for k in ('name','url','comments')} for e in root.findall('./licenses/license')]
    values=[x for x in values if x['name'] or x['url']]
    if values:return {'status':'declared','licenses':values,'evidence':evidence}
    parent=root.find('./parent')
    if parent is not None:
        found=pom_meta(cache,*(parent.findtext(k) or '' for k in ('groupId','artifactId','version')),seen|{key})
        found['evidence']=evidence+found['evidence']
        if found['status']!='unknown':found['status']='inherited'
        return found
    return unknown('no license in POM',evidence)
def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--inventory',type=Path,required=True);p.add_argument('--cache',type=Path,required=True)
    p.add_argument('--apk',type=Path);p.add_argument('--out-dir',type=Path,required=True)
    p.add_argument('--app-version',default='0.1.0-alpha')
    a=p.parse_args()
    cache=a.cache if a.cache.name=='files-2.1' else a.cache/'caches/modules-2/files-2.1'
    data=json.loads(a.inventory.read_text())
    if any(c['unresolved'] for c in data['components']):raise SystemExit('Unresolved runtime dependencies')
    components={}
    for c in data['components']:
        if c['id']==data['root']:continue
        g,n,v=(c[k] for k in ('group','name','version'))
        components[c['id']]={**c,'purl':f'pkg:maven/{g}/{n}@{v}','license':pom_meta(cache,g,n,v),'artifacts':[]}
    native=collections.defaultdict(set)
    for x in data['artifacts']:
        f=Path(x['file']);artifact={'name':f.name,'size':f.stat().st_size,'sha256':digest(f),**scan(f)}
        components[x['id']]['artifacts'].append(artifact)
        for y in artifact['native']:native[y['sha256']].add(x['id'])
    components[LITERT]['source_note']={'project':'https://github.com/google-ai-edge/LiteRT-LM/tree/v0.16.1','upstream_notice_sha256':NOTICE_SHA,'static_payload_license_concluded':False}
    components[JAVAX]['source_note']={'url':SOURCE_URL,'sha256':SOURCE_SHA}
    ordered=[components[k] for k in sorted(components)]
    counts=dict(collections.Counter(c['license']['status'] for c in ordered))
    limits=['Maven graph includes constraints and BOMs; a graph row does not establish that its classes ship.',
            'POM declarations are evidence; they do not establish a concluded license.',
            'Source-of-binary hashes do not establish the static native subdependency closure.',
            'Absent or unresolved upstream license metadata is left unknown.']
    apk=None
    if a.apk:
        f=a.apk; apk={'name':f.name,'sha256':digest(f),**scan(f)}
        for n in apk['native']:n['matching_artifacts']=sorted(native[n['sha256']])
        apk['litertlm_notice_matches']=any(n['sha256']==NOTICE_SHA for n in apk['notices'])
        apk['javax_source_matches']=any(n['sha256']==SOURCE_SHA for n in apk['source_archives'])
        if not apk['litertlm_notice_matches'] or not apk['javax_source_matches'] or apk['weight_candidates']:
            raise SystemExit('Missing matching native notice/javax source or unexpected model asset')
    a.out_dir.mkdir(parents=True,exist_ok=True)
    def dump(name,value):(a.out_dir/name).write_text(json.dumps(value,ensure_ascii=False,indent=2)+'\n')
    dump('DEPENDENCIES.json',{'configuration':data['configuration'],'notes':limits,'license_counts':counts,'components':ordered,'apk':apk})
    appref='urn:dalseru:android:'+a.app_version
    def cdx(c):
        row={'type':'library','bom-ref':c['id'],'name':c['name'],'version':c['version'],'group':c['group'],'purl':c['purl']}
        row['properties']=[{'name':'dalseru:maven-license-status','value':c['license']['status']}]
        choices=[]
        for lic in c['license'].get('licenses',[]):
            name=lic['name']
            if not name or '${' in name:continue
            choice={'license':{'name':name,'acknowledgement':'declared'}}
            if re.fullmatch(r'https?://[^\s]+',lic['url']) and '${' not in lic['url']:choice['license']['url']=lic['url']
            if choice not in choices:choices.append(choice)
        if choices:row['licenses']=choices
        for artifact in c['artifacts']:
            row['properties'].append({'name':'dalseru:artifact-sha256','value':artifact['name']+':'+artifact['sha256']})
        return row
    nodes=[cdx(c) for c in ordered]
    edges=[{'ref':appref if c['id']==data['root'] else c['id'],'dependsOn':sorted({d for d in c['dependencies'] if d in components})}
           for c in data['components']]
    app={'type':'application','bom-ref':appref,'name':'DALSERU','version':a.app_version}
    if apk:
        app['hashes']=[{'alg':'SHA-256','content':apk['sha256']}]
        for n in apk['native']:
            ref='urn:sha256:'+n['sha256']
            nodes.append({'type':'file','bom-ref':ref,'name':n['name'],'hashes':[{'alg':'SHA-256','content':n['sha256']}]})
            edges.append({'ref':ref,'dependsOn':n['matching_artifacts']})
            next(x for x in edges if x['ref']==appref)['dependsOn'].append(ref)
    dump('sbom.cdx.json',{'$schema':'https://cyclonedx.org/schema/bom-1.6.schema.json','bomFormat':'CycloneDX','specVersion':'1.6','version':1,
                        'metadata':{'component':app},'components':nodes,'dependencies':edges})
    def safe(t):return str(t).replace('|',r'\|').replace('\n',' ')
    md=['# Android 디버그 런타임 의존성','',f"구성 요소 {len(ordered)}개, 실제 해결된 아티팩트 {sum(len(c['artifacts']) for c in ordered)}개.",f'라이선스 메타데이터: {counts}', '',*['- '+n for n in limits], '']
    if apk:
        md += ['APK SHA-256: '+apk['sha256'],'', 'LiteRT-LM 고지 원문, javax.annotation 소스 원본 일치 확인. 모델 파일 후보 없음.', '','| APK 네이티브 파일 | 바이트 일치 출처 |','|---|---|']
        md += ['| '+n['name']+' | '+', '.join(n['matching_artifacts'] or ['미확인'])+' |' for n in apk['native']]
    md += ['','| 구성 요소 | POM 표기 | 근거 상태 | 아티팩트 |','|---|---|---|---:|']
    for c in ordered:
        lic=c['license']; status=lic['status']; names=', '.join(v['name'] or v['url'] for v in lic.get('licenses',[])) or '미확인'
        md.append(f"| {c['id']} | {safe(names)} | {status} | {len(c['artifacts'])} |")
    (a.out_dir/'DEPENDENCIES.md').write_text('\n'.join(md)+'\n')
if __name__=='__main__':main()
