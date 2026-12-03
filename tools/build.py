#!/usr/bin/env python3
"""Build a debug APK with the installed Android SDK, without downloading dependencies."""
from pathlib import Path
import argparse
import os
import re
import shutil
import subprocess
import sys
import zipfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
BUILD = ROOT / 'build'
SOURCE = ROOT / 'app/src/main'


def run(*arguments):
    subprocess.run([str(arg) for arg in arguments], check=True, cwd=ROOT)


def find_sdk():
    candidates = [os.environ.get('ANDROID_HOME'), os.environ.get('ANDROID_SDK_ROOT'),
                  str(Path.home() / 'Android/Sdk'), str(Path.home() / 'Library/Android/sdk')]
    for candidate in candidates:
        if candidate and (Path(candidate) / 'platforms/android-36/android.jar').is_file():
            return Path(candidate)
    sys.exit('Android SDK API 36 not found. Set ANDROID_HOME to your SDK directory.')


def test():
    classes = BUILD / 'tests'
    classes.mkdir(parents=True, exist_ok=True)
    run('javac', '--release', '8', '-Xlint:-options', '-encoding', 'UTF-8', '-d', classes,
        SOURCE / 'java/cn/meng/pingpong/Match.java', ROOT / 'tests/MatchTest.java')
    run('java', '-cp', classes, 'cn.meng.pingpong.MatchTest')


def build():
    sdk = find_sdk()
    tool_dirs = [p for p in (sdk / 'build-tools').iterdir() if (p / 'aapt2').exists() and (p / 'd8').exists()]
    if not tool_dirs:
        sys.exit('Android SDK build-tools are missing.')
    tools = max(tool_dirs, key=lambda p: tuple(int(n) for n in re.findall(r'\d+', p.name)))
    platform = sdk / 'platforms/android-36/android.jar'
    for name in ['classes', 'generated', 'dex', 'resources', 'outputs']:
        (BUILD / name).mkdir(parents=True, exist_ok=True)
    # Avoid packaging stale classes left behind after removing or renaming source files.
    shutil.rmtree(BUILD / 'classes')
    (BUILD / 'classes').mkdir()
    print(f'Building with Android API 36 and build-tools {tools.name}', flush=True)
    ET.register_namespace('android', 'http://schemas.android.com/apk/res/android')
    manifest = ET.parse(SOURCE / 'AndroidManifest.xml')
    manifest.getroot().set('package', 'cn.meng.pingpong')
    manifest.getroot().find('application').set('{http://schemas.android.com/apk/res/android}debuggable', 'true')
    manifest.write(BUILD / 'AndroidManifest.xml', encoding='utf-8', xml_declaration=True)
    run(tools / 'aapt2', 'compile', '--dir', SOURCE / 'res', '-o', BUILD / 'resources/compiled.zip')
    run(tools / 'aapt2', 'link', '-o', BUILD / 'resources/base.apk', '-I', platform,
        '--manifest', BUILD / 'AndroidManifest.xml', '--java', BUILD / 'generated',
        '--auto-add-overlay', BUILD / 'resources/compiled.zip')
    sources = sorted((SOURCE / 'java').rglob('*.java')) + sorted((BUILD / 'generated').rglob('*.java'))
    run('javac', '--release', '8', '-Xlint:-options', '-encoding', 'UTF-8', '-classpath', platform,
        '-d', BUILD / 'classes', *sources)
    classes_jar = BUILD / 'classes.jar'
    with zipfile.ZipFile(classes_jar, 'w', zipfile.ZIP_DEFLATED) as archive:
        for file in sorted((BUILD / 'classes').rglob('*.class')):
            archive.write(file, str(file.relative_to(BUILD / 'classes')))
    run(tools / 'd8', '--min-api', '26', '--lib', platform, '--output', BUILD / 'dex', classes_jar)
    unsigned = BUILD / 'unsigned.apk'
    shutil.copyfile(BUILD / 'resources/base.apk', unsigned)
    with zipfile.ZipFile(unsigned, 'a', zipfile.ZIP_DEFLATED) as archive:
        for file in sorted((BUILD / 'dex').glob('*.dex')):
            archive.write(file, file.name)
    aligned = BUILD / 'aligned.apk'
    run(tools / 'zipalign', '-f', '-p', '4', unsigned, aligned)
    keystore = BUILD / 'debug.keystore'
    if not keystore.exists():
        run('keytool', '-genkeypair', '-keystore', keystore, '-storepass', 'android', '-keypass', 'android',
            '-alias', 'androiddebugkey', '-dname', 'CN=Android Debug,O=PingPong,C=CN', '-keyalg', 'RSA',
            '-validity', '10000', '-noprompt')
    apk = BUILD / 'outputs/pingpong-debug.apk'
    run(tools / 'apksigner', 'sign', '--ks', keystore, '--ks-pass', 'pass:android', '--key-pass', 'pass:android',
        '--out', apk, aligned)
    run(tools / 'apksigner', 'verify', '--verbose', apk)
    run(tools / 'zipalign', '-c', '4', apk)
    version = manifest.getroot().get('{http://schemas.android.com/apk/res/android}versionName')
    shutil.copyfile(apk, BUILD / 'outputs' / f'pingpong-{version}.apk')
    print(f'\nAPK ready: {apk}\nSize: {apk.stat().st_size / 1024:.1f} KB', flush=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('command', choices=['test', 'build', 'all'], nargs='?', default='all')
    args = parser.parse_args()
    try:
        if args.command in ['test', 'all']:
            test()
        if args.command in ['build', 'all']:
            build()
    except (subprocess.CalledProcessError, FileNotFoundError) as error:
        sys.exit(str(error))

