#!/usr/bin/env python3
"""Exercise UI and persistence on an explicitly selected disposable Android emulator.

Never use this script with a personal device: it changes matches in this app.
"""
import argparse
import json
from pathlib import Path
import re
import shlex
import subprocess
import time
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = 'cn.meng.pingpong'
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--serial', required=True)
parser.add_argument('--capture-only', action='store_true')
parser.add_argument('--install', action='store_true')
parser.add_argument('--reset', action='store_true', help='Clear only this app on the disposable emulator before testing')
parser.add_argument('--extra-checks', action='store_true', help='Check game boundaries and deletion after the main test')
parser.add_argument('--themes-only', action='store_true', help='Check upgrades, theme selection and system dynamic colors (requires Pillow)')
parser.add_argument('--theme-layout-only', action='store_true', help='Check theme labels at compact landscape size')
args = parser.parse_args()
if not args.serial.startswith('emulator-'):
    raise SystemExit('Only a disposable emulator is accepted.')
SDK = Path.home() / 'Android/Sdk'
ADB = [str(SDK / 'platform-tools/adb'), '-s', args.serial]


def run(*parts):
    return subprocess.run(ADB + list(parts), check=True, capture_output=True).stdout


def shell(*parts):
    return run('shell', *parts).decode()


def launch():
    shell('am', 'start', '-W', '-n', PACKAGE + '/.MainActivity')
    time.sleep(1)
    if any(n.get('text') == 'Got it' for n in nodes()):
        tap('Got it', 'text')
        time.sleep(.5)


def nodes():
    shell('uiautomator', 'dump', '/sdcard/pingpong-check.xml')
    return list(ET.fromstring(shell('cat', '/sdcard/pingpong-check.xml')).iter('node'))


def find(value, attr='content-desc'):
    for node in nodes():
        if node.get(attr) == value:
            return node
    raise AssertionError(f'UI control missing: {value}')


def tap(value, attr='content-desc'):
    node = find(value, attr)
    bounds = list(map(int, re.findall(r'\d+', node.get('bounds'))))
    assert len(bounds) == 4 and bounds[2] > bounds[0] and bounds[3] > bounds[1], value
    shell('input', 'tap', str((bounds[0] + bounds[2]) // 2), str((bounds[1] + bounds[3]) // 2))
    time.sleep(.2)


def point(player, count=1):
    node = find(f'选手 {player}加一分')
    b = list(map(int, re.findall(r'\d+', node.get('bounds'))))
    x, y = (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
    # Coordinates are taken from the visible UI; input executes one point at a time.
    commands = '; '.join(f'input tap {x} {y}; sleep 0.15' for _ in range(count))
    shell(commands)
    time.sleep(.2)


def data():
    raw = shell('run-as', PACKAGE, 'cat', 'shared_prefs/pingpong_v1.xml')
    root = ET.fromstring(raw)
    return json.loads(next(n.text for n in root if n.get('name') == 'data'))


def capture(name):
    time.sleep(.6)  # Wait for dialog/window transitions before visual QA.
    (ROOT / 'docs').mkdir(exist_ok=True)
    (ROOT / 'docs' / name).write_bytes(run('exec-out', 'screencap', '-p'))


if args.themes_only:
    from PIL import Image

    def preference(key):
        raw = shell('run-as', PACKAGE, 'cat', 'shared_prefs/pingpong_v1.xml')
        return next((n.get('value') if n.tag == 'int' else n.text for n in ET.fromstring(raw) if n.get('name') == key), None)

    def system_color(name):
        result = shell('cmd', 'overlay', 'lookup', 'android', 'android:color/' + name)
        return tuple(bytes.fromhex(re.findall(r'#([0-9a-fA-F]{8})', result)[-1][2:]))

    def card_colors():
        elements = nodes()
        screenshot = Image.open(__import__('io').BytesIO(run('exec-out', 'screencap', '-p'))).convert('RGB')
        colors = []
        for player in ('A', 'B'):
            node = next(n for n in elements if n.get('content-desc') == f'选手 {player}加一分')
            b = list(map(int, re.findall(r'\d+', node.get('bounds'))))
            # Blank card surface above its footer, away from score glyphs and rounded corners.
            colors.append(screenshot.getpixel((b[0] + (b[2] - b[0]) // 5, b[1] + (b[3] - b[1]) * 2 // 3)))
        return colors

    def choose_scheme(label, mode='浅色'):
        tap('切换主题'); tap(mode, 'text'); tap(label + '主题'); tap('应用')
        time.sleep(.6)

    print('Checking in-place upgrade and removal of the subtitle…', flush=True)
    run('install', '-r', '--no-incremental', str(ROOT / 'build/outputs/pingpong-1.0.0.apk'))
    shell('logcat', '-b', 'crash', '-c')
    launch(); point('A', 3); point('B', 2)
    previous = data()
    shell('am', 'force-stop', PACKAGE)
    run('install', '-r', '--no-incremental', str(ROOT / 'build/outputs/pingpong-1.1.0.apk'))
    launch()
    assert data() == previous
    assert all('每一分，都算数' not in n.get('text', '') for n in nodes())
    choose_scheme('动态配色')
    assert card_colors() == [system_color('system_accent1_100'), system_color('system_accent3_100')]
    capture('theme-dynamic.png')
    print('Checking five color schemes, dark mode and saved preferences…', flush=True)
    expected = {
        '薄荷绿': [(211, 235, 217), (223, 233, 245)],
        '红蓝对决': [(255, 218, 214), (214, 227, 255)],
        '橙紫碰撞': [(255, 220, 191), (235, 221, 255)],
        '蓝金经典': [(214, 227, 255), (255, 224, 131)],
    }
    for i, (label, colors) in enumerate(expected.items(), 1):
        choose_scheme(label)
        assert card_colors() == colors, (label, card_colors())
        assert preference('color_scheme') == str(i)
        assert data() == previous
        capture({1: 'theme-mint.png', 2: 'theme-red-blue.png', 3: 'theme-orange-purple.png', 4: 'theme-blue-gold.png'}[i])
    choose_scheme('红蓝对决', '深色')
    assert card_colors() == [(115, 52, 45), (41, 70, 117)]
    capture('theme-red-blue-dark.png')
    shell('am', 'force-stop', PACKAGE); launch()
    assert preference('theme') == '2' and preference('color_scheme') == '2'
    assert card_colors() == [(115, 52, 45), (41, 70, 117)]
    tap('切换主题'); tap('蓝金经典主题'); tap('取消')
    assert preference('color_scheme') == '2'
    choose_scheme('动态配色', '深色')
    assert card_colors() == [system_color('system_accent1_700'), system_color('system_accent3_700')]
    print('Checking that changed system palette refreshes without losing match data…', flush=True)
    choose_scheme('动态配色')
    old_setting = shell('settings', 'get', 'secure', 'theme_customization_overlay_packages').strip()
    old_color = system_color('system_accent1_100')
    try:
        shell('input', 'keyevent', 'KEYCODE_HOME')
        setting = json.dumps({'android.theme.customization.system_palette': 'D05C10',
                              'android.theme.customization.accent_color': 'D05C10',
                              'android.theme.customization.color_source': 'preset',
                              'android.theme.customization.theme_style': 'TONAL_SPOT'}, separators=(',', ':'))
        shell('settings', 'put', 'secure', 'theme_customization_overlay_packages', shlex.quote(setting))
        for _ in range(15):
            time.sleep(.4)
            if system_color('system_accent1_100') != old_color:
                break
        assert system_color('system_accent1_100') != old_color, 'System palette did not change'
        launch()
        assert card_colors() == [system_color('system_accent1_100'), system_color('system_accent3_100')]
        assert data() == previous
        capture('theme-dynamic-updated.png')
    finally:
        if old_setting == 'null':
            shell('settings', 'delete', 'secure', 'theme_customization_overlay_packages')
        else:
            shell('settings', 'put', 'secure', 'theme_customization_overlay_packages', shlex.quote(old_setting))
    choose_scheme('红蓝对决')
    try:
        shell('wm', 'size', '960x1920'); shell('wm', 'density', '480'); time.sleep(2)
        tap('切换主题'); capture('theme-picker-compact.png')
        for label in ('动态配色', '薄荷绿', '红蓝对决', '橙紫碰撞', '蓝金经典'):
            find(label, 'text')
        tap('红蓝对决主题'); tap('应用')
        assert card_colors() == expected['红蓝对决']
    finally:
        shell('wm', 'size', 'reset'); shell('wm', 'density', 'reset')
    time.sleep(2)
    tap('切换主题'); capture('theme-picker.png'); tap('取消')
    capture('main-screen.png')
    assert data() == previous
    crashes = shell('logcat', '-d', '-b', 'crash', '-t', '50')
    assert PACKAGE not in crashes, crashes
    print('PASS: upgrade preserves scores, removed subtitle, five schemes, dynamic light/dark roles, palette refresh, persistence, cancellation and compact picker.', flush=True)
    raise SystemExit(0)

if args.install:
    run('install', '-r', '--no-incremental', str(ROOT / 'build/outputs/pingpong-debug.apk'))
if args.reset:
    shell('pm', 'clear', PACKAGE)
shell('logcat', '-b', 'crash', '-c')
launch()
if args.theme_layout_only:
    previous = data()
    try:
        shell('wm', 'size', '960x1920'); shell('wm', 'density', '480'); time.sleep(2)
        tap('切换主题'); capture('theme-picker-compact.png')
        for label in ('动态配色', '薄荷绿', '红蓝对决', '橙紫碰撞', '蓝金经典'):
            find(label, 'text')
        tap('红蓝对决主题'); tap('应用')
        assert data() == previous
    finally:
        shell('wm', 'size', 'reset'); shell('wm', 'density', 'reset')
    time.sleep(2)
    tap('切换主题'); capture('theme-picker.png'); tap('取消')
    capture('main-screen.png')
    assert all('每一分，都算数' not in n.get('text', '') for n in nodes())
    assert PACKAGE not in shell('logcat', '-d', '-b', 'crash', '-t', '50')
    print('PASS: all five theme labels and controls remain visible in compact landscape; applying preserves match data.', flush=True)
    raise SystemExit(0)
capture('main-screen.png')
if args.capture_only:
    for n in nodes():
        if n.get('text') or n.get('content-desc'):
            print(n.get('text'), n.get('content-desc'), n.get('bounds'))
    raise SystemExit(0)

if args.extra_checks:
    print('Checking cross-game undo and configurable first server…', flush=True)
    tap('切换主题'); tap('浅色', 'text'); tap('应用')
    tap('新比赛')
    capture('new-match.png')
    tap('三局两胜', 'text')
    scroll = next(n for n in nodes() if n.get('scrollable') == 'true')
    b = list(map(int, re.findall(r'\d+', scroll.get('bounds'))))
    shell('input', 'swipe', str((b[0]+b[2])//2), str(b[3]-20), str((b[0]+b[2])//2), str(b[1]+20), '400')
    tap('右侧选手（B）', 'text')
    tap('开始记分')
    assert data()['active']['firstServer'] == 1
    point('B', 11)
    tap('下一局')
    assert data()['active']['swapped'] and data()['active']['actions'][-1] == 2
    tap('撤销上一分')
    active = data()['active']
    assert active['actions'] == [1] * 10 and not active['swapped']
    point('B')
    tap('下一局')
    point('A')
    tap('撤销上一分'); tap('撤销上一分')
    assert data()['active']['actions'] == [1] * 10 and not data()['active']['swapped']
    print('Checking active-history deletion and compact completed-match controls…', flush=True)
    tap('新比赛'); tap('一局定胜', 'text'); tap('开始记分')
    point('A', 11)
    before_count = len(data()['history'])
    tap('切换主题'); tap('深色', 'text'); tap('应用')
    try:
        shell('wm', 'size', '960x1920'); shell('wm', 'density', '480')
        time.sleep(2)
        capture('compact-landscape.png')
        tap('查看结果')
        capture('compact-result.png')
        tap('完成')
    finally:
        shell('wm', 'size', 'reset'); shell('wm', 'density', 'reset')
    time.sleep(2)
    tap('查看结果'); tap('删除记录'); tap('删除')
    assert len(data()['history']) == before_count - 1 and not data()['active']['actions']
    tap('切换主题'); tap('浅色', 'text'); tap('应用')
    assert len(data()['history']) == before_count - 1
    crashes = shell('logcat', '-d', '-b', 'crash', '-t', '50')
    assert PACKAGE not in crashes, crashes
    print('PASS: configured first server, next-game side switching, cross-game undo, deletion and compact result dialogs.', flush=True)
    raise SystemExit(0)

print('Checking point input, undo, side switching and restart…', flush=True)
point('A', 3)
point('B', 2)
assert data()['active']['actions'] == [0, 0, 0, 1, 1]
tap('交换场地')
point('B')
assert data()['active']['actions'][-1] == 1 and data()['active']['swapped']
tap('撤销上一分')
assert data()['active']['actions'] == [0, 0, 0, 1, 1]
before = data()
shell('am', 'force-stop', PACKAGE)
launch()
assert data() == before
capture('match-in-progress.png')

print('Checking new-match settings and unfinished history…', flush=True)
tap('新比赛')
capture('new-match.png')
tap('一局定胜', 'text')
tap('开始记分')
saved = data()
assert saved['active']['bestOf'] == 1 and len(saved['history']) == 1
assert saved['history'][0]['actions'] == [0, 0, 0, 1, 1]

print('Checking deuce, completion, history and undo of the winning point…', flush=True)
point('A', 10)
point('B', 10)
find('平分 · 逐分换发', 'text')
capture('deuce.png')
point('A')
assert len(data()['history']) == 1
point('B'); point('A', 2)
assert len(data()['history']) == 2
find('比赛结束', 'text')
capture('match-finished.png')
tap('撤销上一分')
assert len(data()['history']) == 1
point('A')
assert len(data()['history']) == 2
tap('查看结果')
find('13', 'text'); find('11', 'text')
capture('match-result.png')
tap('完成')
tap('历史比赛')
capture('history.png')
tap('未完赛')
find('未完赛', 'text')
tap('全部')

print('Checking dark appearance and compact landscape layout…', flush=True)
tap('切换主题')
tap('深色', 'text')
tap('应用')
tap('比赛记分')
capture('main-screen-dark.png')
shell('wm', 'size', '960x1920')
shell('wm', 'density', '480')
time.sleep(2)
find('撤销上一分'); find('新比赛'); find('选手 A加一分'); find('选手 B加一分')
capture('compact-landscape.png')
shell('wm', 'size', 'reset')
shell('wm', 'density', 'reset')
time.sleep(2)
after = data()
shell('am', 'force-stop', PACKAGE)
launch()
assert data() == after
crashes = shell('logcat', '-d', '-b', 'crash', '-t', '50')
assert PACKAGE not in crashes, crashes
print('PASS: point input, undo, side switch, restart, settings, deuce, match result, history, themes and compact landscape.', flush=True)
