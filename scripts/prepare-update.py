"""Prepare full and delta update metadata for an already signed release.

python scripts/prepare-update.py new.apk --build 207 --version 2.4.1 --previous-apk old.apk --previous-build 206
Publish the generated manifest, APK and .nxd together. Older clients safely ignore `deltas`.
"""
import argparse,hashlib,importlib.util,json,pathlib

parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('apk',type=pathlib.Path)
parser.add_argument('--build',type=int,required=True);parser.add_argument('--version',required=True)
parser.add_argument('--minimum-build',type=int,default=0)
parser.add_argument('--previous-apk',type=pathlib.Path);parser.add_argument('--previous-build',type=int)
parser.add_argument('--output',type=pathlib.Path,default=pathlib.Path('outputs/update'))
parser.add_argument('--notes-fa',default='نسخه جدید در دسترس است.');parser.add_argument('--notes-en',default='New version available.')
args=parser.parse_args()
if bool(args.previous_apk)!=bool(args.previous_build):parser.error('Both previous-apk and previous-build are required together')
if args.previous_build and args.previous_build>=args.build:parser.error('Previous build must be older')
if not 0<=args.minimum_build<=args.build:parser.error('Minimum build must be between zero and the release build')
args.output.mkdir(parents=True,exist_ok=True)
manifest=dict(latestVersionCode=args.build,minimumVersionCode=args.minimum_build,versionName=args.version,
    downloadUrl=f'https://nexora.hamidgogoli.ir/downloads/Nexora-Android-{args.version}.apk',
    sha256=hashlib.sha256(args.apk.read_bytes()).hexdigest(),notesFa=args.notes_fa,notesEn=args.notes_en,deltas=[])
if args.previous_apk:
    spec=importlib.util.spec_from_file_location('apk_delta',pathlib.Path(__file__).with_name('make-apk-delta.py'))
    module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
    patch=args.output/f'Nexora-delta-{args.previous_build}-{args.build}.nxd'
    module.create(args.previous_apk,args.apk,patch)
    if patch.stat().st_size<args.apk.stat().st_size:
        manifest['deltas'].append(dict(fromVersionCode=args.previous_build,url='https://nexora.hamidgogoli.ir/downloads/'+patch.name,
            sha256=hashlib.sha256(patch.read_bytes()).hexdigest(),size=patch.stat().st_size,
            baseSha256=hashlib.sha256(args.previous_apk.read_bytes()).hexdigest()))
(args.output/'android-update.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
print('Update manifest:',args.output/'android-update.json')
